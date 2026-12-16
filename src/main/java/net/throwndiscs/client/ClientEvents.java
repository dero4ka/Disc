package net.throwndiscs.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.item.SpearItem;
import net.throwndiscs.network.JabPayload;

@EventBusSubscriber(modid = ThrownDiscs.MODID, value = Dist.CLIENT)
public class ClientEvents {
    /** ЛКМ в воздух копьём: сервер сам не узнает о клике, поэтому шлём пакет. */
    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (event.getItemStack().getItem() instanceof SpearItem) {
            PacketDistributor.sendToServer(new JabPayload());
        }
    }

    /** ЛКМ по блоку копьём: тоже тычок (блок не ломается - это отменяет общий обработчик). */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()
                && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START
                && event.getItemStack().getItem() instanceof SpearItem) {
            PacketDistributor.sendToServer(new JabPayload());
        }
    }
}
