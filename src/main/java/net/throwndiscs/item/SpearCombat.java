package net.throwndiscs.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.throwndiscs.registry.ModEnchantments;

/**
 * Серверная логика копий по minecraft.wiki/w/Spear:
 *  - тычок: дальность 2..4.5, запас хитбокса 0.125, бьёт нескольких, проходит сквозь паутину и траву;
 *  - заряженная атака: урон = множитель * скорость сближения (блоков/сек), стадии, пороги скоростей,
 *    пауза 10 тиков между ударами по одной цели;
 *  - Выпад: импульс 0.458*уровень, 4*уровень истощения, 1 прочность.
 */
public class SpearCombat {
    private static final Map<UUID, Long> LAST_JAB = new HashMap<>();
    private static final Map<UUID, Map<Integer, Long>> CHARGE_LAST_HIT = new HashMap<>();

    /** Порог скорости сближения, с которой заряженная атака вообще наносит урон (блоков/сек). */
    public static final double DAMAGE_SPEED = 4.6;
    /** Порог скорости атакующего для отбрасывания на стадиях 1-2. */
    public static final double KNOCKBACK_SPEED = 5.1;
    /** Пауза между повторными ударами заряженной атакой по одной цели. */
    public static final int REHIT_TICKS = 10;

    public enum Stage { ENGAGED, TIRED, DISENGAGED }

    public static void forget(UUID id) {
        LAST_JAB.remove(id);
        CHARGE_LAST_HIT.remove(id);
    }

    // ------------------------------------------------------------------ тычок

    /** true, если кулдаун тычка прошёл (и тут же запускает его заново). */
    public static boolean markJab(ServerPlayer player, SpearTier tier) {
        long now = player.level().getGameTime();
        long last = LAST_JAB.getOrDefault(player.getUUID(), -1000L);
        if (now - last < tier.jabCooldownTicks()) return false;
        LAST_JAB.put(player.getUUID(), now);
        return true;
    }

