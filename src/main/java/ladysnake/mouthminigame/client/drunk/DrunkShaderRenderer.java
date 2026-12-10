package ladysnake.mouthminigame.client.drunk;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.slf4j.Logger;

/**
 * Runs the {@code kingsrequiem:shaders/post/drunk.json} post-processing chain while the
 * player is drunk. It runs at the start of GUI rendering, so the world and the held item
 * are distorted but the HUD stays readable.
 */
public final class DrunkShaderRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation CHAIN_ID = MouthMinigameMod.id("shaders/post/drunk.json");

    private static PostChain chain;
    private static boolean failed;
    private static int width = -1;
    private static int height = -1;

    /** Smoothed intensity, 0..1. Fades in/out instead of popping. */
    private static float intensity;
    private static float prevIntensity;

    private DrunkShaderRenderer() {}

    /**
     * How strong the screen effect is for a given drunk level (1..10). Kept very low for the
     * first few levels so light drinking barely changes the vanilla look.
     */
    public static float targetIntensity(int level) {
        if (level <= 0) return 0;
        return (float) Math.pow(Math.min(level, 10) / 10.0, 1.6);
    }

    public static void tick(int level) {
        prevIntensity = intensity;
        intensity += (targetIntensity(level) - intensity) * 0.04F;
        if (intensity < 0.001F) intensity = 0;
    }

    public static void onRenderGuiPre(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float strength = Mth.lerp(pt, prevIntensity, intensity);
        if (strength <= 0.002F) return;

        PostChain postChain = getOrLoad(mc);
        if (postChain == null) return;

        int w = mc.getWindow().getWidth();
        int h = mc.getWindow().getHeight();
        if (w != width || h != height) {
            width = w;
            height = h;
            postChain.resize(w, h);
        }

        postChain.setUniform("Intensity", strength);
        postChain.setUniform("DrunkTime", ((mc.player.tickCount + pt) / 20.0F) % 3600.0F);
        postChain.setUniform("Lean", DrunkClientEffects.leanFraction(pt));

        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        postChain.process(event.getPartialTick().getGameTimeDeltaTicks());
        mc.getMainRenderTarget().bindWrite(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
    }

    private static PostChain getOrLoad(Minecraft mc) {
        if (chain != null || failed) return chain;
        try {
            chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), CHAIN_ID);
            width = height = -1;
        } catch (Exception e) {
            failed = true;
            LOGGER.error("Failed to load drunk post shader {}", CHAIN_ID, e);
        }
        return chain;
    }

    private static void reset() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        failed = false;
    }

    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> reset());
    }
}
