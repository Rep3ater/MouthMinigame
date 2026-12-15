package ladysnake.mouthminigame.client.wake;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.Collection;

/**
 * Renders active {@link BlockWakeNode} simulation quads just above reactive block surfaces.
 */
public final class BlockWakeRenderer {
    private static final double MAX_RENDER_DIST_SQ = 64.0D * 64.0D;

    private BlockWakeRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Collection<BlockWakeNode> nodes = BlockWakeHandler.activeNodes();
        if (nodes.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        BlockWakeAtlas atlas = BlockWakeHandler.atlas();
        Vec3 cam = event.getCamera().getPosition();
        Frustum frustum = event.getFrustum();
        PoseStack poseStack = event.getPoseStack();
        PoseStack.Pose pose = poseStack.last();

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        RenderType renderType = RenderType.entityTranslucent(atlas.textureId());
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        for (BlockWakeNode node : nodes) {
            BlockPos pos = node.pos();
            double dx = (pos.getX() + 0.5D) - cam.x;
            double dy = (pos.getY() + 0.5D) - cam.y;
            double dz = (pos.getZ() + 0.5D) - cam.z;
            if (dx * dx + dy * dy + dz * dz > MAX_RENDER_DIST_SQ) continue;

            double surfaceY = pos.getY() + node.properties().surfaceHeight();
            AABB bounds = new AABB(
                pos.getX(), surfaceY - 0.05D, pos.getZ(),
                pos.getX() + 1.0D, surfaceY + 0.05D, pos.getZ() + 1.0D
            );
            if (!frustum.isVisible(bounds)) continue;

            int light = LevelRenderer.getLightColor(mc.level, pos.above());
            int slot = node.atlasSlot();
            float u0 = atlas.u0(slot);
            float v0 = atlas.v0(slot);
            float u1 = atlas.u1(slot);
            float v1 = atlas.v1(slot);

            float x0 = (float) (pos.getX() - cam.x);
            float z0 = (float) (pos.getZ() - cam.z);
            float x1 = x0 + 1.0F;
            float z1 = z0 + 1.0F;
            float y = (float) (surfaceY + (cam.y >= surfaceY ? 0.006D : -0.006D) - cam.y);

            consumer.addVertex(pose, x0, y, z0)
                .setColor(255, 255, 255, 255)
                .setUv(u0, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
            consumer.addVertex(pose, x0, y, z1)
                .setColor(255, 255, 255, 255)
                .setUv(u0, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
            consumer.addVertex(pose, x1, y, z1)
                .setColor(255, 255, 255, 255)
                .setUv(u1, v1)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
            consumer.addVertex(pose, x1, y, z0)
                .setColor(255, 255, 255, 255)
                .setUv(u1, v0)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
        }

        bufferSource.endBatch(renderType);
    }
}
