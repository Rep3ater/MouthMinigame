package ladysnake.mouthminigame.common.cutscene;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> client cutscene control. Non-negative values select a Cutscene.Type ordinal; -1 closes it.
 */
public record CutscenePayload(int cutscene) implements CustomPacketPayload {
    public static final Type<CutscenePayload> TYPE = new Type<>(MouthMinigameMod.id("cutscene_payload"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CutscenePayload> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, CutscenePayload::cutscene, CutscenePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}