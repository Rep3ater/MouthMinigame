package ladysnake.mouthminigame.common.network;

import java.util.Objects;
import java.util.function.Consumer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class VodkaShotNetworking {
    // The dedicated server has no client animation handler. The physical client
    // installs it from MouthMinigameClient before payload registration runs.
    private static volatile Consumer<VodkaShotAnimationPayload> clientHandler = payload -> {};

    private VodkaShotNetworking() {}

    public static void setClientHandler(Consumer<VodkaShotAnimationPayload> handler) {
        clientHandler = Objects.requireNonNull(handler, "handler");
    }

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        // This is the only registration for this payload on either physical side.
        event.registrar("1.0.0").playToClient(
                VodkaShotAnimationPayload.TYPE,
                VodkaShotAnimationPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload))
        );
    }
}
