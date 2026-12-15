package ladysnake.mouthminigame.client.wake;

import ladysnake.mouthminigame.common.wake.WakeSurfaceProperties;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WakeSimulationTest {
    @Test
    void impulsePropagatesOutwardAndDecaysSafely() {
        WakeSimulation sim = new WakeSimulation();
        sim.addImpulse(8, 8, -10.0F);

        float initialPeak = sim.step(0.95F, 0.89F);
        assertTrue(initialPeak > 0.0F);
        assertTrue(sim.sample(7, 8) < 0.0F || sim.sample(9, 8) < 0.0F);

        for (int i = 0; i < 4; i++) {
            sim.step(0.95F, 0.89F);
        }
        assertTrue(Math.abs(sim.sample(5, 8)) > 0.01F);

        float finalPeak = initialPeak;
        for (int i = 0; i < 40; i++) {
            finalPeak = sim.step(0.95F, 0.89F);
            assertTrue(Float.isFinite(finalPeak));
            assertTrue(finalPeak <= 50.0F);
        }
        assertTrue(finalPeak < initialPeak * 0.25F);
    }

    @Test
    void waveTransfersAcrossBlockBordersThroughGhostRing() {
        WakeSimulation westBlock = new WakeSimulation();
        WakeSimulation eastBlock = new WakeSimulation();

        westBlock.addImpulse(15, 8, -12.0F);
        westBlock.step(0.95F, 0.89F);
        assertTrue(Math.abs(westBlock.sample(15, 8)) > 1.0F);

        eastBlock.copyBorderFrom(Direction.WEST, westBlock);
        eastBlock.step(0.95F, 0.89F);
        assertTrue(Math.abs(eastBlock.sample(0, 8)) > 0.05F);
    }

    @Test
    void extremeImpulsesRemainBoundedAndSymmetricOnDiscSplash() {
        WakeSimulation sim = new WakeSimulation();
        sim.addDiscImpulse(0.5F, 0.5F, 4.0F, 200.0F);

        for (int i = 0; i < 15; i++) {
            float maxAbs = sim.step(1.2F, 0.92F);
            assertTrue(Float.isFinite(maxAbs));
            assertTrue(maxAbs <= 50.0F);
        }

        // Centered disc at (0.5, 0.5) spans texels symmetrically around (7/8, 7/8).
        assertEquals(sim.sample(6, 7), sim.sample(9, 8), 1e-4F);
        assertEquals(sim.sample(7, 6), sim.sample(8, 9), 1e-4F);
    }

    @Test
    void surfacePropertiesBuilderAndValidationWork() {
        WakeSurfaceProperties custom = WakeSurfaceProperties.builder()
            .surfaceHeight(0.875F)
            .baseColor(0x112233)
            .foamColor(0xDDEEFF)
            .waveStrength(1.5F)
            .wavePropagation(0.9F)
            .waveDecay(0.85F)
            .maxOpacity(0.75F)
            .splashOnFall(false)
            .rippleOnMove(true)
            .build();

        assertEquals(0.875F, custom.surfaceHeight());
        assertEquals(0x112233, custom.baseColor());
        assertEquals(0xDDEEFF, custom.foamColor());
        assertFalse(custom.splashOnFall());
        assertTrue(custom.rippleOnMove());

        assertThrows(IllegalArgumentException.class,
            () -> WakeSurfaceProperties.builder().surfaceHeight(1.5F).build());
        assertThrows(IllegalArgumentException.class,
            () -> WakeSurfaceProperties.builder().waveDecay(1.2F).build());
    }
}
