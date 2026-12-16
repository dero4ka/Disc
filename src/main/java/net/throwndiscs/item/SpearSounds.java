package net.throwndiscs.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Звуки копья. Оригинальные звуки 1.21.11 (item.spear.*) в 1.21.1 отсутствуют,
 * поэтому берём близкие ванильные: свист трезубца, удар трезубца, рывок (riptide).
 * Поиск по реестру - чтобы не зависеть от типа поля в SoundEvents.
 */
public final class SpearSounds {
    private SpearSounds() {}

    private static SoundEvent get(String path) {
        SoundEvent e = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.withDefaultNamespace(path));
        return e != null ? e : SoundEvents.PLAYER_ATTACK_SWEEP;
    }

    private static void play(Level level, double x, double y, double z, String path, float vol, float pitch) {
        level.playSound(null, x, y, z, get(path), SoundSource.PLAYERS, vol, pitch);
    }

    private static float tierPitch(SpearTier tier) {
        // лёгкие копья звучат выше, тяжёлые - ниже
        return switch (tier) {
            case WOOD -> 1.25F;
            case GOLD -> 1.35F;
            case STONE -> 1.1F;
            case COPPER -> 1.05F;
            case IRON -> 1.0F;
            case DIAMOND -> 0.95F;
            case NETHERITE -> 0.85F;
        };
    }

    /** Замах тычка (item.spear.attack). */
    public static void jab(Level level, Entity user, SpearTier tier) {
        play(level, user.getX(), user.getY(), user.getZ(), "item.trident.throw", 0.55F, tierPitch(tier) + 0.3F);
    }

    /** Попадание тычком / заряженной атакой (item.spear.hit). */
    public static void hit(Level level, Entity target, SpearTier tier, float extraPitch) {
        if (tier == SpearTier.WOOD) {
            play(level, target.getX(), target.getY(), target.getZ(), "entity.player.attack.weak", 1.0F, 0.9F + extraPitch);
        } else {
            play(level, target.getX(), target.getY(), target.getZ(), "item.trident.hit", 0.9F, tierPitch(tier) + extraPitch);
        }
    }

    /** Начало зарядки (item.spear.use). */
    public static void chargeStart(Level level, Entity user, SpearTier tier) {
        play(level, user.getX(), user.getY(), user.getZ(), "item.trident.throw", 0.4F, tierPitch(tier) + 0.45F);
    }

    /** Выпад: звук зависит от уровня зачарования (item.spear.lunge_1..3). */
    public static void lunge(Level level, Entity user, int enchantLevel) {
        int n = Math.max(1, Math.min(3, enchantLevel));
        play(level, user.getX(), user.getY(), user.getZ(), "item.trident.riptide_" + n, 0.5F, 1.3F - 0.1F * n);
    }
}
