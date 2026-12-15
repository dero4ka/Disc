package net.throwndiscs.registry;

import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.item.DiscItem;
import net.throwndiscs.item.DiscTier;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThrownDiscs.MODID);

    public static final DeferredItem<DiscItem> COPPER_DISC =
            ITEMS.register("copper_disc", () -> new DiscItem(DiscTier.COPPER));
    public static final DeferredItem<DiscItem> IRON_DISC =
            ITEMS.register("iron_disc", () -> new DiscItem(DiscTier.IRON));
    public static final DeferredItem<DiscItem> GOLD_DISC =
            ITEMS.register("gold_disc", () -> new DiscItem(DiscTier.GOLD));
    public static final DeferredItem<DiscItem> DIAMOND_DISC =
            ITEMS.register("diamond_disc", () -> new DiscItem(DiscTier.DIAMOND));
    public static final DeferredItem<DiscItem> NETHERITE_DISC =
            ITEMS.register("netherite_disc", () -> new DiscItem(DiscTier.NETHERITE));
}
