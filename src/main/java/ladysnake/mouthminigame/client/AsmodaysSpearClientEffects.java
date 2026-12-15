package ladysnake.mouthminigame.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import ladysnake.mouthminigame.common.item.MouthItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Renders purple, magenta, and black Arcane webbed arcs around runners wielding Asmoday's Spear.
 */
public final class AsmodaysSpearClientEffects {
    private static final DustParticleOptions ARCANE_MAGENTA =
            new DustParticleOptions(new Vector3f(0.98F, 0.18F, 0.82F), 0.75F);
    private static final DustParticleOptions ARCANE_PURPLE =
            new DustParticleOptions(new Vector3f(0.36F, 0.08F, 0.72F), 0.85F);

    private AsmodaysSpearClientEffects() {}

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        for (Player player : mc.level.players()) {
            if (!player.getMainHandItem().is(MouthItems.ASMODAYS_SPEAR.get())) {
                continue;
            }
            double speed = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
            if (speed > 0.08D && player.tickCount % 2 == 0) {
                var rand = mc.level.random;
                double ox = (rand.nextDouble() - 0.5) * 0.6;
                double oy = 0.25 + rand.nextDouble() * 1.3;
                double oz = (rand.nextDouble() - 0.5) * 0.6;
                mc.level.addParticle(rand.nextBoolean() ? ARCANE_MAGENTA : ARCANE_PURPLE,
                        player.getX() + ox, player.getY() + oy, player.getZ() + oz,
                        0.0, 0.02, 0.0);
            }
        }
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();

        var builder = Tesselator.getInstance().begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        boolean hasVerts = false;
        poses.pushPose();
        poses.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = poses.last().pose();

        for (Player player : mc.level.players()) {
            if (!player.getMainHandItem().is(MouthItems.ASMODAYS_SPEAR.get())
                    || player.distanceToSqr(cam) > 48.0D * 48.0D) {
                continue;
            }
            double speed = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
            float intensity = Mth.clamp((float) (speed * 4.5D), 0.25F, 1.0F);
            Vec3 base = player.getPosition(partial);
            float time = (player.tickCount + partial) * 0.16F;

            // Arcane purple/magenta webbed ribbons spiraling up the wielder
            for (int strand = 0; strand < 3; strand++) {
                float phase = strand * (Mth.TWO_PI / 3.0F);
                Vec3 prev = null;
                for (int s = 0; s <= 6; s++) {
                    float t = s / 6.0F;
                    float angle = phase + time * 1.4F + t * 4.8F;
                    float rad = (0.42F + 0.12F * Mth.sin(time + t * 5.0F)) * intensity;
                    Vec3 pt = base.add(Math.cos(angle) * rad, 0.20 + t * 1.55, Math.sin(angle) * rad);
                    if (prev != null) {
                        boolean mag = (s + strand) % 2 == 0;
                        float r = mag ? 0.98F : 0.42F;
                        float g = mag ? 0.18F : 0.10F;
                        float b = mag ? 0.82F : 0.78F;
                        line(mat, builder, prev, pt, r, g, b, 0.75F * intensity);
                        hasVerts = true;
                    }
                    prev = pt;
                }
            }
        }

        if (hasVerts) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.lineWidth(2.0F);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(builder.buildOrThrow());
            RenderSystem.lineWidth(1.0F);
            RenderSystem.disableBlend();
        } else {
            var mesh = builder.build();
            if (mesh != null) {
                mesh.close();
            }
        }
        poses.popPose();
    }

    private static void line(Matrix4f mat, VertexConsumer buf, Vec3 a, Vec3 b, float r, float g, float bl, float al) {
        buf.addVertex(mat, (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, al);
        buf.addVertex(mat, (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, al);
    }
}
