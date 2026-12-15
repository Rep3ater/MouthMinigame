package ladysnake.mouthminigame.common.wake;

/**
 * Visual and simulation parameters for a block surface that reacts with water-like wakes.
 */
public record WakeSurfaceProperties(
    float surfaceHeight,
    int baseColor,
    int foamColor,
    float waveStrength,
    float wavePropagation,
    float waveDecay,
    float maxOpacity,
    boolean splashOnFall,
    boolean rippleOnMove
) {
    /** Default water-like surface properties for full-height reactive blocks. */
    public static final WakeSurfaceProperties WATER_LIKE = builder().build();

    public WakeSurfaceProperties {
        if (surfaceHeight < 0.0F || surfaceHeight > 1.0F) {
            throw new IllegalArgumentException("surfaceHeight must be in [0.0, 1.0], got " + surfaceHeight);
        }
        if (waveStrength < 0.0F) {
            throw new IllegalArgumentException("waveStrength must be non-negative, got " + waveStrength);
        }
        if (wavePropagation <= 0.0F || wavePropagation > 1.5F) {
            throw new IllegalArgumentException("wavePropagation must be in (0.0, 1.5], got " + wavePropagation);
        }
        if (waveDecay < 0.0F || waveDecay > 1.0F) {
            throw new IllegalArgumentException("waveDecay must be in [0.0, 1.0], got " + waveDecay);
        }
        if (maxOpacity < 0.0F || maxOpacity > 1.0F) {
            throw new IllegalArgumentException("maxOpacity must be in [0.0, 1.0], got " + maxOpacity);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private float surfaceHeight = 1.0F;
        private int baseColor = 0x3F76E4;
        private int foamColor = 0xE8F6FF;
        private float waveStrength = 1.0F;
        private float wavePropagation = 0.95F;
        private float waveDecay = 0.89F;
        private float maxOpacity = 0.85F;
        private boolean splashOnFall = true;
        private boolean rippleOnMove = true;

        private Builder() {}

        public Builder surfaceHeight(float surfaceHeight) {
            this.surfaceHeight = surfaceHeight;
            return this;
        }

        public Builder baseColor(int baseColor) {
            this.baseColor = baseColor & 0xFFFFFF;
            return this;
        }

        public Builder foamColor(int foamColor) {
            this.foamColor = foamColor & 0xFFFFFF;
            return this;
        }

        public Builder waveStrength(float waveStrength) {
            this.waveStrength = waveStrength;
            return this;
        }

        public Builder wavePropagation(float wavePropagation) {
            this.wavePropagation = wavePropagation;
            return this;
        }

        public Builder waveDecay(float waveDecay) {
            this.waveDecay = waveDecay;
            return this;
        }

        public Builder maxOpacity(float maxOpacity) {
            this.maxOpacity = maxOpacity;
            return this;
        }

        public Builder splashOnFall(boolean splashOnFall) {
            this.splashOnFall = splashOnFall;
            return this;
        }

        public Builder rippleOnMove(boolean rippleOnMove) {
            this.rippleOnMove = rippleOnMove;
            return this;
        }

        public WakeSurfaceProperties build() {
            return new WakeSurfaceProperties(
                surfaceHeight,
                baseColor,
                foamColor,
                waveStrength,
                wavePropagation,
                waveDecay,
                maxOpacity,
                splashOnFall,
                rippleOnMove
            );
        }
    }
}
