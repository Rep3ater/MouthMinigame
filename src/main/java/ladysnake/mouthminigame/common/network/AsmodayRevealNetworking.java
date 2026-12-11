package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server validation for player-view reveal signals. */
public final class AsmodayRevealNetworking {
    private AsmodayRevealNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1.0.0").playToServer(
            AsmodayRevealPayload.TYPE,
            AsmodayRevealPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (!(context.player() instanceof ServerPlayer player)) return;
                if (player.serverLevel().getEntity(payload.entityId()) instanceof AsmodayEntity asmoday) {
                    asmoday.onClientReveal(player);
                }
            })
        );
    }
}
