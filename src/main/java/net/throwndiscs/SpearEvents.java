package net.throwndiscs;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.throwndiscs.item.SpearCombat;
import net.throwndiscs.item.SpearItem;
import net.throwndiscs.item.SpearSounds;

@EventBusSubscriber(modid = ThrownDiscs.MODID)
public class SpearEvents {

    /** Обычный клик ЛКМ по существу = тычок копьём. */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SpearItem spear)) return;

        Entity target = event.getTarget();
        double dist = Math.sqrt(target.getBoundingBox().distanceToSqr(player.getEyePosition()));
        if (dist < SpearItem.MIN_REACH) { // слишком близко - тычок не наносит урон
            event.setCanceled(true);
            return;
        }
        if (player instanceof ServerPlayer sp) {
            if (!SpearCombat.markJab(sp, spear.getTier())) { // принудительный кулдаун тычка
                event.setCanceled(true);
                return;
            }
            SpearSounds.jab(sp.level(), sp, spear.getTier());
            float strength = sp.getAttackStrengthScale(0.5F);
            SpearCombat.lunge(sp, stack);
            SpearCombat.jabHits(sp, stack, target, strength); // пробивает остальных на линии
        }
    }

    /** Копьём нельзя ломать блоки. */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getItemStack().getItem() instanceof SpearItem) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SpearCombat.forget(event.getEntity().getUUID());
    }
}
