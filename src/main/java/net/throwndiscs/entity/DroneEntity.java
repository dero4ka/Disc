package net.throwndiscs.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.throwndiscs.client.DroneSoundInstance;
import net.throwndiscs.network.DroneStatePayload;
import net.throwndiscs.registry.ModItems;

/**
 * FPV-дрон. Появляется по первому нажатию пульта (лежит на земле), по второму нажатию игрок садится "в очки":
 * камера переключается на дрон (клиент: client/DroneFpv), а ввод (WASD, Пробел, Shift, мышь) уходит на сервер
 * пакетом DroneInputPayload и двигает дрон здесь.
 *
 * Управление: W/S/A/D - горизонтальный полёт относительно взгляда, Пробел - вверх, Shift - вниз, мышь - камера и курс.
 * ЛКМ - подрыв, X (настраивается) - выйти из управления, дрон упадёт на месте.
 * Дрон взрывается (урон DAMAGE, блоки не ломаются, см. DroneBlast) при ударе о моба/игрока, при сильном ударе о блок
 * (скорость в момент удара больше CRASH_SPEED) и по ЛКМ. Без управления (сел на землю, кончилась батарея, потеряна связь) дрон просто падает и не взрывается.
 * Все числа ниже - константы, их можно менять.
 */
public class DroneEntity extends Entity implements TraceableEntity {
    // ---------------------------------------------------------------- настройки
    /** Дальность связи (блоков). Дальше - потеря сигнала, управление отключается. Не больше расстояния прорисовки сервера. */
    public static final double MAX_RANGE = 96.0;
    /** Заряд батареи: сколько тиков можно лететь за одно управление (20 тиков = 1 с). */
    public static final int FLIGHT_TICKS = 60 * 20;
    /** Перезарядка пульта после ВЗРЫВА дрона. Потеря сигнала, выход, конец батареи и т.п. перезарядки не дают. */
    public static final int REMOTE_COOLDOWN_TICKS = 60 * 20;
    /** Лежащий без дела дрон исчезает через столько тиков. */
    public static final int IDLE_DESPAWN_TICKS = 5 * 60 * 20;
    /** Максимальная скорость по горизонтали, блоков в тик (1.1 = 22 блока в секунду, примерно 79 км/ч). */
    public static final double MAX_SPEED = 1.1;
    public static final double MAX_VERT_SPEED = 0.55;
    /** Инерция: доля разницы между желаемой и текущей скоростью, которая добирается за тик. */
    public static final double ACCEL = 0.16;
    /** Если при ударе о блок потеряно больше такой скорости (блоков в тик) - дрон взрывается. */
    public static final double CRASH_SPEED = 0.45;
    /** Урон взрыва живым существам (в HP; 2 HP = 1 сердце). Блоки взрыв НЕ ломает. */
    public static final float DAMAGE = 200.0F;
    /** В этом радиусе (блоков) урон полный, дальше слабеет до четверти на краю радиуса DAMAGE_RADIUS. */
    public static final double FULL_DAMAGE_RADIUS = 3.0;
    public static final double DAMAGE_RADIUS = 7.0;

