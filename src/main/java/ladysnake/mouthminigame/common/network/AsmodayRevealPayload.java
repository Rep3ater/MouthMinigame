package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server signal that this Asmoday was actually rendered in the local player's view. */
public record AsmodayRevealPayload(int entityId) implements CustomPacketPayload {
    public static final Type<AsmodayRevealPayload> TYPE =
        new Type<>(MouthMinigameMod.id("asmoday_reveal"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AsmodayRevealPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AsmodayRevealPayload::entityId,
            AsmodayRevealPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
