package net.throwndiscs.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.throwndiscs.GrappleEvents;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.dome.ClientDomeState;

@EventBusSubscriber(modid = ThrownDiscs.MODID, bus = EventBusSubscriber.Bus.MOD)
public class ModNetwork {
    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(GrapplePayload.TYPE, GrapplePayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        GrappleEvents.activate(player);
                    }
                }));
        // Попадание в купол: клиенты рядом запускают волну по сфере (ClientDomeState не использует клиентских классов)
        registrar.playToClient(DomeHitPayload.TYPE, DomeHitPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> ClientDomeState.addHit(payload.entityId(),
                        payload.dx(), payload.dy(), payload.dz(), context.player().level().getGameTime())));
    }
}
