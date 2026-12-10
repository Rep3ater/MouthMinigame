package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record VodkaShotAnimationPayload(int playerId, String animation) implements CustomPacketPayload {
    public static final Type<VodkaShotAnimationPayload> TYPE =
            new Type<>(MouthMinigameMod.id("vodka_shot_animation"));

    public static final StreamCodec<RegistryFriendlyByteBuf, VodkaShotAnimationPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    VodkaShotAnimationPayload::playerId,
                    ByteBufCodecs.STRING_UTF8,
                    VodkaShotAnimationPayload::animation,
                    VodkaShotAnimationPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
