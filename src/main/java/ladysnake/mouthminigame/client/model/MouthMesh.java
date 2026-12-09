package ladysnake.mouthminigame.client.model;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * Lightweight loader for the converted high-poly mouth asset.
 *
 * <p>The asset contains the same triangle topology in two jaw poses (closed and open).
 * Vertices/normals/UVs are stored little-endian; positions are in Minecraft blocks, centred
 * on X/Z with the open-chin lowest point at Y=0.</p>
 */
public final class MouthMesh {
    private static final int MAGIC = 0x4D48544D; // "MTHM" little-endian
    private static final int VERSION = 1;
    public static final int SALIVA_STRAND_COUNT = 18;

    public final int vertexCount;
    public final int indexCount;
    public final float[] openPos;
    public final float[] closedPos;
    public final float[] openNorm;
    public final float[] closedNorm;
    public final float[] uv;
    public final int[] indices;
    public final int[] salivaUpperVerts;
    public final int[] salivaLowerVerts;

    private MouthMesh(int vertexCount, int indexCount, float[] openPos, float[] closedPos,
                      float[] openNorm, float[] closedNorm, float[] uv, int[] indices) {
        this.vertexCount = vertexCount;
        this.indexCount = indexCount;
        this.openPos = openPos;
        this.closedPos = closedPos;
        this.openNorm = openNorm;
        this.closedNorm = closedNorm;
        this.uv = uv;
        this.indices = indices;
        fixClosedLowerJawOverbite(vertexCount, openPos, closedPos);
        int[][] pairs = buildSalivaAnchors(vertexCount, openPos, closedPos);
        this.salivaUpperVerts = pairs[0];
        this.salivaLowerVerts = pairs[1];
    }

    /**
     * In the exported closed pose, the lower jaw juts ~1.95 blocks further forward (+Z) than
     * the upper jaw, creating a pronounced lower-jaw overbite. Pull lower-jaw vertices back
     * smoothly along -Z in the closed pose so the lower teeth tuck cleanly behind the upper jaw.
     */
    private static void fixClosedLowerJawOverbite(int vertexCount, float[] openPos, float[] closedPos) {
        for (int i = 0; i < vertexCount; i++) {
            int idx = i * 3;
            float dy = closedPos[idx + 1] - openPos[idx + 1];
            if (dy <= 0.0F) {
                continue;
            }
            float jawWeight = Mth.clamp(dy / 4.5F, 0.0F, 1.0F);
            jawWeight = jawWeight * jawWeight * (3.0F - 2.0F * jawWeight);

            float z = closedPos[idx + 2];
            if (z > -2.0F) {
                float zWeight = Mth.clamp((z + 2.0F) / 6.5F, 0.0F, 1.0F);
                closedPos[idx + 2] = z - 2.15F * jawWeight * zWeight;
            }
        }
    }

    private static int[][] buildSalivaAnchors(int vertexCount, float[] openPos, float[] closedPos) {
        int[] upper = new int[SALIVA_STRAND_COUNT];
        int[] lower = new int[SALIVA_STRAND_COUNT];
        for (int s = 0; s < SALIVA_STRAND_COUNT; s++) {
            float targetX = -4.6F + 9.2F * (s / (float) (SALIVA_STRAND_COUNT - 1));
            int bestUpper = -1;
            float bestUpperScore = -Float.MAX_VALUE;
            int bestLower = -1;
            float bestLowerScore = -Float.MAX_VALUE;

            for (int i = 0; i < vertexCount; i++) {
                int idx = i * 3;
                float dy = closedPos[idx + 1] - openPos[idx + 1];
                float oz = openPos[idx + 2];
                if (oz < 1.2F) {
                    continue;
                }
                float ox = openPos[idx];
                float oy = openPos[idx + 1];
                float dx = Math.abs(ox - targetX);
                if (dx > 0.75F) {
                    continue;
                }
                // Upper jaw edge: moves down on close (dy < -1.0) and sits at the bottom edge of upper teeth/lip
                if (dy < -1.0F && oy >= 12.5F && oy <= 17.5F) {
                    float score = oz * 1.4F - oy * 0.55F - dx * 2.5F;
                    if (score > bestUpperScore) {
                        bestUpperScore = score;
                        bestUpper = i;
                    }
                }
                // Lower jaw edge: moves up on close (dy > 1.0) and sits at the top edge of lower teeth/lip
                if (dy > 1.0F && oy >= 1.0F && oy <= 6.5F) {
                    float score = oz * 1.4F + oy * 0.55F - dx * 2.5F;
                    if (score > bestLowerScore) {
                        bestLowerScore = score;
                        bestLower = i;
                    }
                }
            }
            upper[s] = bestUpper;
            lower[s] = bestLower;
        }
        return new int[][]{upper, lower};
    }

    public static MouthMesh load(ResourceLocation location) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager()
                .getResource(location)
                .orElseThrow(() -> new IllegalStateException("Missing mouth asset: " + location))
                .open()) {
            byte[] bytes = stream.readAllBytes();
            ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);

            if (buffer.getInt() != MAGIC) {
                throw new IllegalStateException("Bad mouth asset magic: " + location);
            }
            int version = buffer.getInt();
            if (version != VERSION) {
                throw new IllegalStateException("Unsupported mouth asset version " + version + ": " + location);
            }

            int vertexCount = buffer.getInt();
            int indexCount = buffer.getInt();
            if (vertexCount <= 0 || indexCount <= 0 || indexCount % 3 != 0) {
                throw new IllegalStateException("Corrupt mouth asset counts: " + vertexCount + "/" + indexCount);
            }

            int floatStart = buffer.position();
            int floatCount = vertexCount * 12 + vertexCount * 2; // pos, closed pos, normals, uv
            FloatBuffer floats = buffer.asFloatBuffer();
            float[] data = new float[floatCount];
            floats.get(data);

            int offset = 0;
            float[] openPos = Arrays.copyOfRange(data, offset, offset + vertexCount * 3);
            offset += vertexCount * 3;
            float[] closedPos = Arrays.copyOfRange(data, offset, offset + vertexCount * 3);
            offset += vertexCount * 3;
            float[] openNorm = Arrays.copyOfRange(data, offset, offset + vertexCount * 3);
            offset += vertexCount * 3;
            float[] closedNorm = Arrays.copyOfRange(data, offset, offset + vertexCount * 3);
            offset += vertexCount * 3;
            float[] uv = Arrays.copyOfRange(data, offset, offset + vertexCount * 2);

            buffer.position(floatStart + floatCount * 4);
            IntBuffer indicesBuffer = buffer.asIntBuffer();
            int[] indices = new int[indexCount];
            indicesBuffer.get(indices);

            return new MouthMesh(vertexCount, indexCount, openPos, closedPos, openNorm, closedNorm, uv, indices);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load mouth asset " + location, e);
        }
    }
}