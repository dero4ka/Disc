package net.throwndiscs.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.entity.DroneType;
import net.throwndiscs.registry.ModEntities;

@EventBusSubscriber(modid = ThrownDiscs.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DISC.get(), DiscRenderer::new);
        for (DroneType type : DroneType.values()) {
            DroneModels.Spec spec = DroneModels.of(type);
            event.registerEntityRenderer(ModEntities.of(type).get(), context -> new DroneRenderer(context, spec));
        }
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (DroneType type : DroneType.values()) {
            DroneModels.Spec spec = DroneModels.of(type);
            event.registerLayerDefinition(spec.layer(), spec.definition());
        }
    }

    /** Экран FPV-дрона рисуется поверх всего интерфейса (сам проверяет, включён ли режим). */
    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(DroneOsd.ID, DroneOsd::render);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(DroneFpv.EXIT_KEY);
    }
}
