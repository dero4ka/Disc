package net.throwndiscs.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.throwndiscs.entity.DiscEntity;

public class DiscItem extends Item {
    private final DiscTier tier;

    public DiscItem(DiscTier tier) {
        super(properties(tier));
        this.tier = tier;
    }

    private static Item.Properties properties(DiscTier tier) {
        // Божественный диск без прочности: hurtAndBreak ничего не делает, диск не ломается (стак - 1)
        Item.Properties p = tier == DiscTier.DIVINE
                ? new Item.Properties().stacksTo(1)
                : new Item.Properties().durability(tier.durability());
        if (tier == DiscTier.NETHERITE) p = p.fireResistant();
        if (tier == DiscTier.DIVINE) p = p.fireResistant().rarity(Rarity.EPIC);
        return p;
    }

    public DiscTier getTier() {
        return tier;
    }

    @Override
    public int getEnchantmentValue() {
        return tier.enchantability();
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(tier.repairItem());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            // Прочность тратится на сам бросок (в творческом режиме - нет)
            ItemStack thrown = stack.copyWithCount(1);
            thrown.hurtAndBreak(1, player,
                    hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);

            if (!thrown.isEmpty()) {
                int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : 40;
                Vec3 look = player.getLookAngle();
                DiscEntity disc = new DiscEntity(level, player, thrown, slot);
                disc.setPos(player.getEyePosition().add(look.scale(0.4)).subtract(0, 0.2, 0));
                disc.setDeltaMovement(look.scale(tier.speed()));
                level.addFreshEntity(disc);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.3F);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        stack.consume(1, player); // в творческом режиме диск остаётся в руке
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
