package net.throwndiscs.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.throwndiscs.ThrownDiscs;

/**
 * Копьё (механика 1.21.11):
 *  - тычок (ЛКМ): урон по тиру, кулдаун по тиру, дальность 4.5, минимальная дальность 2,
 *    пробивает нескольких врагов, не критует;
 *  - заряженная атака (зажать ПКМ): урон растёт со скоростью, три стадии (Захват / Усталость / Расцепление);
 *  - зачарование "Выпад": тычок толкает вперёд за счёт сытости.
 */
public class SpearItem extends Item {
    public static final double MAX_REACH = 4.5;
    public static final double MIN_REACH = 2.0;
    public static final double HITBOX_MARGIN = 0.125;
    private static final double REACH_BONUS = MAX_REACH - 3.0;

    private final SpearTier tier;

    public SpearItem(SpearTier tier) {
        super(properties(tier));
        this.tier = tier;
    }

    private static Item.Properties properties(SpearTier tier) {
        ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, tier.damage() - 1.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, tier.speed() - 4.0, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ThrownDiscs.MODID, "spear_reach"),
                                REACH_BONUS, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
        Item.Properties p = new Item.Properties()
                .durability(tier.durability())
                .component(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
        if (tier == SpearTier.NETHERITE) p = p.fireResistant();
        return p;
    }

    public SpearTier getTier() {
        return tier;
    }

    @Override
    public int getEnchantmentValue() {
        return tier.enchantability();
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return tier.repair().test(repair);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    /** Копьём нельзя ломать блоки: ЛКМ всегда делает тычок. */
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    // ---- заряженная атака: зажать ПКМ ----

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE; // SPEAR - анимация трезубца, с плоской моделью копья раздувает предмет перед камерой
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) SpearCombat.startCharge(player);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) return;
        int held = getUseDuration(stack, entity) - remainingUseDuration;
        SpearCombat.chargeTick(player, stack, tier, held);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeCharged) {
        if (!level.isClientSide) SpearCombat.endCharge(entity);
    }
}
