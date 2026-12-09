package ladysnake.mouthminigame.client.network;

import ladysnake.mouthminigame.client.gui.CutsceneScreen;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.network.CutscenePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class CutsceneClientNetworking {
    private CutsceneClientNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1.0.0");
        registrar.playToClient(CutscenePayload.TYPE, CutscenePayload.STREAM_CODEC, (payload, context) ->
            context.enqueueWork(() -> {
                Minecraft mc = Minecraft.getInstance();
                if (payload.cutscene() < 0) {
                    if (mc.screen instanceof CutsceneScreen) {
                        mc.setScreen(null);
                    }
                    return;
                }
                if (payload.cutscene() >= Cutscene.Type.values().length) {
                    return;
                }
                mc.setScreen(new CutsceneScreen(Cutscene.Type.values()[payload.cutscene()]));
            })
        );
    }
}