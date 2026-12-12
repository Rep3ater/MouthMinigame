package ladysnake.mouthminigame.common.identity;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Clientbound sync for the {@code unknown_identity} skin effect.
 * The entity id is the player's network id; the flag tells the client whether to show the override skin.
 */
public record UnknownIdentitySyncPayload(int entityId, boolean visible) implements CustomPacketPayload {
    public static final Type<UnknownIdentitySyncPayload> TYPE =
        new Type<>(MouthMinigameMod.id("unknown_identity_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UnknownIdentitySyncPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UnknownIdentitySyncPayload::entityId,
            ByteBufCodecs.BOOL, UnknownIdentitySyncPayload::visible,
            UnknownIdentitySyncPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}