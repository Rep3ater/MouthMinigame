package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.client.network.VodkaShotClientNetworking;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.DistExecutor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class VodkaShotNetworking {
    private VodkaShotNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        // Register this payload exactly once on each physical side. The client-only
        // animation code is dispatched only when running on the physical client.
        event.registrar("1.0.0").playToClient(
                VodkaShotAnimationPayload.TYPE,
                VodkaShotAnimationPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        DistExecutor.unsafeRunWhenOn(
                                Dist.CLIENT,
                                () -> () -> VodkaShotClientNetworking.handle(payload)
                        )
                )
        );
    }
}
