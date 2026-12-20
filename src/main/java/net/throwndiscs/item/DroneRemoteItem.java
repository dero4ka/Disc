package net.throwndiscs.item;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.throwndiscs.entity.DroneEntity;
import net.throwndiscs.registry.ModEntities;

/**
 * Пульт FPV-дрона.
 * 1-е нажатие (ПКМ): перед игроком появляется дрон.
 * 2-е нажатие: включается управление дроном (камера дрона, экран FPV).
 * Перезарядка пульта (1 минута) включается только после взрыва дрона (DroneEntity.detonate).
 * Shift+ПКМ: убрать дрон (например, чтобы выпустить новый в другом месте).
 */
public class DroneRemoteItem extends Item {
    public DroneRemoteItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            handle(level, sp);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private void handle(Level level, ServerPlayer player) {
        UUID id = player.getUUID();
        DroneEntity old = DroneEntity.registered(id);
        DroneEntity drone = old != null && old.isAlive() && old.level() == level ? old : null;

        if (player.isShiftKeyDown()) { // убрать дрон
            if (drone != null) {
                drone.discard();
                player.displayClientMessage(Component.translatable("message.throwndiscs.drone.dismissed"), true);
            }
            return;
        }
        if (drone == null) { // 1-е нажатие: выпустить
            if (old != null) old.discard();
            spawn(level, player);
            player.displayClientMessage(Component.translatable("message.throwndiscs.drone.spawned"), true);
            return;
        }
        // 2-е нажатие: сесть за управление
        if (drone.distanceTo(player) > DroneEntity.MAX_RANGE * 0.9) {
            player.displayClientMessage(Component.translatable("message.throwndiscs.drone.too_far"), true);
            return;
        }
        drone.startControl(player); // перезарядки здесь нет: она включается только после взрыва дрона
    }

    private static void spawn(Level level, ServerPlayer player) {
        DroneEntity drone = new DroneEntity(ModEntities.DRONE.get(), level);
        double yawRad = player.getYRot() * (Math.PI / 180.0);
        Vec3 ahead = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 pos = player.position().add(ahead.scale(1.4)).add(0.0, 0.1, 0.0);
        drone.setPos(pos.x, pos.y, pos.z);
        if (!level.noCollision(drone)) {                 // перед игроком стена - ставим над ним
            Vec3 up = player.position().add(0.0, player.getBbHeight() + 0.2, 0.0);
            drone.setPos(up.x, up.y, up.z);
        }
        drone.setYRot(player.getYRot());
        drone.setXRot(0.0F);
        drone.setOwner(player);
        level.addFreshEntity(drone);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.6F);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.throwndiscs.drone_remote.deploy").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.throwndiscs.drone_remote.pilot").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.throwndiscs.drone_remote.controls").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.throwndiscs.drone_remote.boom").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.throwndiscs.drone_remote.dismiss").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.throwndiscs.drone_remote.cooldown").withStyle(ChatFormatting.DARK_GRAY));
    }
}
