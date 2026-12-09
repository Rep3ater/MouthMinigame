package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import ladysnake.mouthminigame.common.entity.pvp.PaperEntity;
import ladysnake.mouthminigame.common.entity.pvp.QuizPaper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

public final class PaperNetworking {
    private PaperNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1.0.0");
        registrar.playToServer(
            PaperSubmitPayload.TYPE,
            PaperSubmitPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    handleSubmit(player, payload);
                }
            })
        );
        // The server only needs the type registered here; the client installs the real handler.
        registrar.playToClient(PaperOpenPayload.TYPE, PaperOpenPayload.STREAM_CODEC, (payload, context) -> {});
    }

    public static void handleSubmit(ServerPlayer player, PaperSubmitPayload payload) {
        ServerLevel level = player.serverLevel();
        if (!(level.getEntity(payload.mobId()) instanceof AbstractPvpPlayerMob mob)) {
            return;
        }
        if (mob.isFightStarted()) {
            return;
        }
        QuizPaper paper = mob.getPaper();
        if (paper == null) {
            return;
        }
        PaperEntity paperEntity = findPaper(level, mob);
        if (paperEntity != null) {
            paperEntity.discard();
        }
        if (paper.matches(payload.answer())) {
            mob.leave();
            player.sendSystemMessage(Component.literal(paper.displayName() + " leaves!"));
        } else {
            mob.startFight(player);
            player.sendSystemMessage(Component.literal("Wrong! " + mob.getName().getString() + " attacks!"));
        }
    }

    @Nullable
    private static PaperEntity findPaper(ServerLevel level, AbstractPvpPlayerMob mob) {
        return level.getEntitiesOfClass(PaperEntity.class, mob.getBoundingBox().inflate(8.0D), paper -> paper.getOwnerMob() == mob)
            .stream()
            .findFirst()
            .orElse(null);
    }
}