package ladysnake.mouthminigame.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.client.model.MouthMesh;
import ladysnake.mouthminigame.common.entity.MouthEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * High-poly renderer for the converted mouth asset. It interpolates the two baked jaw
 * poses every frame, so the entity stays smooth without a skinning solver in Java.
 */
public class MouthRenderer extends EntityRenderer<MouthEntity> {
    private static final ResourceLocation TEXTURE =
        MouthMinigameMod.id("textures/entity/mouth/base_color.png");
    private static final ResourceLocation SALIVA_TEXTURE =
        MouthMinigameMod.id("textures/entity/mouth/saliva.png");
    private static final ResourceLocation MESH =
        MouthMinigameMod.id("other/mouth/mouth.bin");

    private final MouthMesh mesh;

    public MouthRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.mesh = MouthMesh.load(MESH);
        this.shadowRadius = 9.0F;
        this.shadowStrength = 0.65F;
    }

    @Override
    public ResourceLocation getTextureLocation(MouthEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(MouthEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        float jaw = Mth.clamp(entity.getRenderJawOpen(partialTick), 0.0F, 1.0F);
        float scale = entity.getMouthScale();
        int worldLight = packedLight;
        if (entity.level() != null) {
            BlockPos samplePos = BlockPos.containing(entity.getX(), entity.getY() + 10.5D * scale, entity.getZ());
            worldLight = LevelRenderer.getLightColor(entity.level(), samplePos);
        }

        poseStack.pushPose();
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-entityYaw));
        poseStack.scale(scale, scale, scale);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        float[] openPos = this.mesh.openPos;
        float[] closedPos = this.mesh.closedPos;
        float[] openNorm = this.mesh.openNorm;
        float[] closedNorm = this.mesh.closedNorm;
        float[] uv = this.mesh.uv;
        int[] indices = this.mesh.indices;

        for (int i = 0; i < indices.length; i += 3) {
            int v0 = indices[i];
            int v1 = indices[i + 1];
            int v2 = indices[i + 2];
            addVertex(poseStack, consumer, worldLight, openPos, closedPos, openNorm, closedNorm, uv, v0, jaw);
            addVertex(poseStack, consumer, worldLight, openPos, closedPos, openNorm, closedNorm, uv, v1, jaw);
            addVertex(poseStack, consumer, worldLight, openPos, closedPos, openNorm, closedNorm, uv, v2, jaw);
            addVertex(poseStack, consumer, worldLight, openPos, closedPos, openNorm, closedNorm, uv, v2, jaw);
        }

        if (jaw > 0.03F) {
            renderSalivaStrands(entity, partialTick, poseStack, buffer, worldLight, jaw);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, worldLight);
    }

    private void renderSalivaStrands(MouthEntity entity, float partialTick, PoseStack poseStack,
                                     MultiBufferSource buffer, int packedLight, float jaw) {
        VertexConsumer saliva = buffer.getBuffer(RenderType.entityTranslucent(SALIVA_TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        float time = entity.tickCount + partialTick;
        int segments = 6;

        for (int s = 0; s < MouthMesh.SALIVA_STRAND_COUNT; s++) {
            int uIdx = this.mesh.salivaUpperVerts[s];
            int lIdx = this.mesh.salivaLowerVerts[s];
            if (uIdx < 0 || lIdx < 0) {
                continue;
            }

            // Outer strands snap sooner as the jaw opens wide; central/inner strands stretch further
            float centerBias = 1.0F - Math.abs((s / (float) (MouthMesh.SALIVA_STRAND_COUNT - 1)) * 2.0F - 1.0F);
            float snapThreshold = 0.42F + 0.56F * centerBias + ((s * 37) % 11) * 0.015F;
            if (jaw > snapThreshold) {
                continue;
            }
            float snapFade = Mth.clamp((snapThreshold - jaw) / 0.16F, 0.0F, 1.0F);

            int uOff = uIdx * 3;
            int lOff = lIdx * 3;
            float ux = Mth.lerp(jaw, this.mesh.closedPos[uOff], this.mesh.openPos[uOff]);
            float uy = Mth.lerp(jaw, this.mesh.closedPos[uOff + 1], this.mesh.openPos[uOff + 1]) + 0.12F;
            float uz = Mth.lerp(jaw, this.mesh.closedPos[uOff + 2], this.mesh.openPos[uOff + 2]);

            float lx = Mth.lerp(jaw, this.mesh.closedPos[lOff], this.mesh.openPos[lOff]);
            float ly = Mth.lerp(jaw, this.mesh.closedPos[lOff + 1], this.mesh.openPos[lOff + 1]) - 0.10F;
            float lz = Mth.lerp(jaw, this.mesh.closedPos[lOff + 2], this.mesh.openPos[lOff + 2]);

            float gap = uy - ly;
            if (gap < 0.15F) {
                continue;
            }

            float baseRadius = (0.11F + 0.06F * ((s % 3) * 0.5F)) * (1.0F - 0.45F * jaw);
            float sag = 0.25F * jaw + 0.12F * (float) Math.sin(time * 0.14F + s * 1.3F);
            float swayAmp = (0.08F + 0.10F * jaw) * (0.6F + 0.4F * centerBias);
            int alpha = (int) (205.0F * snapFade * Mth.clamp(jaw * 5.0F, 0.25F, 1.0F));

            float prevX = ux, prevY = uy, prevZ = uz, prevR = baseRadius * 1.35F;
            for (int seg = 1; seg <= segments; seg++) {
                float t = seg / (float) segments;
                float midArc = (float) Math.sin(t * Math.PI);
                float nx = Mth.lerp(t, ux, lx) + swayAmp * midArc * (float) Math.sin(time * 0.18F + s * 2.1F + t * 1.4F);
                float ny = Mth.lerp(t, uy, ly) - sag * midArc * 0.18F;
                float nz = Mth.lerp(t, uz, lz) - sag * midArc * 0.45F + swayAmp * 0.45F * midArc * (float) Math.cos(time * 0.15F + s);
                // Realistic surface-tension pinch in the middle, thicker beads near gums and a small droplet bulge
                float pinch = 1.0F - 0.68F * midArc;
                float bead = (seg == 3) ? 1.18F : 1.0F;
                float nr = Math.max(0.014F, baseRadius * pinch * bead);

                // Two crossed quads per segment so the strand reads 3D from every camera angle
                emitSalivaQuad(pose, saliva, packedLight, alpha,
                    prevX - prevR, prevY, prevZ, prevX + prevR, prevY, prevZ,
                    nx + nr, ny, nz, nx - nr, ny, nz);
                emitSalivaQuad(pose, saliva, packedLight, alpha,
                    prevX, prevY, prevZ - prevR, prevX, prevY, prevZ + prevR,
                    nx, ny, nz + nr, nx, ny, nz - nr);

                prevX = nx;
                prevY = ny;
                prevZ = nz;
                prevR = nr;
            }
        }
    }

    private static void emitSalivaQuad(PoseStack.Pose pose, VertexConsumer consumer, int light, int alpha,
                                       float x0, float y0, float z0, float x1, float y1, float z1,
                                       float x2, float y2, float z2, float x3, float y3, float z3) {
        consumer.addVertex(pose, x0, y0, z0).setColor(235, 245, 255, alpha).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
        consumer.addVertex(pose, x1, y1, z1).setColor(235, 245, 255, alpha).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
        consumer.addVertex(pose, x2, y2, z2).setColor(235, 245, 255, alpha).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
        consumer.addVertex(pose, x3, y3, z3).setColor(235, 245, 255, alpha).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
    }

    private static void addVertex(PoseStack poseStack, VertexConsumer consumer, int light,
                                 float[] openPos, float[] closedPos, float[] openNorm, float[] closedNorm,
                                 float[] uv, int vertexIndex, float jaw) {
        int posOffset = vertexIndex * 3;
        int uvOffset = vertexIndex * 2;

        float x = closedPos[posOffset] + (openPos[posOffset] - closedPos[posOffset]) * jaw;
        float y = closedPos[posOffset + 1] + (openPos[posOffset + 1] - closedPos[posOffset + 1]) * jaw;
        float z = closedPos[posOffset + 2] + (openPos[posOffset + 2] - closedPos[posOffset + 2]) * jaw;

        float nx = closedNorm[posOffset] + (openNorm[posOffset] - closedNorm[posOffset]) * jaw;
        float ny = closedNorm[posOffset + 1] + (openNorm[posOffset + 1] - closedNorm[posOffset + 1]) * jaw;
        float nz = closedNorm[posOffset + 2] + (openNorm[posOffset + 2] - closedNorm[posOffset + 2]) * jaw;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 1.0E-6F) {
            nx /= length;
            ny /= length;
            nz /= length;
        }

        PoseStack.Pose pose = poseStack.last();
        consumer.addVertex(pose, x, y, z)
            .setColor(255, 255, 255, 255)
            .setUv(uv[uvOffset], 1.0F - uv[uvOffset + 1])
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, nx, ny, nz);
    }
}