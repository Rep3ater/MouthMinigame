package ladysnake.mouthminigame.client.chase;

import java.util.List;

import com.mojang.blaze3d.shaders.FogShape;
import ladysnake.mouthminigame.client.cutscene.CutsceneScreen;
import ladysnake.mouthminigame.common.entity.MouthEntity;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Shader-compatible client-side horror atmosphere for {@link MouthEntity}:
 * <ul>
 *   <li>Proximity-scaled tense music drone on {@link SoundSource#HOSTILE} so it plays loudly regardless of ambient music settings.</li>
 *   <li>Accelerating player heartbeat synced with proximity.</li>
 *   <li>Anxiety-inducing FOV fluctuation and heartbeat pulses.</li>
 *   <li>Realistic vanilla &amp; Iris/Oculus-compatible spherical darkness fog that closes in as the monster nears.</li>
 * </ul>
 */
public final class MouthChaseClientEffects {
    private static final double MAX_EFFECT_RANGE = 52.0D;
    private static final double MIN_THREAT_RANGE = 5.5D;

    private static float smoothedThreat = 0.0F;
    private static int heartbeatTimer = 0;
    private static int ticksSinceHeartbeat = 20;
    private static int anxietyTicks = 0;
    private static TenseMusicInstance activeMusic;

    private MouthChaseClientEffects() {}

    public static void tick(Minecraft mc) {
        if (mc.isPaused() || mc.player == null || mc.level == null || !mc.player.isAlive()) {
            smoothedThreat = Math.max(0.0F, smoothedThreat - 0.12F);
            if (activeMusic != null && smoothedThreat <= 0.01F) {
                activeMusic.stopMusic();
                activeMusic = null;
            }
            return;
        }
        if (mc.screen instanceof CutsceneScreen) {
            return;
        }

        List<MouthEntity> nearby = mc.level.getEntitiesOfClass(
            MouthEntity.class, mc.player.getBoundingBox().inflate(MAX_EFFECT_RANGE));

        double nearestDist = Double.MAX_VALUE;
        for (MouthEntity mouth : nearby) {
            double d = mouth.position().distanceTo(mc.player.position());
            if (d < nearestDist) {
                nearestDist = d;
            }
        }

        float targetThreat = nearestDist < MAX_EFFECT_RANGE
            ? Mth.clamp(1.0F - (float) ((nearestDist - MIN_THREAT_RANGE) / (MAX_EFFECT_RANGE - MIN_THREAT_RANGE)), 0.0F, 1.0F)
            : 0.0F;

        smoothedThreat = Mth.lerp(0.16F, smoothedThreat, targetThreat);
        anxietyTicks++;
        ticksSinceHeartbeat++;

        if (smoothedThreat > 0.02F) {
            // Tense proximity music loop (HOSTILE channel so Minecraft music slider / MusicManager doesn't mute it)
            if (activeMusic == null || activeMusic.isStopped()) {
                activeMusic = new TenseMusicInstance();
                mc.getSoundManager().play(activeMusic);
            }
            activeMusic.updateThreat(smoothedThreat);

            // Beating heart: faster & louder as threat approaches 1.0
            if (heartbeatTimer <= 0) {
                float vol = Mth.lerp(smoothedThreat, 0.35F, 1.40F);
                float pitch = Mth.lerp(smoothedThreat, 0.90F, 1.28F);
                mc.getSoundManager().play(
                    SimpleSoundInstance.forLocalAmbience(MouthSoundEvents.ENTITY_MOUTH_HEARTBEAT.get(), pitch, vol)
                );
                ticksSinceHeartbeat = 0;
                heartbeatTimer = Math.round(Mth.lerp(smoothedThreat, 24.0F, 6.5F));
            } else {
                heartbeatTimer--;
            }
        } else {
            heartbeatTimer = 0;
            if (activeMusic != null) {
                activeMusic.stopMusic();
                activeMusic = null;
            }
        }
    }

    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (Minecraft.getInstance().screen instanceof CutsceneScreen) {
            return;
        }
        if (smoothedThreat <= 0.03F) {
            return;
        }
        float pt = (float) event.getPartialTick();
        float time = anxietyTicks + pt;

        double tremor = Math.sin(time * 0.24D) * 0.62D
            + Math.sin(time * 0.59D) * 0.38D
            + Math.sin(time * 1.13D) * 0.16D;

        float beatAge = ticksSinceHeartbeat + pt;
        double beatPulse = beatAge < 6.0F ? Math.sin((beatAge / 6.0F) * Math.PI) * 1.25D : 0.0D;

        double baseFov = event.getFOV();
        double delta = smoothedThreat * (tremor * 4.4D - beatPulse * 3.8D - 3.5D * smoothedThreat);
        event.setFOV(Math.max(30.0D, baseFov + delta));
    }

    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (Minecraft.getInstance().screen instanceof CutsceneScreen) {
            return;
        }
        if (smoothedThreat <= 0.04F) {
            return;
        }
        float dark = 1.0F - 0.94F * smoothedThreat;
        event.setRed(Math.max(0.01F, event.getRed() * dark));
        event.setGreen(Math.max(0.01F, event.getGreen() * dark * 0.90F));
        event.setBlue(Math.max(0.015F, event.getBlue() * dark * 0.90F));
    }

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (Minecraft.getInstance().screen instanceof CutsceneScreen) {
            return;
        }
        if (smoothedThreat <= 0.04F) {
            return;
        }
        float near = Mth.lerp(smoothedThreat, 14.0F, 1.2F);
        float far = Mth.lerp(smoothedThreat, 56.0F, 13.5F);
        event.setFogShape(FogShape.SPHERE);
        event.setNearPlaneDistance(near);
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    private static final class TenseMusicInstance extends AbstractTickableSoundInstance {
        private float targetVolume = 0.25F;
        private float targetPitch = 0.92F;

        TenseMusicInstance() {
            super(MouthSoundEvents.ENTITY_MOUTH_TENSE_MUSIC.get(), SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.25F;
            this.pitch = 0.92F;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        void updateThreat(float threat) {
            this.targetVolume = Mth.lerp(threat, 0.28F, 1.35F);
            this.targetPitch = Mth.lerp(threat, 0.90F, 1.20F);
        }

        void stopMusic() {
            this.stop();
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                this.stop();
                return;
            }
            this.volume = Mth.lerp(0.18F, this.volume, this.targetVolume);
            this.pitch = Mth.lerp(0.12F, this.pitch, this.targetPitch);
        }
    }
}