    /** Тычок "в воздух" / в блок: Выпад + удар по всем в зоне. */
    public static void airJab(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SpearItem spear)) return;
        if (!markJab(player, spear.getTier())) return;
        SpearSounds.jab(player.level(), player, spear.getTier());
        lunge(player, stack);
        jabHits(player, stack, null, 1.0F);
    }

    /** Удары по всем сущностям на луче взгляда, кроме уже побитой ванилью (skip). */
    public static void jabHits(ServerPlayer player, ItemStack stack, Entity skip, float strength) {
        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(SpearItem.MAX_REACH));

        for (Entity e : level.getEntities(player, new AABB(eye, end).inflate(1.0),
                x -> x.isAlive() && x.isPickable() && !x.isSpectator() && x != skip
                        && x != player.getVehicle() && !player.isPassengerOfSameVehicle(x))) {
            Vec3 point = targetPoint(level, player, e, eye, end);
            if (point == null) continue;
            if (eye.distanceTo(point) < SpearItem.MIN_REACH) continue; // слишком близко

            DamageSource source = player.damageSources().playerAttack(player);
            float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * (0.2F + strength * strength * 0.8F);
            float damage = EnchantmentHelper.modifyDamage(level, stack, e, source, base);
            if (e.hurt(source, damage)) {
                knock(player, stack, e, 0.4);
                EnchantmentHelper.doPostAttackEffects(level, e, source);
                stack.hurtAndBreak(1, player, slotOf(player));
                if (stack.getItem() instanceof SpearItem sp) SpearSounds.hit(level, e, sp.getTier(), 0.1F);
            }
        }
    }

    // ------------------------------------------------------------------ Выпад

    /**
     * Выпад: импульс 0.458*уровень блоков/тик по горизонтальной составляющей взгляда
     * (если смотреть вверх/вниз - слабее), 4*уровень истощения, 1 прочность.
     * Не работает верхом, на элитрах, в воде, и при сытости меньше 7 (кроме творческого режима).
     */
    public static void lunge(ServerPlayer player, ItemStack stack) {
        int lvl = ModEnchantments.level(player.level(), stack, ModEnchantments.LUNGE);
        if (lvl <= 0) return;
        if (player.isPassenger() || player.isFallFlying() || player.isInWater()) return;
        boolean creative = player.getAbilities().instabuild;
        if (!creative && player.getFoodData().getFoodLevel() < 7) return;

        Vec3 look = player.getLookAngle();
        Vec3 impulse = new Vec3(look.x, 0, look.z).scale(0.458 * lvl);
        player.setDeltaMovement(player.getDeltaMovement().add(impulse));
        player.hurtMarked = true; // отправить скорость клиенту

        stack.hurtAndBreak(1, player, slotOf(player));
        player.causeFoodExhaustion(4.0F * lvl);
        SpearSounds.lunge(player.level(), player, lvl);
    }

    // ------------------------------------------------------------------ заряженная атака

    public static void startCharge(Player player) {
        CHARGE_LAST_HIT.put(player.getUUID(), new HashMap<>());
        if (player.getMainHandItem().getItem() instanceof SpearItem sp) SpearSounds.chargeStart(player.level(), player, sp.getTier());
    }

    public static void endCharge(LivingEntity entity) {
        CHARGE_LAST_HIT.remove(entity.getUUID());
    }

    public static Stage stageFor(SpearTier tier, int ticksAfterDelay) {
        if (ticksAfterDelay <= tier.stage1Ticks()) return Stage.ENGAGED;
        if (ticksAfterDelay <= tier.stage1Ticks() + tier.stage2Ticks()) return Stage.TIRED;
        return Stage.DISENGAGED;
    }

    public static void chargeTick(ServerPlayer player, ItemStack stack, SpearTier tier, int heldTicks) {
        if (!(player.level() instanceof ServerLevel level)) return;
        if (heldTicks < tier.delayTicks()) return;                       // задержка активации
        int active = heldTicks - tier.delayTicks();
        if (active > tier.fullTicks()) return;                           // атака "выдохлась"
        Stage stage = stageFor(tier, active);

        long now = level.getGameTime();
        Map<Integer, Long> lastHit = CHARGE_LAST_HIT.computeIfAbsent(player.getUUID(), k -> new HashMap<>());

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(SpearItem.MAX_REACH));

        // скорость атакующего вдоль взгляда, блоков/сек (верхом - скорость скакуна: игрок едет вместе с ним)
        Vec3 pv = player.position().subtract(player.xo, player.yo, player.zo);
        double attackerSpeed = pv.dot(look) * 20.0;

        for (Entity e : level.getEntities(player, new AABB(eye, end).inflate(1.0),
                x -> x.isAlive() && x.isPickable() && !x.isSpectator()
                        && x != player.getVehicle() && !player.isPassengerOfSameVehicle(x))) {
            Long last = lastHit.get(e.getId());
            if (last != null && now - last < REHIT_TICKS) continue;       // пауза 10 тиков на одну цель
            Vec3 point = targetPoint(level, player, e, eye, end);
            if (point == null) continue;

            Vec3 tv = e.position().subtract(e.xo, e.yo, e.zo);
            double rel = pv.subtract(tv).dot(look) * 20.0;               // скорость сближения
            lastHit.put(e.getId(), now);
            if (rel < DAMAGE_SPEED) continue;                             // слишком медленно - урона нет

            DamageSource source = player.damageSources().playerAttack(player);
            float base = (float) (tier.chargeMult() * rel);               // урон = множитель * скорость
            float damage = EnchantmentHelper.modifyDamage(level, stack, e, source, base);

            if (e.hurt(source, damage)) {
                if (stage != Stage.DISENGAGED && attackerSpeed >= KNOCKBACK_SPEED) knock(player, stack, e, 0.5);
                if (stage == Stage.ENGAGED && attackerSpeed >= tier.dismountSpeed()) { // выбивание из седла
                    e.ejectPassengers();
                    if (e.isPassenger()) e.stopRiding();
                }
                EnchantmentHelper.doPostAttackEffects(level, e, source);
                stack.hurtAndBreak(1, player, slotOf(player));
                player.causeFoodExhaustion(0.1F);
                float extra = (float) Math.min(rel / 40.0, 0.5);
                SpearSounds.hit(level, e, tier, extra);
                level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                        SoundSource.PLAYERS, 0.8F, 0.9F + extra);
            }
        }
    }

    // ------------------------------------------------------------------ общее

    /**
     * Точка попадания по хитбоксу цели (с запасом 0.125). Возвращает null, если не попали
     * или путь закрыт твёрдым блоком; паутина и высокая трава не мешают.
     */
    private static Vec3 targetPoint(ServerLevel level, ServerPlayer player, Entity e, Vec3 eye, Vec3 end) {
        AABB box = e.getBoundingBox().inflate(SpearItem.HITBOX_MARGIN);
        Vec3 point = box.contains(eye) ? eye : box.clip(eye, end).orElse(null);
        if (point == null) return null;
        boolean blocked = level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS;
        return blocked ? null : point;
    }

    private static void knock(ServerPlayer player, ItemStack stack, Entity target, double base) {
        if (!(target instanceof LivingEntity living)) return;
        int kb = ModEnchantments.level(player.level(), stack, Enchantments.KNOCKBACK);
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        living.knockback(base + 0.5 * kb, Mth.sin(yaw), -Mth.cos(yaw));
    }

    private static EquipmentSlot slotOf(ServerPlayer player) {
        return player.getUsedItemHand() == InteractionHand.OFF_HAND && player.isUsingItem()
                ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
    }
}
