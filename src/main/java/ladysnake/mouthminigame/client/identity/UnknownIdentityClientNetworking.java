package ladysnake.mouthminigame.client.identity;

import ladysnake.mouthminigame.common.identity.UnknownIdentitySyncPayload;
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