package net.throwndiscs.client;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.entity.DiscEntity;
import net.throwndiscs.network.GrapplePayload;
import net.throwndiscs.registry.ModEnchantments;

@EventBusSubscriber(modid = ThrownDiscs.MODID, value = Dist.CLIENT)
public class ClientEvents {
    /** Shift+ПКМ пустой рукой в воздух: сервер о таком клике не узнает сам, поэтому шлём пакет. */
    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        if (event.getHand() == InteractionHand.MAIN_HAND
                && event.getEntity().isShiftKeyDown() && event.getItemStack().isEmpty()) {
            PacketDistributor.sendToServer(new GrapplePayload());
        }
    }

    /** То же при наведении на блок: если в полёте свой диск с Крюком - тянемся, а блок не открываем. */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        if (player.isShiftKeyDown() && event.getItemStack().isEmpty() && hasGrappleDisc(player)) {
            PacketDistributor.sendToServer(new GrapplePayload());
            event.setCanceled(true);
        }
    }

    private static boolean hasGrappleDisc(Player player) {
        for (DiscEntity d : player.level().getEntitiesOfClass(DiscEntity.class,
                player.getBoundingBox().inflate(128.0), e -> e.getOwner() == player)) {
            if (ModEnchantments.level(player.level(), d.getItem(), ModEnchantments.GRAPPLE) > 0) return true;
        }
        return false;
    }
}
