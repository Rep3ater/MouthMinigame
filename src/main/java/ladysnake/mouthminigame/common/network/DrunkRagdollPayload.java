package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server: the drunk player lost (true) or regained (false) their balance. */
public record DrunkRagdollPayload(boolean fallen) implements CustomPacketPayload {
    public static final Type<DrunkRagdollPayload> TYPE =
            new Type<>(MouthMinigameMod.id("drunk_ragdoll"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DrunkRagdollPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL,
                    DrunkRagdollPayload::fallen,
                    DrunkRagdollPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
