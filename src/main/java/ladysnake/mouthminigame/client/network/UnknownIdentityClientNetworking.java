package ladysnake.mouthminigame.client.network;

import ladysnake.mouthminigame.client.UnknownIdentityClientState;
import ladysnake.mouthminigame.common.network.UnknownIdentitySyncPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class UnknownIdentityClientNetworking {
    private UnknownIdentityClientNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1.0.0").playToClient(
            UnknownIdentitySyncPayload.TYPE,
            UnknownIdentitySyncPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() ->
                UnknownIdentityClientState.acceptSync(payload.entityId(), payload.visible()))
        );
    }
}