    // причины окончания управления (ключи message.throwndiscs.drone.end.N в lang)
    public static final int END_EXIT = 0;
    public static final int END_BATTERY = 1;
    public static final int END_SIGNAL = 2;
    public static final int END_DESTROYED = 3;
    public static final int END_PILOT = 4;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_CONTROLLED =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BOOLEAN);

    /** Дрон каждого владельца (только сервер). Чистится при удалении дрона и при остановке сервера. */
    private static final Map<UUID, DroneEntity> BY_OWNER = new HashMap<>();

    // ---- сервер: ввод пилота
    private float inForward, inStrafe, inVertical, inYaw, inPitch;
    private boolean reqDetonate, reqExit;
    private int controlTicks;
    private int idleTicks, offlineTicks;
    private boolean exploded;

    // ---- клиент: плавный наклон корпуса и вращение винтов (читает DroneRenderer)
    public float leanPitch, leanPitchO, leanRoll, leanRollO;
    public float propSpin, propSpinO, propSpeed;

    public DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
        this.setSilent(true); // шаги и прочие звуки Entity не нужны, свои звуки играем сами
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER, Optional.empty());
        builder.define(DATA_CONTROLLED, false);
    }

    // ------------------------------------------------------------------ владелец и поиск

    public void setOwner(Player player) {
        this.entityData.set(DATA_OWNER, Optional.of(player.getUUID()));
        BY_OWNER.put(player.getUUID(), this);
    }

    public UUID getOwnerId() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    @Override
    public Entity getOwner() {
        UUID id = getOwnerId();
        return id == null ? null : this.level().getPlayerByUUID(id);
    }

    public boolean isControlled() {
        return this.entityData.get(DATA_CONTROLLED);
    }

    /** Дрон этого игрока, если он есть (даже в другом измерении или мёртвый - проверку делает вызывающий). */
    public static DroneEntity registered(UUID owner) {
        DroneEntity d = BY_OWNER.get(owner);
        if (d != null && d.isRemoved()) {
            BY_OWNER.remove(owner, d);
            return null;
        }
        return d;
    }

    public static void clearRegistry() {
        BY_OWNER.clear();
    }

    // ------------------------------------------------------------------ управление

    /** Включает управление: камера игрока переходит на дрон. false - уже управляется или взорван. */
    public boolean startControl(ServerPlayer pilot) {
        if (isControlled() || exploded || isRemoved()) return false;
        controlTicks = FLIGHT_TICKS;
        inYaw = pilot.getYRot();
        inPitch = pilot.getXRot();
        inForward = inStrafe = inVertical = 0.0F;
        reqDetonate = false;
        reqExit = false;
        this.entityData.set(DATA_CONTROLLED, true);
        PacketDistributor.sendToPlayer(pilot, new DroneStatePayload(true, getId(), FLIGHT_TICKS));
        this.level().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.9F);
        return true;
    }

    /** Выключает управление (камера возвращается к игроку). reason - одна из END_*. */
    public void endControl(ServerPlayer pilot, int reason) {
        if (!isControlled()) return;
        this.entityData.set(DATA_CONTROLLED, false);
        reqDetonate = false;
        reqExit = false;
        if (pilot != null) {
            PacketDistributor.sendToPlayer(pilot, new DroneStatePayload(false, getId(), 0));
            pilot.displayClientMessage(Component.translatable("message.throwndiscs.drone.end." + reason), true);
            this.level().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
        }
    }

    /** Ввод пилота за один тик клиента (приходит пакетом DroneInputPayload). */
    public void applyInput(float forward, float strafe, float vertical, float yaw, float pitch,
                           boolean detonate, boolean exit) {
        inForward = unit(forward);
        inStrafe = unit(strafe);
        inVertical = unit(vertical);
        if (Float.isFinite(yaw)) inYaw = Mth.wrapDegrees(yaw);
        if (Float.isFinite(pitch)) inPitch = Mth.clamp(pitch, -90.0F, 90.0F);
        if (detonate) reqDetonate = true;
        if (exit) reqExit = true;
    }

    private static float unit(float v) {
        return Float.isFinite(v) ? Mth.clamp(v, -1.0F, 1.0F) : 0.0F;
    }

    // ------------------------------------------------------------------ тик

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            clientTick();
        } else {
            serverTick();
        }
    }

    private void serverTick() {
        UUID ownerId = getOwnerId();
        ServerPlayer pilot = null;
        if (ownerId != null) {
            BY_OWNER.put(ownerId, this);
            if (this.level().getPlayerByUUID(ownerId) instanceof ServerPlayer sp) pilot = sp;
        }
        if (isControlled()) {
            controlledTick(pilot);
        } else {
            idleTick(pilot);
        }
    }

    private void controlledTick(ServerPlayer pilot) {
        if (pilot == null || !pilot.isAlive() || pilot.isSpectator()) {
            endControl(pilot, END_PILOT);
            return;
        }
        if (reqExit) {
            endControl(pilot, END_EXIT);
            return;
        }
        if (reqDetonate) {
            detonate();
            return;
        }
        if (--controlTicks <= 0) {
            endControl(pilot, END_BATTERY);
            return;
        }
        if (distanceTo(pilot) > MAX_RANGE) {
            endControl(pilot, END_SIGNAL);
            return;
        }

        setRot(inYaw, inPitch);
        double yawRad = inYaw * (Math.PI / 180.0);
        double fx = -Math.sin(yawRad), fz = Math.cos(yawRad); // вперёд
        double lx = Math.cos(yawRad), lz = Math.sin(yawRad);  // влево
        double mx = fx * inForward + lx * inStrafe;
        double mz = fz * inForward + lz * inStrafe;
        double len = Math.sqrt(mx * mx + mz * mz);
        if (len > 1.0) {
            mx /= len;
            mz /= len;
        }
        Vec3 target = new Vec3(mx * MAX_SPEED, inVertical * MAX_VERT_SPEED, mz * MAX_SPEED);
        Vec3 vel = getDeltaMovement();
        vel = vel.add(target.subtract(vel).scale(ACCEL));
        setDeltaMovement(vel);
        move(MoverType.SELF, vel);

        // сколько скорости съел удар (move обнуляет составляющие, в которые упёрлись)
        Vec3 after = getDeltaMovement();
        if (vel.subtract(after).length() > CRASH_SPEED) {
            detonate();
            return;
        }
        // таран: любое живое существо (кроме пилота), на достаточной скорости
        if (after.length() > 0.12) {
            UUID ownerId = getOwnerId();
            boolean hit = !this.level().getEntities(this, getBoundingBox().inflate(0.15), e ->
                    e.isAlive() && !e.isSpectator() && e instanceof LivingEntity
                            && !e.getUUID().equals(ownerId)).isEmpty();
            if (hit) {
                detonate();
            }
        }
    }

    private void idleTick(ServerPlayer pilot) {
        Vec3 v = getDeltaMovement();
        v = new Vec3(v.x * 0.7, (v.y - 0.04) * 0.98, v.z * 0.7);
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (onGround()) {
            setDeltaMovement(getDeltaMovement().multiply(0.5, 0.0, 0.5));
        }
        if (++idleTicks > IDLE_DESPAWN_TICKS) {
            discard();
            return;
        }
        if (pilot == null) {
            if (++offlineTicks > 20 * 60) discard(); // владелец давно не в этом мире
        } else {
            offlineTicks = 0;
        }
    }

    private void clientTick() {
        leanPitchO = leanPitch;
        leanRollO = leanRoll;
        propSpinO = propSpin;
        Vec3 v = getDeltaMovement();
        double yawRad = getYRot() * (Math.PI / 180.0);
        double fwd = v.x * -Math.sin(yawRad) + v.z * Math.cos(yawRad);
        double left = v.x * Math.cos(yawRad) + v.z * Math.sin(yawRad);
        float targetPitch = (float) Mth.clamp(fwd / MAX_SPEED, -1.0, 1.0) * 28.0F;   // нос вниз при полёте вперёд
        float targetRoll = (float) Mth.clamp(-left / MAX_SPEED, -1.0, 1.0) * 26.0F;  // крен в сторону движения
        leanPitch += (targetPitch - leanPitch) * 0.25F;
        leanRoll += (targetRoll - leanRoll) * 0.25F;
        propSpeed += ((isControlled() ? 1.0F : 0.0F) - propSpeed) * 0.12F;
        propSpin += propSpeed * 110.0F;
        // предсказание: двигаемся по скорости, которую прислал сервер (позицию он поправляет каждый тик)
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
    }

    // ------------------------------------------------------------------ взрыв и урон

    public void detonate() {
        if (this.level().isClientSide || exploded) return;
        exploded = true;
        if (isControlled()) {
            endControl(this.level().getPlayerByUUID(getOwnerId() == null ? new UUID(0L, 0L) : getOwnerId()) instanceof ServerPlayer sp ? sp : null,
                    END_DESTROYED);
        }
        Entity owner = getOwner();
        if (this.level() instanceof ServerLevel serverLevel) {
            DroneBlast.detonate(serverLevel, this, owner, position().add(0.0, getBbHeight() * 0.5, 0.0));
        }
        if (owner instanceof ServerPlayer ownerPlayer) { // кд пульта только после взрыва
            ownerPlayer.getCooldowns().addCooldown(ModItems.DRONE_REMOTE.get(), REMOTE_COOLDOWN_TICKS);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || isRemoved() || exploded || isInvulnerableTo(source)) return false;
        Entity attacker = source.getEntity();
        if (attacker != null && attacker.getUUID().equals(getOwnerId())) return false; // свой дрон не сбиваем
        detonate(); // сбитый дрон взрывается
        return true;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!this.level().isClientSide) {
            UUID ownerId = getOwnerId();
            if (isControlled()) {
                ServerPlayer pilot = ownerId != null && this.level().getPlayerByUUID(ownerId) instanceof ServerPlayer sp ? sp : null;
                endControl(pilot, END_DESTROYED);
            }
            if (ownerId != null) BY_OWNER.remove(ownerId, this);
        }
        super.remove(reason);
    }

    // ------------------------------------------------------------------ прочее

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (this.level().isClientSide && DATA_CONTROLLED.equals(key) && isControlled()) {
            DroneSoundInstance.start(this); // гул моторов, пока дроном управляют
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID id = getOwnerId();
        if (id != null) tag.putUUID("Owner", id);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.entityData.set(DATA_OWNER, Optional.of(tag.getUUID("Owner")));
        }
    }
}
