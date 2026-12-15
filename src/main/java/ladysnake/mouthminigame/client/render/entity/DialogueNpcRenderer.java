package ladysnake.mouthminigame.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.castle.FamilyChild;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import ladysnake.mouthminigame.common.entity.BeggarEntity;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ShieldItem;

public class DialogueNpcRenderer extends MobRenderer<DialogueNpc, PlayerModel<DialogueNpc>> {
    private static final float CHILD_SCALE = 0.52F;

    private final ResourceLocation texture;
    private final boolean fallbackSlim;
    private final PlayerModel<DialogueNpc> wideModel;
    private final PlayerModel<DialogueNpc> slimModel;
    private final NpcPregnancyTorso pregnancyTorso;

    public DialogueNpcRenderer(EntityRendererProvider.Context context, String skin) {
        this(context, ResourceLocation.withDefaultNamespace("textures/entity/player/wide/" + skin + ".png"), false);
    }

    public DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture) {
        this(context, texture, true);
    }

    public DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture, boolean slim) {
        this(context, texture, slim, new NpcPregnancyTorso());
    }

    private DialogueNpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture, boolean slim,
                                NpcPregnancyTorso pregnancyTorso) {
        super(context, createModel(slim, pregnancyTorso), 0.5F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<DialogueNpc, PlayerModel<DialogueNpc>>(this) {
            private final ModelPart horns = createHorns();

            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, DialogueNpc npc,
                               float walk, float speed, float partialTick, float age, float yaw, float pitch) {
                if (!(npc instanceof BeggarEntity) || npc.isInvisible()) return;
                var texture = ladysnake.mouthminigame.MouthMinigameMod.id("textures/entity/beggar_horns.png");
                pose.pushPose();
                getParentModel().head.translateAndRotate(pose);
                horns.render(pose, buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(texture)),
                    light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        });
        ModelPart innerArmor = LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.5F), 0.0F), 64, 32).bakeRoot();
        ModelPart outerArmor = LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(1.0F), 0.0F), 64, 32).bakeRoot();
        addLayer(new HumanoidArmorLayer<>(this,
            new HumanoidModel<>(pregnancyTorso.armorModel(innerArmor, 0.5F)),
            new HumanoidModel<>(pregnancyTorso.armorModel(outerArmor, 1.0F)),
            context.getModelManager()));
        this.texture = texture;
        this.fallbackSlim = slim;
        this.wideModel = slim ? createModel(false, pregnancyTorso) : model;
        this.slimModel = slim ? model : createModel(true, pregnancyTorso);
        this.pregnancyTorso = pregnancyTorso;
    }

    private static ModelPart createHorns() {
        var mesh = new net.minecraft.client.model.geom.builders.MeshDefinition();
        mesh.getRoot().addOrReplaceChild("horns", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3.725F, -9F, -0.08F, 1.65F, 1.8F, 1.76F)
            .texOffs(8, 0).addBox(-4.125F, -9.75F, 1F, 1.15F, 1.3F, 1.3F)
            .texOffs(16, 0).addBox(-4.24F, -10.4F, 1.875F, 0.72F, 1.1F, 0.95F)
            .texOffs(0, 0).addBox(2.075F, -9F, -0.08F, 1.65F, 1.8F, 1.76F)
            .texOffs(8, 0).addBox(2.975F, -9.75F, 1F, 1.15F, 1.3F, 1.3F)
            .texOffs(16, 0).addBox(3.52F, -10.4F, 1.875F, 0.72F, 1.1F, 0.95F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 8).bakeRoot().getChild("horns");
    }

    private static PlayerModel<DialogueNpc> createModel(boolean slim,
                                                        NpcPregnancyTorso pregnancyTorso) {
        ModelPart root = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot();
        return new PlayerModel<>(pregnancyTorso.playerModel(root), slim) {
            private final ModelPart[] animatedParts = {head, body, rightArm, leftArm, rightLeg, leftLeg};
            private CastleNpcAnimation animation;

            @Override
            public void setupAnim(DialogueNpc npc, float walk, float speed, float age, float yaw, float pitch) {
                // These models are reused for every NPC of the same arm width.
                for (ModelPart part : animatedParts) part.resetPose();
                riding |= npc.getPose() == Pose.SITTING;
                super.setupAnim(npc, walk, speed, age, yaw, pitch);
                float gestureTick = npc.gestureAge() + age - npc.tickCount;
                switch (npc.gesture()) {
                    case HOLD_HANDS -> {
                        float reach = gestureEnvelope(gestureTick, 48);
                        rightArm.xRot -= reach * 0.86F;
                        rightArm.yRot -= reach * 0.25F;
                        head.zRot += reach * 0.12F;
                    }
                    case SLOW_DANCE -> {
                        float reach = gestureEnvelope(gestureTick, 64);
                        float sway = reach * Mth.sin(gestureTick * 0.21F);
                        body.zRot += sway * 0.15F;
                        head.zRot -= sway * 0.09F;
                        rightArm.xRot -= reach * 1.03F;
                        leftArm.xRot -= reach * 0.88F;
                        rightLeg.xRot += sway * 0.15F;
                        leftLeg.xRot -= sway * 0.15F;
                    }
                    case SHARE_SNACK -> {
                        float reach = gestureEnvelope(gestureTick, 48);
                        float bite = Mth.clamp((gestureTick - 17) / 9, 0, 1) * reach;
                        rightArm.xRot -= reach * 0.91F + bite * 0.87F;
                        rightArm.yRot -= reach * 0.20F;
                        head.xRot += bite * 0.16F;
                    }
                    case WATCH_SKY -> {
                        float gaze = gestureEnvelope(gestureTick, 52);
                        head.xRot = Mth.lerp(gaze, head.xRot, -0.65F);
                        head.yRot += gaze * Mth.sin(gestureTick * 0.08F) * 0.17F;
                    }
                    case NOD -> head.xRot += Mth.sin(age * 0.55F) * 0.16F;
                    case KISS -> {
                        float lean = Mth.sin(Mth.clamp(npc.gestureAge() / 24.0F, 0, 1) * Mth.PI);
                        body.xRot += 0.16F * lean;
                        head.xRot += 0.24F * lean;
                        head.zRot += 0.13F * lean;
                    }
                    case POINT -> {
                        rightArm.xRot = -1.18F;
                        rightArm.yRot = -0.16F;
                    }
                    case HANDSHAKE -> {
                        float reach = gestureEnvelope(gestureTick, 24);
                        rightArm.xRot -= reach * (1.02F + 0.17F * Mth.sin(gestureTick * 0.85F));
                        rightArm.yRot -= reach * 0.17F;
                        body.xRot += reach * 0.10F;
                    }
                    case HEARTFELT -> {
                        float reach = Mth.clamp(gestureTick / 7, 0, 1);
                        rightArm.xRot -= reach * 1.0F;
                        rightArm.yRot -= reach * 0.54F;
                        head.xRot += reach * 0.14F;
                    }
                    case SALUTE -> {
                        float raise = gestureEnvelope(gestureTick, 28);
                        rightArm.xRot -= raise * 2.08F;
                        rightArm.zRot += raise * 0.33F;
                        head.xRot += raise * 0.11F;
                    }
                    case DRILL -> {
                        float ready = gestureEnvelope(gestureTick, 40);
                        float motion = ready * Mth.sin(gestureTick * 0.36F);
                        rightArm.xRot -= ready * 1.05F + motion * 0.46F;
                        leftArm.xRot -= ready * 0.63F - motion * 0.36F;
                        body.yRot += motion * 0.24F;
                    }
                    case EXCHANGE -> {
                        float reach = gestureEnvelope(gestureTick, 24);
                        rightArm.xRot -= reach * 1.27F;
                        leftArm.xRot -= reach * 0.92F;
                        rightArm.yRot -= reach * 0.21F;
                        leftArm.yRot += reach * 0.22F;
                        head.xRot += reach * 0.20F;
                    }
                    case TRUMPET, DUET -> {
                        rightArm.xRot = -1.45F;
                        rightArm.yRot = -0.35F;
                        head.xRot -= 0.16F;
                    }
                    case DRINK -> {
                        leftArm.xRot = -2.12F;
                        leftArm.yRot = 0.48F;
                        head.xRot -= 0.25F;
                    }
                    case SWEEP -> play(npc, "maid_sweep", age, speed, false, false);
                    case LAUNDRY -> play(npc, "cleaning_clothes", age, speed, false, false);
                    case GUARD -> play(npc, "knight_guard", age, speed, true, false);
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
                    case SLEEP -> play(npc, "asmoday_sleep", age, speed, true, false);
                    case ARROGANT_SIT -> play(npc, "purson_arrogant_sit", age, speed, false, false);
                    case BEGGAR_SIT_BEG -> play(npc, "beggar_sit_beg", age, speed, true, false);
                    case BEGGAR_SIT_PLEAD -> play(npc, "beggar_sit_beg_plead", age, speed, false, true);
                    case BEGGAR_SIT_SHIVER -> play(npc, "beggar_sit_shiver", age, speed, false, true);
                    case BEGGAR_SIT_COUGH -> play(npc, "beggar_sit_cough", age, speed, false, true);
                    case BEGGAR_SIT_SIGN -> play(npc, "beggar_sit_sign_hold", age, speed, false, true);
                    case BEGGAR_SLEEP -> play(npc, "beggar_sleep", age, speed, false, true);
                    case BEGGAR_SLEEP_CURLED -> play(npc, "beggar_sleep_curled", age, speed, false, true);
                    case BEGGAR_SLEEP_KNEES -> play(npc, "beggar_sleep_head_knees", age, speed, false, true);
                    case ROBBER_AIM -> play(npc, "beggar_robber_aim", age, speed, true, false);
                    case GUARD_SPIT -> play(npc, "guard_spit", age, speed, true, false);
                    case MUG_GRAB -> {
                        float reach = gestureEnvelope(gestureTick, 18);
                        float snatch = Mth.sin(gestureTick * 0.48F) * 0.28F;
                        body.xRot += reach * 0.22F;
                        rightArm.xRot = -1.15F * reach + snatch;
                        leftArm.xRot = -1.05F * reach - snatch;
                        rightArm.yRot = -0.25F * reach;
                        leftArm.yRot = 0.25F * reach;
                    }
                    default -> { }
                }
                if (npc.getPregnancyProgress() >= 1.0F && npc.getPose() == Pose.STANDING
                    && npc.gesture() == DialogueNpc.Gesture.IDLE && !npc.isAggressive()
                    && !npc.isUsingItem() && speed < 0.15F) {
                    float breath = Mth.sin(age * 0.20F) * 0.035F;
                    body.xRot += 0.12F + breath;
                    head.xRot += 0.20F;
                    rightArm.xRot -= 0.65F + breath;
                    leftArm.xRot -= 0.65F + breath;
                    rightArm.yRot -= 0.30F;
                    leftArm.yRot += 0.30F;
                }
                if (npc.isUsingItem() && npc.getUseItem().getItem() instanceof ShieldItem) {
                    leftArm.xRot = -0.95F;
                    leftArm.yRot = 0.55F;
                }
                hat.copyFrom(head);
                jacket.copyFrom(body);
                rightSleeve.copyFrom(rightArm);
                leftSleeve.copyFrom(leftArm);
                rightPants.copyFrom(rightLeg);
                leftPants.copyFrom(leftLeg);
            }

            private float gestureEnvelope(float tick, float duration) {
                return Mth.clamp(tick / 5, 0, 1) * Mth.clamp((duration - tick) / 5, 0, 1);
            }

            private void play(DialogueNpc npc, String clip, float age, float speed, boolean holdLast, boolean desync) {
                if (animation == null) animation = new CastleNpcAnimation();
                animation.apply(this, npc, clip, age, speed, holdLast, desync);
            }
        };
    }

    @Override
    public void render(DialogueNpc npc, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        var previous = model;
        float previousDepth = pregnancyTorso.depth();
        model = NpcSkins.resolve(npc, texture, fallbackSlim).slim() ? slimModel : wideModel;
        pregnancyTorso.setProgress(npc.getPregnancyProgress());
        pose.pushPose();
        if (npc.getPose() == Pose.SITTING) pose.translate(0, -0.60D, 0);
        try {
            super.render(npc, yaw, partialTick, pose, buffers, light);
        } finally {
            pose.popPose();
            model = previous;
            pregnancyTorso.setDepth(previousDepth);
        }
    }

    @Override
    protected void scale(DialogueNpc npc, PoseStack pose, float partialTick) {
        if (npc instanceof FamilyChild) {
            pose.scale(CHILD_SCALE, CHILD_SCALE, CHILD_SCALE);
        }
    }

    @Override
    protected float getShadowRadius(DialogueNpc npc) {
        float radius = super.getShadowRadius(npc);
        return npc instanceof FamilyChild ? radius * CHILD_SCALE : radius;
    }

    @Override
    public ResourceLocation getTextureLocation(DialogueNpc npc) {
        return NpcSkins.resolve(npc, texture, fallbackSlim).textureFor(npc);
    }
}
