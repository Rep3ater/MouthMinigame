package ladysnake.mouthminigame.client.network;

import ladysnake.mouthminigame.client.gui.PaperScreen;
import ladysnake.mouthminigame.common.entity.pvp.QuizPaper;
import ladysnake.mouthminigame.common.network.PaperOpenPayload;
import ladysnake.mouthminigame.common.network.PaperSubmitPayload;
import ladysnake.mouthminigame.common.network.PaperNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class PaperClientNetworking {
    private PaperClientNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1.0.0");
        registrar.playToClient(
            PaperOpenPayload.TYPE,
            PaperOpenPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (payload.paperType() < 0 || payload.paperType() >= QuizPaper.values().length) {
                    return;
                }
                Minecraft.getInstance().setScreen(new PaperScreen(payload.mobId(), QuizPaper.values()[payload.paperType()]));
            })
        );
        registrar.playToServer(PaperSubmitPayload.TYPE, PaperSubmitPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                PaperNetworking.handleSubmit(player, payload);
            }
        }));
    }
}