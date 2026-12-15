package ladysnake.mouthminigame.client.wake;

import com.mojang.blaze3d.platform.NativeImage;
import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.ArrayDeque;

/**
 * Dynamic 512x512 GPU texture atlas holding 32x32 tile slots of 16x16 wake simulation texels.
 */
final class BlockWakeAtlas {
    static final int GRID_DIM = 32;
    static final int TILE_SIZE = WakeSimulation.RES;
    static final int ATLAS_SIZE = GRID_DIM * TILE_SIZE;
    static final int MAX_SLOTS = GRID_DIM * GRID_DIM;
    private static final float UV_INSET = 1.0F / (ATLAS_SIZE * 4.0F);
    private static final ResourceLocation TEXTURE_ID =
        MouthMinigameMod.id("textures/dynamic/block_wake_atlas.png");

    private final ArrayDeque<Integer> freeSlots = new ArrayDeque<>(MAX_SLOTS);
    private DynamicTexture texture;
    private boolean dirty;

    BlockWakeAtlas() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            freeSlots.addLast(i);
        }
    }

    ResourceLocation textureId() {
        return TEXTURE_ID;
    }

    int allocateSlot() {
        Integer slot = freeSlots.pollFirst();
        return slot != null ? slot : -1;
    }

    void releaseSlot(int slot) {
        if (slot < 0 || slot >= MAX_SLOTS) return;
        clearSlot(slot);
        freeSlots.addLast(slot);
    }

    void setPixel(int slot, int lx, int lz, int r, int g, int b, int a) {
        NativeImage pixels = ensurePixels();
        if (pixels == null) return;
        int sx = (slot % GRID_DIM) * TILE_SIZE + lx;
        int sy = (slot / GRID_DIM) * TILE_SIZE + lz;
        pixels.setPixelRGBA(sx, sy, FastColor.ABGR32.color(a, b, g, r));
        dirty = true;
    }

    void clearSlot(int slot) {
        if (texture == null || slot < 0 || slot >= MAX_SLOTS) return;
        NativeImage pixels = texture.getPixels();
        if (pixels == null) return;
        int baseX = (slot % GRID_DIM) * TILE_SIZE;
        int baseY = (slot / GRID_DIM) * TILE_SIZE;
        for (int lz = 0; lz < TILE_SIZE; lz++) {
            for (int lx = 0; lx < TILE_SIZE; lx++) {
                pixels.setPixelRGBA(baseX + lx, baseY + lz, 0);
            }
        }
        dirty = true;
    }

    float u0(int slot) {
        return ((slot % GRID_DIM) * (float) TILE_SIZE) / ATLAS_SIZE + UV_INSET;
    }

    float v0(int slot) {
        return ((slot / GRID_DIM) * (float) TILE_SIZE) / ATLAS_SIZE + UV_INSET;
    }

    float u1(int slot) {
        return ((slot % GRID_DIM + 1) * (float) TILE_SIZE) / ATLAS_SIZE - UV_INSET;
    }

    float v1(int slot) {
        return ((slot / GRID_DIM + 1) * (float) TILE_SIZE) / ATLAS_SIZE - UV_INSET;
    }

    void uploadIfDirty() {
        if (dirty && texture != null) {
            texture.upload();
            dirty = false;
        }
    }

    void resetAll() {
        freeSlots.clear();
        for (int i = 0; i < MAX_SLOTS; i++) {
            freeSlots.addLast(i);
        }
        if (texture != null) {
            NativeImage pixels = texture.getPixels();
            if (pixels != null) {
                pixels.fillRect(0, 0, ATLAS_SIZE, ATLAS_SIZE, 0);
                texture.upload();
            }
        }
        dirty = false;
    }

    private NativeImage ensurePixels() {
        if (texture == null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getTextureManager() == null) return null;
            texture = new DynamicTexture(ATLAS_SIZE, ATLAS_SIZE, true);
            NativeImage pixels = texture.getPixels();
            if (pixels != null) {
                pixels.fillRect(0, 0, ATLAS_SIZE, ATLAS_SIZE, 0);
            }
            mc.getTextureManager().register(TEXTURE_ID, texture);
        }
        return texture.getPixels();
    }
}
