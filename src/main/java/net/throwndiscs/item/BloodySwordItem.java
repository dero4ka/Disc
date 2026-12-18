package net.throwndiscs.item;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class BloodySwordItem extends SwordItem {
    private static final Tier BLOOD_TIER = new Tier() {
        @Override
        public int getUses() {
            return Tiers.NETHERITE.getUses() + 450;
        }

        @Override
        public float getSpeed() {
            return Tiers.NETHERITE.getSpeed();
        }

        @Override
        public float getAttackDamageBonus() {
            return 5.0f;
        }

        @Override
        public net.minecraft.world.level.block.state.BlockState getCorrectBlockForDrops(net.minecraft.world.level.block.state.BlockState state) {
            return Tiers.NETHERITE.getCorrectBlockForDrops(state);
        }

        @Override
        public net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return Tiers.NETHERITE.getEnchantmentValue() + 4;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Blocks.CRYING_OBSIDIAN);
        }
    };

    private static final DustParticleOptions BLOOD_DUST =
            new DustParticleOptions(new Vector3f(0.82f, 0.04f, 0.08f), 1.15f);

    public BloodySwordItem() {
        super(BLOOD_TIER, new Item.Properties()
                .rarity(Rarity.EPIC)
                .fireResistant()
                .attributes(SwordItem.createAttributes(BLOOD_TIER, 4, -2.2f)));
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        Level level = target.level();
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            Vec3 pos = target.position().add(0, target.getBbHeight() * 0.6, 0);
            serverLevel.sendParticles(BLOOD_DUST, pos.x, pos.y, pos.z, 18, 0.35, 0.4, 0.35, 0.08);
            serverLevel.sendParticles(ParticleTypes.DRIPPING_DRIPSTONE_LAVA, pos.x, pos.y, pos.z, 6, 0.25, 0.3, 0.25, 0.02);
            serverLevel.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.9f, 0.7f);

            if (attacker instanceof Player player && player.getHealth() < player.getMaxHealth()) {
                player.heal(1.0f);
            }
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (isSelected && level.isClientSide && level.random.nextInt(4) == 0) {
            double x = entity.getX() + (level.random.nextDouble() - 0.5) * 0.7;
            double y = entity.getY() + 0.9 + level.random.nextDouble() * 0.6;
            double z = entity.getZ() + (level.random.nextDouble() - 0.5) * 0.7;
            level.addParticle(BLOOD_DUST, x, y, z, 0.0, -0.04, 0.0);
            if (level.random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.FALLING_DRIPSTONE_LAVA, x, y + 0.2, z, 0.0, -0.06, 0.0);
            }
        }
    }
}
