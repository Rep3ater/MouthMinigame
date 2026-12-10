package ladysnake.mouthminigame.client.network;

import com.mojang.logging.LogUtils;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.network.VodkaShotAnimationPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

public final class VodkaShotClientNetworking {
    private static final Logger LOGGER = LogUtils.getLogger();

    private VodkaShotClientNetworking() {}

    public static void handle(VodkaShotAnimationPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            LOGGER.warn("Received vodka shot animation packet before the client level was ready.");
            return;
        }

        Entity entity = minecraft.level.getEntity(payload.playerId());
        if (!(entity instanceof AbstractClientPlayer player)) {
            LOGGER.warn("Could not find client player {} for vodka shot animation.", payload.playerId());
            return;
        }

        Object layer = PlayerAnimationAccess.getPlayerAnimationLayer(
                player,
                MouthMinigameMod.id("vodka_shot_layer")
        );
        if (!(layer instanceof PlayerAnimationController controller)) {
            LOGGER.error("Vodka shot animation layer is missing for player {}. PAL layer registration did not attach.", player.getName().getString());
            return;
        }

        boolean started = controller.triggerAnimation(MouthMinigameMod.id("shot"));
        if (!started) {
            LOGGER.error("PAL could not find animation mouthminigame:shot. Check that vodka.shot.json is loaded from assets/mouthminigame/player_animations and contains the animation key 'shot'.");
        } else {
            LOGGER.debug("Started PAL animation mouthminigame:shot for player {}.", player.getName().getString());
        }
    }
}
