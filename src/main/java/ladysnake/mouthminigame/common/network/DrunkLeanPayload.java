package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Drunk body lean in degrees (positive = right).
 * Client -> server: entityId is ignored, the sender is used.
 * Server -> client: the lean of player {@code entityId}.
 */
public record DrunkLeanPayload(int entityId, float lean) implements CustomPacketPayload {
    public static final Type<DrunkLeanPayload> TYPE = new Type<>(MouthMinigameMod.id("drunk_lean"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DrunkLeanPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, DrunkLeanPayload::entityId,
                    ByteBufCodecs.FLOAT, DrunkLeanPayload::lean,
                    DrunkLeanPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
