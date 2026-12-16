package net.throwndiscs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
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

    // ---- анимация от первого лица (добавка к ванильной, только смещения вперёд/вниз) ----
    private static float appliedY = 0F;
    private static float appliedZ = 0F;

    /**
     * Тычок: копьё резко выбрасывается вперёд. Зарядка (ПКМ): копьё выдвигается вперёд и чуть опускается,
     * как при удержании пики. Смещение откатывается перед отрисовкой второй руки.
     */
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        PoseStack ps = event.getPoseStack();
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (appliedY != 0F || appliedZ != 0F) {
                ps.translate(0.0F, -appliedY, -appliedZ);
                appliedY = 0F;
                appliedZ = 0F;
            }
            return;
        }
        appliedY = 0F;
        appliedZ = 0F;
        if (!(event.getItemStack().getItem() instanceof SpearItem)) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        float dy = 0F;
        float dz = 0F;
        if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND) {
            float ramp = Math.min(1F, (player.getTicksUsingItem() + event.getPartialTick()) / 8F);
            dz = -0.30F * ramp;
            dy = -0.06F * ramp;
        } else {
            float p = event.getSwingProgress();
            if (p > 0F) {
                dz = -0.45F * Mth.sin(Mth.sqrt(p) * (float) Math.PI);
            }
        }
        if (dy != 0F || dz != 0F) {
            ps.translate(0.0F, dy, dz);
            appliedY = dy;
            appliedZ = dz;
        }
    }
}
