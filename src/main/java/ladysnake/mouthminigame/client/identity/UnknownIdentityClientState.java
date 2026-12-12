package ladysnake.mouthminigame.client.identity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.identity.UnknownIdentityEffects;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

public final class UnknownIdentityClientState {
    private static final ResourceLocation SKIN_TEXTURE =
        MouthMinigameMod.id("textures/entity/fresh_moves/unknown_identity.png");
    private static final Map<Integer, Boolean> SYNCED_PLAYERS = new ConcurrentHashMap<>();

    private UnknownIdentityClientState() {}

    public static void acceptSync(int entityId, boolean visible) {
        if (visible) SYNCED_PLAYERS.put(entityId, true);
        else SYNCED_PLAYERS.remove(entityId);
    }

    public static void clear() {
        SYNCED_PLAYERS.clear();
    }

    public static boolean hasOverride(AbstractClientPlayer player) {
        if (player == null) return false;
        if (player.getEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY) != null) return true;
        return Boolean.TRUE.equals(SYNCED_PLAYERS.get(player.getId()));
    }

    public static PlayerSkin resolveOverrideSkin(AbstractClientPlayer player, PlayerSkin base) {
        if (!hasOverride(player) || base == null) return base;
        return new PlayerSkin(
            SKIN_TEXTURE,
            null,
            base.capeTexture(),
            base.elytraTexture(),
            PlayerSkin.Model.SLIM,
            base.secure()
        );
    }
}
