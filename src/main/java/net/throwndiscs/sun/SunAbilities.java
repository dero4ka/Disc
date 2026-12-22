package net.throwndiscs.sun;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.network.SunFxPayload;

/** Четыре способности Благословения Солнца. Блоки не ломаются, себя и союзников не задевает. */
@EventBusSubscriber(modid = ThrownDiscs.MODID)
public class SunAbilities {
    public static final int BEAM = 0;     // ЛКМ
    public static final int FLARE = 1;    // ПКМ
    public static final int STARFALL = 2; // Shift+ПКМ
    public static final int CROWN = 3;    // Shift+ЛКМ

    private static final int[] COOLDOWN = {20, 8 * 20, 45 * 20, 60 * 20};

    public static final double BEAM_RANGE = 32.0;
    public static final double FLARE_RADIUS = 9.0;
    public static final double STAR_RADIUS = 9.0;
    public static final int STAR_FALL_TICKS = 40;
    public static final int CROWN_TICKS = 15 * 20;

    private static final Map<UUID, long[]> READY = new HashMap<>();
    private static final List<Star> STARS = new ArrayList<>();
    private static final Map<UUID, Long> CROWNS = new HashMap<>();

    private record Star(ServerLevel level, UUID caster, Vec3 target, long impact) {}

    public static void cast(ServerPlayer player, int ability) {
        if (player.isSpectator()) return;
        long now = player.server.overworld().getGameTime();
        long[] ready = READY.computeIfAbsent(player.getUUID(), id -> new long[4]);
        if (now < ready[ability]) {
            if (ability != BEAM) {
                long left = (ready[ability] - now + 19) / 20;
                player.displayClientMessage(Component.translatable("message.throwndiscs.sun_cooldown", left), true);
            }
            return;
        }
        ready[ability] = now + COOLDOWN[ability];
        switch (ability) {
            case BEAM -> beam(player);
            case FLARE -> flare(player);
            case STARFALL -> starfall(player, now);
            default -> crown(player, now);
        }
    }

