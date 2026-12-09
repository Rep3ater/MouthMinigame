package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PaperOpenPayload(int mobId, int paperType) implements CustomPacketPayload {
    public static final Type<PaperOpenPayload> TYPE = new Type<>(MouthMinigameMod.id("open_paper"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PaperOpenPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PaperOpenPayload::mobId,
            ByteBufCodecs.VAR_INT, PaperOpenPayload::paperType,
            PaperOpenPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}