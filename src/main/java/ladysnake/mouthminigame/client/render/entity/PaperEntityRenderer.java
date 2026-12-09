package ladysnake.mouthminigame.client.render.entity;

import ladysnake.mouthminigame.common.entity.pvp.PaperEntity;
import ladysnake.mouthminigame.common.entity.pvp.QuizPaper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

public class PaperEntityRenderer extends EntityRenderer<PaperEntity> {
    private static final float HALF_WIDTH = 0.36F;
    private static final float HALF_HEIGHT = 0.45F;

    public PaperEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(PaperEntity entity) {
        QuizPaper paper = entity.getPaper();
        return paper != null ? paper.texture() : ResourceLocation.withDefaultNamespace("textures/blank.png");
    }

    @Override
    public void render(PaperEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int light) {
        QuizPaper paper = entity.getPaper();
        if (paper == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Vec3 camera = minecraft.getCameraEntity() != null
            ? minecraft.getCameraEntity().getEyePosition()
            : entity.position();
        Vec3 direction = camera.subtract(entity.getX(), entity.getY(), entity.getZ()).normalize();
        float yaw = (float) (Math.atan2(direction.x, direction.z) * (180.0D / Math.PI));

        poseStack.pushPose();
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw));
        VertexConsumer consumer = buffer.getBuffer(RenderType.text(paper.texture()));
        PoseStack.Pose pose = poseStack.last();

        addQuad(consumer, pose, light, -HALF_WIDTH, -HALF_HEIGHT, 0.0F, 1.0F);
        addQuad(consumer, pose, light, HALF_WIDTH, -HALF_HEIGHT, 1.0F, 1.0F);
        addQuad(consumer, pose, light, HALF_WIDTH, HALF_HEIGHT, 1.0F, 0.0F);
        addQuad(consumer, pose, light, -HALF_WIDTH, HALF_HEIGHT, 0.0F, 0.0F);

        poseStack.popPose();
    }

    private static void addQuad(VertexConsumer consumer, PoseStack.Pose pose, int light,
                               float x, float y, float u, float v) {
        consumer.addVertex(pose, x, y, 0.0F)
            .setUv(u, v)
            .setColor(0xFFFFFFFF)
            .setUv1(0, 0)
            .setUv2(light, light)
            .setNormal(pose, 0.0F, 0.0F, 1.0F);
    }
}