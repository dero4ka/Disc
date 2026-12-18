package net.throwndiscs;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Диск вардена: после попадания цель получает серию ударов "как булавой".
 * Первый удар - сам диск, остальные (TOTAL_HITS - 1) наносятся с интервалом INTERVAL_TICKS:
 * половина урона диска, звуковая волна, подбрасывание, слепота обновляется.
 * Серия на одной цели не накладывается сама на себя.
 */
@EventBusSubscriber(modid = ThrownDiscs.MODID)
public class WardenCombo {
    public static final int TOTAL_HITS = 4;          // вместе с ударом самого диска
    public static final int INTERVAL_TICKS = 4;
    public static final float BLOW_FRACTION = 0.5F;  // доля урона диска за каждый добавочный удар
    public static final int BLINDNESS_TICKS = 100;

    private static final class Combo {
        final ResourceKey<Level> dim;
        final UUID target;
        final UUID owner; // может быть null
        final float damage;
        int blowsLeft;
        int wait = INTERVAL_TICKS;
        Combo(ResourceKey<Level> dim, UUID target, UUID owner, float damage, int blowsLeft) {
            this.dim = dim; this.target = target; this.owner = owner; this.damage = damage; this.blowsLeft = blowsLeft;
        }
    }

    private static final List<Combo> ACTIVE = new ArrayList<>();

    /** Запустить серию на цели (вызывается при попадании диска вардена). */
    public static void start(ServerLevel level, Entity target, Entity owner, float discDamage) {
        if (!(target instanceof LivingEntity)) return;
        for (Combo c : ACTIVE) if (c.target.equals(target.getUUID())) return; // уже идёт
        ACTIVE.add(new Combo(level.dimension(), target.getUUID(), owner != null ? owner.getUUID() : null,
                discDamage * BLOW_FRACTION, TOTAL_HITS - 1));
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (ACTIVE.isEmpty()) return;
        Iterator<Combo> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Combo c = it.next();
            if (!c.dim.equals(level.dimension())) continue;
            Entity t = level.getEntity(c.target);
            if (!(t instanceof LivingEntity target) || !target.isAlive()) { it.remove(); continue; }
            if (--c.wait > 0) continue;
            c.wait = INTERVAL_TICKS;
            blow(level, target, c);
            if (--c.blowsLeft <= 0) it.remove();
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    private static void blow(ServerLevel level, LivingEntity target, Combo c) {
        Entity ownerEntity = c.owner != null ? level.getEntity(c.owner) : null;
        DamageSource src = ownerEntity instanceof Player p ? level.damageSources().playerAttack(p)
                : level.damageSources().generic();
        target.invulnerableTime = 0; // каждый удар серии должен проходить
        target.hurt(src, c.damage);
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINDNESS_TICKS, 0));
        // как при ударе булавой: подбрасывание, звуковая волна, глухой удар
        target.setDeltaMovement(target.getDeltaMovement().add(0.0, 0.3, 0.0));
        target.hurtMarked = true;
        level.sendParticles(ParticleTypes.SONIC_BOOM, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        SoundEvent smash = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.withDefaultNamespace("item.mace.smash_ground"));
        if (smash != null) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), smash, SoundSource.PLAYERS, 0.9F,
                    1.0F + 0.1F * (TOTAL_HITS - 1 - c.blowsLeft));
        }
    }
}
