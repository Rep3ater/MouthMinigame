package ladysnake.mouthminigame.client.quiz;

import ladysnake.mouthminigame.common.quiz.PaperNetworking;
import ladysnake.mouthminigame.common.quiz.PaperOpenPayload;
import ladysnake.mouthminigame.common.quiz.PaperSubmitPayload;
import ladysnake.mouthminigame.common.quiz.QuizPaper;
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