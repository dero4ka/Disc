package net.throwndiscs;

import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.throwndiscs.item.DiscItem;
import net.throwndiscs.item.SpearItem;
import net.throwndiscs.registry.ModEntities;
import net.throwndiscs.registry.ModItems;

@Mod(ThrownDiscs.MODID)
public class ThrownDiscs {
    public static final String MODID = "throwndiscs";

    public ThrownDiscs(IEventBus modBus) {
        ModItems.ITEMS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        modBus.addListener(this::addToCreativeTabs);
    }

    private void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            ModItems.ITEMS.getEntries().forEach(entry -> {
                if (entry.get() instanceof DiscItem || entry.get() instanceof SpearItem) event.accept(entry.get()); // призрачные диски не показываем
            });
        }
    }
}
