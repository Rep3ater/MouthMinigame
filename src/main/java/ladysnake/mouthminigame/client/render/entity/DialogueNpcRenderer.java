package ladysnake.mouthminigame.client.render.entity;

import ladysnake.mouthminigame.common.entity.DialogueNpc;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class DialogueNpcRenderer extends MobRenderer<DialogueNpc, PlayerModel<DialogueNpc>> {
    private final ResourceLocation texture;

    public DialogueNpcRenderer(EntityRendererProvider.Context context, String skin) {
        this(context, ResourceLocation.withDefaultNamespace("textures/entity/player/wide/" + skin + ".png"), false);
    }

    public DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture) {
        this(context, texture, true);
    }

    private DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture, boolean slim) {
        super(context, new PlayerModel<>(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim) {
            @Override
            public void setupAnim(DialogueNpc npc, float walk, float speed, float age, float yaw, float pitch) {
                super.setupAnim(npc, walk, speed, age, yaw, pitch);
                switch (npc.gesture()) {
                    case NOD -> head.xRot += Mth.sin(age * 0.55F) * 0.16F;
                    case POINT -> {
                        rightArm.xRot = -1.18F;
                        rightArm.yRot = -0.16F;
                    }
                    case TRUMPET -> {
                        rightArm.xRot = -1.45F;
                        rightArm.yRot = -0.35F;
                        head.xRot -= 0.16F;
                    }
                    case DRINK -> {
                        leftArm.xRot = -2.12F;
                        leftArm.yRot = 0.48F;
                        head.xRot -= 0.25F;
                    }
                    default -> { }
                }
                hat.copyFrom(head);
                rightSleeve.copyFrom(rightArm);
                leftSleeve.copyFrom(leftArm);
            }
        }, 0.5F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        this.texture = texture;
    }

    @Override
    public ResourceLocation getTextureLocation(DialogueNpc npc) {
        ResourceLocation customSkin = npc.getCustomSkin();
        return customSkin != null ? customSkin : texture;
    }
}
