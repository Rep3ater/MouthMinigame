package ladysnake.mouthminigame.common.cutscene;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Server-side payload registration. The client installs the real handler in
 * {@code CutsceneClientNetworking}.
 */
public final class CutsceneNetworking {
    private CutsceneNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1.0.0");
        registrar.playToClient(CutscenePayload.TYPE, CutscenePayload.STREAM_CODEC, (payload, context) -> {});
    }
}