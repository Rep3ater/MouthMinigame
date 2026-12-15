package ladysnake.mouthminigame.client.wake;

import net.minecraft.core.Direction;

/**
 * Discrete 2D damped wave equation solver over a 16x16 per-block grid with a 1-texel ghost border.
 */
public final class WakeSimulation {
    public static final int RES = 16;
    public static final int SIZE = RES + 2;
    private static final float MAX_AMPLITUDE = 50.0F;

    private float[][] u0 = new float[SIZE][SIZE];
    private float[][] u1 = new float[SIZE][SIZE];
    private float[][] u2 = new float[SIZE][SIZE];
    private final float[][] initialValues = new float[SIZE][SIZE];

    public void addImpulse(int gx, int gz, float amount) {
        if (gx < 0 || gx >= RES || gz < 0 || gz >= RES || amount == 0.0F) return;
        initialValues[gx + 1][gz + 1] += amount;
    }

    public void addDiscImpulse(float localX, float localZ, float radiusTexels, float strength) {
        if (radiusTexels <= 0.0F || strength == 0.0F) return;
        float cx = localX * RES;
        float cz = localZ * RES;
        int minX = Math.max(0, (int) Math.floor(cx - radiusTexels));
        int maxX = Math.min(RES - 1, (int) Math.ceil(cx + radiusTexels));
        int minZ = Math.max(0, (int) Math.floor(cz - radiusTexels));
        int maxZ = Math.min(RES - 1, (int) Math.ceil(cz + radiusTexels));
        float rSq = radiusTexels * radiusTexels;

        for (int gx = minX; gx <= maxX; gx++) {
            float dx = (gx + 0.5F) - cx;
            for (int gz = minZ; gz <= maxZ; gz++) {
                float dz = (gz + 0.5F) - cz;
                float dSq = dx * dx + dz * dz;
                if (dSq <= rSq) {
                    float falloff = 1.0F - (float) Math.sqrt(dSq) / radiusTexels;
                    addImpulse(gx, gz, -strength * (0.35F + 0.65F * falloff));
                }
            }
        }
    }

    public void copyBorderFrom(Direction dir, WakeSimulation neighbor) {
        if (neighbor == null) return;
        switch (dir) {
            case NORTH -> {
                for (int x = 1; x <= RES; x++) {
                    u0[x][0] = neighbor.u0[x][RES];
                }
            }
            case SOUTH -> {
                for (int x = 1; x <= RES; x++) {
                    u0[x][RES + 1] = neighbor.u0[x][1];
                }
            }
            case WEST -> {
                for (int z = 1; z <= RES; z++) {
                    u0[0][z] = neighbor.u0[RES][z];
                }
            }
            case EAST -> {
                for (int z = 1; z <= RES; z++) {
                    u0[RES + 1][z] = neighbor.u0[1][z];
                }
            }
            default -> { }
        }
        // Keep corner ghost texels smooth to avoid diagonal artifacts across block edges.
        u0[0][0] = 0.5F * (u0[1][0] + u0[0][1]);
        u0[RES + 1][0] = 0.5F * (u0[RES][0] + u0[RES + 1][1]);
        u0[0][RES + 1] = 0.5F * (u0[1][RES + 1] + u0[0][RES]);
        u0[RES + 1][RES + 1] = 0.5F * (u0[RES][RES + 1] + u0[RES + 1][RES]);
    }

    public float step(float propagation, float decay) {
        float alpha = clamp(propagation * 0.45F, 0.01F, 0.65F);

        float[][] recycled = u2;
        u2 = u1;
        u1 = u0;
        u0 = recycled;

        for (int x = 1; x <= RES; x++) {
            for (int z = 1; z <= RES; z++) {
                float imp = initialValues[x][z];
                if (imp != 0.0F) {
                    u1[x][z] = clamp(u1[x][z] + imp, -MAX_AMPLITUDE, MAX_AMPLITUDE);
                    u2[x][z] = clamp(u2[x][z] + imp, -MAX_AMPLITUDE, MAX_AMPLITUDE);
                    initialValues[x][z] = 0.0F;
                }
            }
        }

        float maxAbs = 0.0F;
        for (int x = 1; x <= RES; x++) {
            for (int z = 1; z <= RES; z++) {
                float center = u1[x][z];
                float laplacian =
                    0.2F * (u1[x - 1][z] + u1[x + 1][z] + u1[x][z - 1] + u1[x][z + 1])
                    + 0.05F * (u1[x - 1][z - 1] + u1[x + 1][z - 1] + u1[x - 1][z + 1] + u1[x + 1][z + 1])
                    - center;
                float next = clamp(decay * (2.0F * center - u2[x][z] + alpha * laplacian), -MAX_AMPLITUDE, MAX_AMPLITUDE);
                u0[x][z] = next;
                float abs = Math.abs(next);
                if (abs > maxAbs) maxAbs = abs;
            }
        }

        for (int i = 0; i < SIZE; i++) {
            u0[i][0] = 0.0F;
            u0[i][RES + 1] = 0.0F;
            u0[0][i] = 0.0F;
            u0[RES + 1][i] = 0.0F;
        }
        return maxAbs;
    }

    public float sample(int gx, int gz) {
        if (gx < 0 || gx >= RES || gz < 0 || gz >= RES) return 0.0F;
        return u0[gx + 1][gz + 1];
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
