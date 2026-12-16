package net.throwndiscs.registry;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.item.DiscItem;
import net.throwndiscs.item.DiscTier;
import net.throwndiscs.item.SpearItem;
import net.throwndiscs.item.SpearTier;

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

    public static final DeferredItem<SpearItem> WOODEN_SPEAR =
            ITEMS.register("wooden_spear", () -> new SpearItem(SpearTier.WOOD));
    public static final DeferredItem<SpearItem> STONE_SPEAR =
            ITEMS.register("stone_spear", () -> new SpearItem(SpearTier.STONE));
    public static final DeferredItem<SpearItem> COPPER_SPEAR =
            ITEMS.register("copper_spear", () -> new SpearItem(SpearTier.COPPER));
    public static final DeferredItem<SpearItem> IRON_SPEAR =
            ITEMS.register("iron_spear", () -> new SpearItem(SpearTier.IRON));
    public static final DeferredItem<SpearItem> GOLDEN_SPEAR =
            ITEMS.register("golden_spear", () -> new SpearItem(SpearTier.GOLD));
    public static final DeferredItem<SpearItem> DIAMOND_SPEAR =
            ITEMS.register("diamond_spear", () -> new SpearItem(SpearTier.DIAMOND));
    public static final DeferredItem<SpearItem> NETHERITE_SPEAR =
            ITEMS.register("netherite_spear", () -> new SpearItem(SpearTier.NETHERITE));

    // Призрачные диски: только визуал для копий от "Раздвоения". Предметами в игре не используются,
    // в творческой вкладке их нет, дисками (броском/возвратом) они не являются.
    private static DeferredItem<Item> ghost(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(1)));
    }
    public static final DeferredItem<Item> COPPER_GHOST = ghost("copper_disc_ghost");
    public static final DeferredItem<Item> IRON_GHOST = ghost("iron_disc_ghost");
    public static final DeferredItem<Item> GOLD_GHOST = ghost("gold_disc_ghost");
    public static final DeferredItem<Item> DIAMOND_GHOST = ghost("diamond_disc_ghost");
    public static final DeferredItem<Item> NETHERITE_GHOST = ghost("netherite_disc_ghost");

    public static Item ghostFor(DiscTier tier) {
        return switch (tier) {
            case COPPER -> COPPER_GHOST.get();
            case IRON -> IRON_GHOST.get();
            case GOLD -> GOLD_GHOST.get();
            case DIAMOND -> DIAMOND_GHOST.get();
            case NETHERITE -> NETHERITE_GHOST.get();
        };
    }
}
