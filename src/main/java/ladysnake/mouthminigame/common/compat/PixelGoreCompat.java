package ladysnake.mouthminigame.common.compat;

import net.minecraft.world.entity.Entity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Reflection-only bridge to PixelGore. KingsRequiem can still load without PixelGore installed,
 * while a PixelGore RemainsEntity keeps its own ragdoll, pose syncing and removal lifecycle.
 */
public final class PixelGoreCompat {
    private static final String REMAINS_CLASS_NAME = "com.pixelg.gore.entity.RemainsEntity";
    private static final Class<?> REMAINS_CLASS;
    private static final Field SOURCE_TYPE;
    private static final Method IS_CORPSE;
    private static final Method RAGDOLL;
    private static final Method MOVE_TO;

    static {
        Class<?> remains = null;
        Field sourceType = null;
        Method isCorpse = null;
        Method ragdoll = null;
        Method moveTo = null;
        try {
            remains = Class.forName(REMAINS_CLASS_NAME, false, PixelGoreCompat.class.getClassLoader());
            sourceType = remains.getField("sourceType");
            isCorpse = remains.getMethod("isCorpse");
            ragdoll = remains.getMethod("ragdoll");
            moveTo = remains.getMethod("moveTo",
                double.class, double.class, double.class, float.class, float.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            remains = null;
            sourceType = null;
            isCorpse = null;
            ragdoll = null;
            moveTo = null;
        }
        REMAINS_CLASS = remains;
        SOURCE_TYPE = sourceType;
        IS_CORPSE = isCorpse;
        RAGDOLL = ragdoll;
        MOVE_TO = moveTo;
    }

    private PixelGoreCompat() {}

    public static boolean isAvailable() {
        return REMAINS_CLASS != null && SOURCE_TYPE != null && IS_CORPSE != null
            && RAGDOLL != null && MOVE_TO != null;
    }

    public static boolean isThroneDemonCorpse(Entity entity) {
        if (!isAvailable() || entity == null || !REMAINS_CLASS.isInstance(entity)) return false;
        try {
            Object type = SOURCE_TYPE.get(entity);
            Object corpse = IS_CORPSE.invoke(entity);
            Object ragdoll = RAGDOLL.invoke(entity);
            return "kingsrequiem:throne_demon".equals(type)
                && Boolean.TRUE.equals(corpse) && ragdoll != null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    /** Moves the entire PixelGore ragdoll through RemainsEntity.moveTo, preserving its pose. */
    public static void moveRagdoll(Entity corpse, double x, double y, double z, float yaw) {
        if (!isAvailable() || corpse == null || !REMAINS_CLASS.isInstance(corpse)) return;
        try {
            MOVE_TO.invoke(corpse, x, y, z, yaw, 0.0F);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // A removed or changed optional-mod entity should never crash maid AI.
        }
    }
}
