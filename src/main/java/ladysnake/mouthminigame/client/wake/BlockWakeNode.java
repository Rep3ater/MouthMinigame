package ladysnake.mouthminigame.client.wake;

import ladysnake.mouthminigame.common.wake.WakeSurfaceProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Active per-block wake node owning a {@link WakeSimulation}, surface properties, and atlas tile.
 */
final class BlockWakeNode {
    static final int MAX_AGE = 35;
    static final int FLOOD_FILL_DELAY = 2;

    private final BlockPos pos;
    private final WakeSimulation sim = new WakeSimulation();
    private final int atlasSlot;
    private final int floodFillLevel;
    private WakeSurfaceProperties props;
    private int age;

    BlockWakeNode north;
    BlockWakeNode south;
    BlockWakeNode east;
    BlockWakeNode west;

    BlockWakeNode(BlockPos pos, WakeSurfaceProperties props, int atlasSlot, int floodFillLevel) {
        this.pos = pos.immutable();
        this.props = props;
        this.atlasSlot = atlasSlot;
        this.floodFillLevel = floodFillLevel;
    }

    BlockPos pos() {
        return pos;
    }

    WakeSimulation simulation() {
        return sim;
    }

    WakeSurfaceProperties properties() {
        return props;
    }

    void updateProperties(WakeSurfaceProperties props) {
        this.props = props;
    }

    int atlasSlot() {
        return atlasSlot;
    }

    int age() {
        return age;
    }

    int floodFillLevel() {
        return floodFillLevel;
    }

    void revive() {
        this.age = 0;
    }

    void copyBorders() {
        if (north != null) sim.copyBorderFrom(Direction.NORTH, north.sim);
        if (south != null) sim.copyBorderFrom(Direction.SOUTH, south.sim);
        if (east != null) sim.copyBorderFrom(Direction.EAST, east.sim);
        if (west != null) sim.copyBorderFrom(Direction.WEST, west.sim);
    }

    boolean tick() {
        float maxAbs = sim.step(props.wavePropagation(), props.waveDecay());
        age++;
        if (age >= MAX_AGE) return false;
        return age <= 8 || maxAbs >= 0.02F;
    }

    void writeToAtlas(BlockWakeAtlas atlas) {
        float ageProgress = Mth.clamp(age / (float) MAX_AGE, 0.0F, 1.0F);
        float ageFade = 1.0F - ageProgress * ageProgress;

        int baseR = (props.baseColor() >> 16) & 0xFF;
        int baseG = (props.baseColor() >> 8) & 0xFF;
        int baseB = props.baseColor() & 0xFF;

        int foamR = (props.foamColor() >> 16) & 0xFF;
        int foamG = (props.foamColor() >> 8) & 0xFF;
        int foamB = props.foamColor() & 0xFF;

        int troughR = Math.max(0, (int) (baseR * 0.45F));
        int troughG = Math.max(0, (int) (baseG * 0.45F));
        int troughB = Math.max(0, (int) (baseB * 0.55F));

        for (int lz = 0; lz < WakeSimulation.RES; lz++) {
            for (int lx = 0; lx < WakeSimulation.RES; lx++) {
                float v = sim.sample(lx, lz);
                float s = (float) (2.0D / (1.0D + Math.exp(-0.2D * v)) - 1.0D);

                int r;
                int g;
                int b;
                float bandAlpha;

                if (s > 0.35F) {
                    // Strong foam crest
                    r = foamR;
                    g = foamG;
                    b = foamB;
                    bandAlpha = 0.92F;
                } else if (s > 0.14F) {
                    // Mid crest blending between surface tint and foam
                    float t = (s - 0.14F) / 0.21F;
                    r = Math.round(Mth.lerp(t, baseR, foamR));
                    g = Math.round(Mth.lerp(t, baseG, foamG));
                    b = Math.round(Mth.lerp(t, baseB, foamB));
                    bandAlpha = Mth.lerp(t, 0.55F, 0.85F);
                } else if (s > 0.035F) {
                    // Subtle outer ripple ring
                    r = Math.min(255, Math.round(Mth.lerp(0.35F, baseR, foamR)));
                    g = Math.min(255, Math.round(Mth.lerp(0.35F, baseG, foamG)));
                    b = Math.min(255, Math.round(Mth.lerp(0.35F, baseB, foamB)));
                    bandAlpha = 0.30F;
                } else if (s < -0.10F) {
                    // Wave trough
                    r = troughR;
                    g = troughG;
                    b = troughB;
                    bandAlpha = Mth.clamp((-s - 0.10F) * 1.8F, 0.15F, 0.50F);
                } else {
                    atlas.setPixel(atlasSlot, lx, lz, 0, 0, 0, 0);
                    continue;
                }

                int alpha = Mth.clamp(Math.round(bandAlpha * props.maxOpacity() * ageFade * 255.0F), 0, 255);
                atlas.setPixel(atlasSlot, lx, lz, r, g, b, alpha);
            }
        }
    }
}
