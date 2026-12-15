package net.throwndiscs.registry;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.item.DiscAbilities;
import net.throwndiscs.item.DiscItem;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThrownDiscs.MODID);

    public static final DeferredItem<DiscItem> DIAMOND_DISC = ITEMS.register("diamond_disc",
            () -> new DiscItem(new Item.Properties().stacksTo(16), DiscAbilities.DIAMOND));
}
