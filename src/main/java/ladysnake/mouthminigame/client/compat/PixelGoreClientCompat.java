package ladysnake.mouthminigame.client.compat;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Iterator;
import java.util.List;

/** Client-only, reflection-based cleanup of PixelGore's ground decals and living-body drips. */
public final class PixelGoreClientCompat {
    private static final Class<?> GORE_ENTITY_CLASS;
    private static final Method CLIENT_ACCESSOR;
    private static final Field CLIENT_BLEEDS;

    private static final Field DECALS;
    private static final Field SORTED;
    private static final Field SORT_DIRTY;
    private static final Field DECAL_BLOCK;

    static {
        Class<?> goreEntity = null;
        Method clientAccessor = null;
        Field clientBleeds = null;
        try {
            ClassLoader loader = PixelGoreClientCompat.class.getClassLoader();
            goreEntity = Class.forName("com.pixelg.gore.body.GoreEntity", false, loader);
            clientAccessor = goreEntity.getMethod("pixelgore$client");
            Class<?> clientBody = Class.forName("com.pixelg.gore.client.body.ClientBody", false, loader);
            clientBleeds = clientBody.getField("bleeds");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            goreEntity = null;
            clientAccessor = null;
            clientBleeds = null;
        }
        GORE_ENTITY_CLASS = goreEntity;
        CLIENT_ACCESSOR = clientAccessor;
        CLIENT_BLEEDS = clientBleeds;

        Field decals = null;
        Field sorted = null;
        Field sortDirty = null;
        Field decalBlock = null;
        try {
            ClassLoader loader = PixelGoreClientCompat.class.getClassLoader();
            Class<?> decalsClass = Class.forName("com.pixelg.gore.client.fx.Decals", false, loader);
            decals = decalsClass.getDeclaredField("DECALS");
            sorted = decalsClass.getDeclaredField("SORTED");
            sortDirty = decalsClass.getDeclaredField("sortDirty");
            decals.setAccessible(true);
            sorted.setAccessible(true);
            sortDirty.setAccessible(true);

            Class<?> decalClass = Class.forName("com.pixelg.gore.client.fx.Decals$Decal", false, loader);
            decalBlock = decalClass.getDeclaredField("block");
            decalBlock.setAccessible(true);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            decals = null;
            sorted = null;
            sortDirty = null;
            decalBlock = null;
        }
        DECALS = decals;
        SORTED = sorted;
        SORT_DIRTY = sortDirty;
        DECAL_BLOCK = decalBlock;
    }

    private PixelGoreClientCompat() {}

    /** Runs on the client thread after the server says a maid swept or dissolved this area. */
    public static void cleanArea(ClientLevel level, Vec3 center, double radius) {
        if (level == null || radius <= 0) return;
        cleanGroundDecals(center, radius);
        cleanLivingBleeds(level, center, radius);
    }

    private static void cleanGroundDecals(Vec3 center, double radius) {
        if (DECALS == null || SORTED == null || SORT_DIRTY == null || DECAL_BLOCK == null) return;
        try {
            Object value = DECALS.get(null);
            if (!(value instanceof List<?> decals)) return;

            boolean changed = false;
            for (Iterator<?> iterator = decals.iterator(); iterator.hasNext();) {
                Object decal = iterator.next();
                Object blockValue = DECAL_BLOCK.get(decal);
                if (!(blockValue instanceof BlockPos block)) continue;

                double dx = block.getX() + 0.5D - center.x;
                double dy = block.getY() + 0.5D - center.y;
                double dz = block.getZ() + 0.5D - center.z;
                if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                    iterator.remove();
                    changed = true;
                }
            }

            if (changed) {
                Object sortedValue = SORTED.get(null);
                if (sortedValue instanceof List<?> sorted) sorted.clear();
                SORT_DIRTY.setBoolean(null, true);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // A changed optional-mod rendering API should only disable this visual cleanup.
        }
    }

    private static void cleanLivingBleeds(ClientLevel level, Vec3 center, double radius) {
        if (GORE_ENTITY_CLASS == null || CLIENT_ACCESSOR == null || CLIENT_BLEEDS == null) return;
        AABB bounds = new AABB(
            center.x - radius, center.y - radius, center.z - radius,
            center.x + radius, center.y + radius, center.z + radius
        );
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (!GORE_ENTITY_CLASS.isInstance(living)) continue;
            try {
                Object clientBody = CLIENT_ACCESSOR.invoke(living);
                if (clientBody == null) continue;
                Object value = CLIENT_BLEEDS.get(clientBody);
                if (value instanceof float[] bleeds && bleeds.length > 0) {
                    CLIENT_BLEEDS.set(clientBody, new float[0]);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Continue cleaning other nearby entities.
            }
        }
    }
}