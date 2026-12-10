package ladysnake.mouthminigame.client.network;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.network.VodkaShotAnimationPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class VodkaShotClientNetworking {
    private VodkaShotClientNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1.0.0").playToClient(
                VodkaShotAnimationPayload.TYPE,
                VodkaShotAnimationPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.level == null) {
                        return;
                    }

                    Entity entity = minecraft.level.getEntity(payload.playerId());
                    if (entity instanceof AbstractClientPlayer player) {
                        Object layer = PlayerAnimationAccess.getPlayerAnimationLayer(
                                player,
                                MouthMinigameMod.id("vodka_shot_layer")
                        );
                        if (layer instanceof PlayerAnimationController controller) {
                            controller.triggerAnimation(MouthMinigameMod.id("shot"));
                        }
                    }
                })
        );
    }
}
