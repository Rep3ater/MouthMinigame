package ladysnake.mouthminigame.common.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class VodkaShotNetworking {
    private VodkaShotNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1.0.0").playToClient(
                VodkaShotAnimationPayload.TYPE,
                VodkaShotAnimationPayload.STREAM_CODEC,
                (payload, context) -> {}
        );
    }
}
