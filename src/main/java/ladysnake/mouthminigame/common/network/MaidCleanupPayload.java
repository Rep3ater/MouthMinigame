package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> tracking clients: remove nearby PixelGore blood FX and ground stains. */
public record MaidCleanupPayload(double x, double y, double z, float radius) implements CustomPacketPayload {
    public static final Type<MaidCleanupPayload> TYPE =
        new Type<>(MouthMinigameMod.id("maid_cleanup"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MaidCleanupPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.DOUBLE, MaidCleanupPayload::x,
            ByteBufCodecs.DOUBLE, MaidCleanupPayload::y,
            ByteBufCodecs.DOUBLE, MaidCleanupPayload::z,
            ByteBufCodecs.FLOAT, MaidCleanupPayload::radius,
            MaidCleanupPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}