    // ---- ЛКМ: луч, прошивает всех на пути
    private static void beam(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 end = player.pick(BEAM_RANGE, 1.0F, false).getLocation();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.0),
                e -> isEnemy(player, e))) {
            if (target.getBoundingBox().inflate(0.5).clip(eye, end).isPresent()) {
                hurt(player, target, 16.0F);
            }
        }
        // луч начинается чуть ниже и правее глаз, чтобы не закрывать обзор
        Vec3 look = player.getLookAngle();
        Vec3 side = look.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 from = eye.add(look.scale(0.6)).add(side.scale(0.35)).add(0, -0.3, 0);
        send(player, BEAM, 12, from, end);
        level.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 20, 0.2, 0.2, 0.2, 0.08);
        sound(level, eye, SoundEvents.BLAZE_SHOOT, 0.8F, 1.6F);
        sound(level, end, SoundEvents.FIRECHARGE_USE, 0.9F, 1.3F);
    }

    // ---- ПКМ: круговая вспышка с отбрасыванием
    private static void flare(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 c = player.position().add(0, 1.0, 0);
        for (LivingEntity target : around(level, player, c, FLARE_RADIUS)) {
            hurt(player, target, 14.0F);
            target.knockback(1.8, c.x - target.getX(), c.z - target.getZ());
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
            target.hurtMarked = true;
        }
        send(player, FLARE, 18, player.position(), player.position());
        level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 80, 0.3, 0.3, 0.3, 0.45);
        sound(level, c, SoundEvents.BEACON_POWER_SELECT, 1.4F, 1.5F);
        sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.0F, 1.4F);
    }

    // ---- Shift+ПКМ: солнце падает в точку взгляда
    private static void starfall(ServerPlayer player, long now) {
        ServerLevel level = player.serverLevel();
        Vec3 target = player.pick(40.0, 1.0F, false).getLocation();
        STARS.add(new Star(level, player.getUUID(), target, now + STAR_FALL_TICKS));
        send(player, STARFALL, STAR_FALL_TICKS + 24, target, target);
        sound(level, target, SoundEvents.BEACON_ACTIVATE, 2.0F, 0.6F);
        sound(level, player.position(), SoundEvents.TOTEM_USE, 0.6F, 0.8F);
    }

    private static void impact(Star star) {
        ServerPlayer caster = star.level.getServer().getPlayerList().getPlayer(star.caster);
        if (caster == null || caster.level() != star.level) return;
        Vec3 c = star.target;
        for (LivingEntity target : around(star.level, caster, c, STAR_RADIUS)) {
            float k = (float) Math.max(0.0, 1.0 - target.position().distanceTo(c) / (STAR_RADIUS * 2.0));
            hurt(caster, target, 60.0F * k);
            target.knockback(2.5, c.x - target.getX(), c.z - target.getZ());
            target.setDeltaMovement(target.getDeltaMovement().add(0, 0.6, 0));
            target.hurtMarked = true;
        }
        star.level.sendParticles(ParticleTypes.FLASH, c.x, c.y + 1, c.z, 3, 1, 1, 1, 0);
        star.level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.5, c.z, 60, 3, 0.5, 3, 0);
        star.level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.5, c.z, 200, 1, 0.5, 1, 0.4);
        sound(star.level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 3.0F, 0.7F);
        sound(star.level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 3.0F, 0.5F);
    }

    // ---- Shift+ЛКМ: корона солнца - нимб, огненные сферы и усиления на 15 секунд
    private static void crown(ServerPlayer player, long now) {
        ServerLevel level = player.serverLevel();
        CROWNS.put(player.getUUID(), now + CROWN_TICKS);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, CROWN_TICKS, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, CROWN_TICKS, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, CROWN_TICKS, 0));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, CROWN_TICKS, 1));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, CROWN_TICKS, 1));
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, CROWN_TICKS, 0));
        send(player, CROWN, CROWN_TICKS, player.position(), player.position());
        sound(level, player.position(), SoundEvents.TOTEM_USE, 1.0F, 1.3F);
        sound(level, player.position(), SoundEvents.BEACON_ACTIVATE, 1.0F, 1.4F);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        long now = event.getServer().overworld().getGameTime();
        for (Iterator<Star> it = STARS.iterator(); it.hasNext(); ) {
            Star star = it.next();
            if (now >= star.impact) {
                it.remove();
                impact(star);
            }
        }
        for (Iterator<Map.Entry<UUID, Long>> it = CROWNS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Long> entry = it.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null || !player.isAlive() || now >= entry.getValue()) {
                it.remove();
                continue;
            }
            if (now % 10 != 0) continue;
            ServerLevel level = player.serverLevel();
            for (LivingEntity target : around(level, player, player.position(), 4.0)) {
                hurt(player, target, 5.0F);
                level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(0.5), target.getZ(),
                        10, 0.3, 0.4, 0.3, 0.02);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        READY.clear();
        STARS.clear();
        CROWNS.clear();
    }

    private static boolean isEnemy(ServerPlayer caster, LivingEntity e) {
        if (e == caster || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand) return false;
        if (caster.isAlliedTo(e)) return false;
        return !(e instanceof OwnableEntity pet && caster.getUUID().equals(pet.getOwnerUUID()));
    }

    private static List<LivingEntity> around(ServerLevel level, ServerPlayer caster, Vec3 c, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius),
                e -> isEnemy(caster, e) && e.position().distanceToSqr(c) <= radius * radius);
    }

    private static void hurt(ServerPlayer caster, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.igniteForSeconds(5.0F);
        target.hurt(caster.damageSources().indirectMagic(caster, caster), amount);
    }

    private static void send(ServerPlayer player, int kind, int duration, Vec3 a, Vec3 b) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new SunFxPayload(kind, player.getId(), duration, a.x, a.y, a.z, b.x, b.y, b.z));
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch);
    }
}
