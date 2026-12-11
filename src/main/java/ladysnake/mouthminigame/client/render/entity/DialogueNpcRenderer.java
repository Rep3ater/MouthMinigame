package ladysnake.mouthminigame.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import ladysnake.mouthminigame.common.entity.DialogueNpc;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class DialogueNpcRenderer extends MobRenderer<DialogueNpc, PlayerModel<DialogueNpc>> {
    private final ResourceLocation texture;
    private final boolean fallbackSlim;
    private final PlayerModel<DialogueNpc> wideModel;
    private final PlayerModel<DialogueNpc> slimModel;

    public DialogueNpcRenderer(EntityRendererProvider.Context context, String skin) {
        this(context, ResourceLocation.withDefaultNamespace("textures/entity/player/wide/" + skin + ".png"), false);
    }

    public DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture) {
        this(context, texture, true);
    }

    private DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture, boolean slim) {
        this(context, texture, slim, createModel(context, false), createModel(context, true));
    }

    private DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture, boolean slim,
                                PlayerModel<DialogueNpc> wideModel, PlayerModel<DialogueNpc> slimModel) {
        super(context, slim ? slimModel : wideModel, 0.5F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        this.texture = texture;
        this.fallbackSlim = slim;
        this.wideModel = wideModel;
        this.slimModel = slimModel;
    }

    private static PlayerModel<DialogueNpc> createModel(EntityRendererProvider.Context context, boolean slim) {
        return new PlayerModel<>(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim) {
            private final ModelPart[] animatedParts = {head, body, rightArm, leftArm, rightLeg, leftLeg};
            private CastleNpcAnimation animation;

            @Override
            public void setupAnim(DialogueNpc npc, float walk, float speed, float age, float yaw, float pitch) {
                // These models are reused for every NPC of the same arm width.
                for (ModelPart part : animatedParts) part.resetPose();
                riding |= npc.getPose() == net.minecraft.world.entity.Pose.SITTING;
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
                    case SWEEP -> play(npc, "maid_sweep", age, speed);
                    case LAUNDRY -> play(npc, "cleaning_clothes", age, speed);
                    case GUARD -> play(npc, "knight_guard", age, speed);
                    case INVENTORY -> {
                        head.xRot = 0.42F;
                        rightArm.xRot = -1.12F + Mth.sin(age * 0.31F) * 0.09F;
                        rightArm.yRot = -0.29F;
                        leftArm.xRot = -0.83F;
                        leftArm.yRot = 0.31F;
                    }
                    case TEND -> {
                        float reach = (1 + Mth.sin(age * 0.18F)) * 0.5F;
                        head.xRot = 0.30F + reach * 0.22F;
                        body.xRot = reach * 0.18F;
                        rightArm.xRot = -0.37F - reach * 0.78F;
                        rightArm.zRot = -reach * 0.48F;
                    }
                    case SERVE -> {
                        float tick = npc.gestureAge() + age - npc.tickCount;
                        float raise = Mth.clamp(tick / 10.0F, 0, 1) * Mth.clamp((DialogueNpc.SERVE_TICKS - tick) / 12.0F, 0, 1);
                        float pour = Mth.clamp((tick - 13) / 8.0F, 0, 1) * Mth.clamp((46 - tick) / 8.0F, 0, 1);
                        rightArm.xRot -= raise * (1.07F + pour * 0.28F);
                        rightArm.yRot -= raise * 0.26F;
                        rightArm.zRot -= pour * 0.72F;
                        leftArm.xRot -= pour * 0.78F;
                        head.xRot += pour * 0.19F;
                    }
                    case STRIKE -> {
                        float progress = Mth.clamp((npc.gestureAge() + age - npc.tickCount) / 10.0F, 0, 1);
                        float arc = Mth.sin(progress * Mth.PI);
                        rightArm.xRot = Mth.lerp(progress, -1.9F, -0.45F);
                        rightArm.yRot = Mth.lerp(progress, -0.75F, 0.36F);
                        rightArm.zRot -= 0.32F * arc;
                        body.yRot = (0.5F - progress) * arc;
                        leftArm.xRot -= 0.52F * arc;
                    }
                    case TREMBLE -> {
                        float shake = Mth.sin(age * 2.8F) * 0.09F;
                        body.zRot = shake;
                        body.xRot = Mth.sin(age * 5.4F) * 0.035F;
                        head.zRot = -shake * 1.4F;
                        rightArm.xRot = 0.22F + shake * 2.4F;
                        leftArm.xRot = 0.22F - shake * 2.4F;
                        rightArm.zRot = 0.12F + shake;
                        leftArm.zRot = -0.12F - shake;
                        rightLeg.zRot = shake * 0.35F;
                        leftLeg.zRot = -shake * 0.35F;
                    }
                    case SPEAR_WALK -> {
                        rightArm.xRot = -1.22F + Mth.sin(age * 0.45F) * 0.08F;
                        rightArm.yRot = -0.12F;
                        leftArm.xRot *= 0.35F;
                    }
                    case SPEAR_STAB -> {
                        float progress = Mth.clamp((npc.gestureAge() + age - npc.tickCount) / 24.0F, 0, 1);
                        float thrust = Mth.clamp((progress - 0.22F) / 0.48F, 0, 1);
                        float recover = Mth.clamp((progress - 0.72F) / 0.28F, 0, 1);
                        rightArm.xRot = Mth.lerp(recover, Mth.lerp(thrust, -1.2F, 1.35F), -1.05F);
                        rightArm.yRot = Mth.lerp(thrust, -0.18F, 0.12F);
                        body.xRot = 0.14F * thrust;
                        body.yRot = 0.22F * thrust;
                        head.xRot -= 0.10F * thrust;
                        leftArm.xRot = -0.35F - 0.18F * thrust;
                    }
                    case DRAG -> {
                        rightArm.xRot = 0.58F + Mth.sin(age * 0.22F) * 0.035F;
                        rightArm.yRot = -0.25F;
                        leftArm.xRot = 0.20F;
                        body.xRot = 0.04F;
                    }
                    case SLEEP -> play(npc, "asmoday_sleep", age, speed);
                    default -> { }
                }
                hat.copyFrom(head);
                jacket.copyFrom(body);
                rightSleeve.copyFrom(rightArm);
                leftSleeve.copyFrom(leftArm);
                rightPants.copyFrom(rightLeg);
                leftPants.copyFrom(leftLeg);
            }

            private void play(DialogueNpc npc, String clip, float age, float speed) {
                if (animation == null) animation = new CastleNpcAnimation();
                animation.apply(this, npc, clip, age, speed);
            }
        };
    }

    @Override
    public void render(DialogueNpc npc, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        var previous = model;
        model = NpcSkins.resolve(npc, texture, fallbackSlim).slim() ? slimModel : wideModel;
        pose.pushPose();
        if (npc.getPose() == net.minecraft.world.entity.Pose.SITTING) pose.translate(0, -0.60D, 0);
        try {
            super.render(npc, yaw, partialTick, pose, buffers, light);
        } finally {
            pose.popPose();
            model = previous;
        }
    }

    @Override
    public ResourceLocation getTextureLocation(DialogueNpc npc) {
        return NpcSkins.resolve(npc, texture, fallbackSlim).textureFor(npc);
    }
}
