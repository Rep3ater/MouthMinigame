package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.common.compat.PixelGoreCompat;
import ladysnake.mouthminigame.common.entity.DialogueNpc;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.Objects;
import java.util.function.Consumer;

/** Server-authoritative maid cleanup and client-side PixelGore visual cleanup signals. */
public final class MaidCleanupNetworking {
    private static volatile Consumer<MaidCleanupPayload> clientHandler = payload -> {};

    private MaidCleanupNetworking() {}

    public static void setClientHandler(Consumer<MaidCleanupPayload> handler) {
        clientHandler = Objects.requireNonNull(handler, "handler");
    }

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1.0.0").playToClient(
            MaidCleanupPayload.TYPE,
            MaidCleanupPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload))
        );
    }

    /**
     * Clears authoritative PixelGore bleed points and asks every client tracking the maid to
     * clean the matching client-side blood decals and active body drips.
     */
    public static void cleanAround(DialogueNpc maid, Vec3 center, double radius) {
        if (!(maid.level() instanceof ServerLevel server)) return;
        PixelGoreCompat.cleanLivingBlood(server, center, radius);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            maid,
            new MaidCleanupPayload(center.x, center.y, center.z, (float) radius)
        );
    }
}