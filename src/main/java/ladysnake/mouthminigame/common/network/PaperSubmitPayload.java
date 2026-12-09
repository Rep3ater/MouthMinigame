package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PaperSubmitPayload(int mobId, String answer) implements CustomPacketPayload {
    public static final Type<PaperSubmitPayload> TYPE = new Type<>(MouthMinigameMod.id("submit_paper_answer"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PaperSubmitPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PaperSubmitPayload::mobId,
            ByteBufCodecs.STRING_UTF8, PaperSubmitPayload::answer,
            PaperSubmitPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}