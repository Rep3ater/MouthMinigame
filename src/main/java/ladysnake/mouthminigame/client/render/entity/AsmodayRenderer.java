package ladysnake.mouthminigame.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.client.MouthMinigameClient;
import ladysnake.mouthminigame.client.model.AsmodayModel;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class AsmodayRenderer extends DialogueNpcRenderer {
    private final GeoEntityRenderer<AsmodayEntity> finale;

    public AsmodayRenderer(EntityRendererProvider.Context context) {
        super(context, MouthMinigameMod.id("textures/entity/asmoday_player.png"));
        finale = new GeoEntityRenderer<>(context, new AsmodayModel());
    }

    @Override
    public void render(DialogueNpc npc, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        if (npc instanceof AsmodayEntity asmoday) MouthMinigameClient.onAsmodayRendered(asmoday);
        if (npc instanceof AsmodayEntity asmoday && asmoday.isFinaleForm()) {
            finale.render(asmoday, yaw, partialTick, poses, buffers, light);
        } else {
            super.render(npc, yaw, partialTick, poses, buffers, light);
        }
    }
}
