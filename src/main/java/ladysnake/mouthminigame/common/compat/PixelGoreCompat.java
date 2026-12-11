package ladysnake.mouthminigame.common.compat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Reflection-only bridge to PixelGore. KingsRequiem remains loadable without PixelGore, and
 * optional API changes simply disable the affected cleanup operation rather than crashing AI.
 */
public final class PixelGoreCompat {
    private static final String REMAINS_CLASS_NAME = "com.pixelg.gore.entity.RemainsEntity";
    private static final Class<?> REMAINS_CLASS;
    private static final Field SOURCE_TYPE;
    private static final Field REMAINS_LOOT;
    private static final Field REMAINS_BLEED_TICKS;
    private static final Method IS_CORPSE;
    private static final Method RAGDOLL;
    private static final Method MOVE_TO;
    private static final Method BITE;
    private static final Method DROP_LOOT;

    private static final Class<?> GORE_ENTITY_CLASS;
    private static final Method BODY_ACCESSOR;
    private static final Field BODY_BLEEDS;
    private static final Method BODY_CHANGED;

    static {
        Class<?> remains = null;
        Field sourceType = null;
        Field remainsLoot = null;
        Field remainsBleedTicks = null;
        Method isCorpse = null;
        Method ragdoll = null;
        Method moveTo = null;
        Method bite = null;
        Method dropLoot = null;
        try {
            remains = Class.forName(REMAINS_CLASS_NAME, false, PixelGoreCompat.class.getClassLoader());
            sourceType = remains.getField("sourceType");
            isCorpse = remains.getMethod("isCorpse");
            ragdoll = remains.getMethod("ragdoll");
            moveTo = remains.getMethod("moveTo",
                double.class, double.class, double.class, float.class, float.class);
            try {
                bite = remains.getMethod("bite", Vec3.class, double.class, boolean.class);
            } catch (ReflectiveOperationException ignored) {
                bite = null;
            }
            try {
                remainsLoot = remains.getField("loot");
                Class<?> butchery = Class.forName(
                    "com.pixelg.gore.server.Butchery", false, PixelGoreCompat.class.getClassLoader());
                dropLoot = butchery.getMethod("drop", remains);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                remainsLoot = null;
                dropLoot = null;
            }
            try {
                remainsBleedTicks = remains.getField("bleedTicks");
            } catch (ReflectiveOperationException ignored) {
                remainsBleedTicks = null;
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
            remains = null;
            sourceType = null;
            remainsLoot = null;
            remainsBleedTicks = null;
            isCorpse = null;
            ragdoll = null;
            moveTo = null;
            bite = null;
            dropLoot = null;
        }
        REMAINS_CLASS = remains;
        SOURCE_TYPE = sourceType;
        REMAINS_LOOT = remainsLoot;
        REMAINS_BLEED_TICKS = remainsBleedTicks;
        IS_CORPSE = isCorpse;
        RAGDOLL = ragdoll;
        MOVE_TO = moveTo;
        BITE = bite;
        DROP_LOOT = dropLoot;

        Class<?> goreEntity = null;
        Method bodyAccessor = null;
        Field bodyBleeds = null;
        Method bodyChanged = null;
        try {
            ClassLoader loader = PixelGoreCompat.class.getClassLoader();
            goreEntity = Class.forName("com.pixelg.gore.body.GoreEntity", false, loader);
            bodyAccessor = goreEntity.getMethod("pixelgore$body");
            Class<?> bodyState = Class.forName("com.pixelg.gore.body.BodyState", false, loader);
            bodyBleeds = bodyState.getField("bleeds");
            bodyChanged = bodyState.getMethod("changed");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            goreEntity = null;
            bodyAccessor = null;
            bodyBleeds = null;
            bodyChanged = null;
        }
        GORE_ENTITY_CLASS = goreEntity;
        BODY_ACCESSOR = bodyAccessor;
        BODY_BLEEDS = bodyBleeds;
        BODY_CHANGED = bodyChanged;
    }

    private PixelGoreCompat() {}

    public static boolean isAvailable() {
        return REMAINS_CLASS != null && RAGDOLL != null;
    }

    /** Any initialized PixelGore corpse or loose body piece can be cleaned by a maid. */
    public static boolean isCleanableRemains(Entity entity) {
        if (!isAvailable() || entity == null || !REMAINS_CLASS.isInstance(entity) || entity.isRemoved()) {
            return false;
        }
        try {
            return RAGDOLL.invoke(entity) != null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    public static boolean isThroneDemonCorpse(Entity entity) {
        if (!isAvailable() || SOURCE_TYPE == null || IS_CORPSE == null
            || entity == null || !REMAINS_CLASS.isInstance(entity)) return false;
        try {
            return "kingsrequiem:throne_demon".equals(SOURCE_TYPE.get(entity))
                && Boolean.TRUE.equals(IS_CORPSE.invoke(entity))
                && RAGDOLL.invoke(entity) != null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    /**
     * Clears PixelGore's active wound/bleed sources on nearby players, mobs and NPCs.
     * BodyState.changed() makes the authoritative change eligible for normal PixelGore sync.
     */
    public static int cleanLivingBlood(ServerLevel level, Vec3 center, double radius) {
        if (GORE_ENTITY_CLASS == null || BODY_ACCESSOR == null
            || BODY_BLEEDS == null || BODY_CHANGED == null) return 0;

        AABB bounds = new AABB(
            center.x - radius, center.y - radius, center.z - radius,
            center.x + radius, center.y + radius, center.z + radius
        );
        int cleaned = 0;
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (!GORE_ENTITY_CLASS.isInstance(living)) continue;
            try {
                Object body = BODY_ACCESSOR.invoke(living);
                if (body == null) continue;
                Object bleeds = BODY_BLEEDS.get(body);
                if (!(bleeds instanceof List<?> list) || list.isEmpty()) continue;
                list.clear();
                BODY_CHANGED.invoke(body);
                cleaned++;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // One incompatible entity must not stop the maid from cleaning the rest.
            }
        }
        return cleaned;
    }

    /** Stops the corpse's own fresh-blood drips while it is being cleaned. */
    public static void stopRemainsBleeding(Entity remains) {
        if (REMAINS_BLEED_TICKS == null || remains == null || remains.isRemoved()
            || REMAINS_CLASS == null || !REMAINS_CLASS.isInstance(remains)) return;
        try {
            REMAINS_BLEED_TICKS.setInt(remains, 0);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Not every PixelGore build exposes the drip timer.
        }
    }

    /** Drops the remains' stored vanilla loot before its voxel structure starts dissolving. */
    public static void dropLoot(Entity remains) {
        if (!isAvailable() || remains == null || remains.isRemoved()
            || !REMAINS_CLASS.isInstance(remains) || DROP_LOOT == null || REMAINS_LOOT == null) return;
        try {
            if (REMAINS_LOOT.get(remains) != null) DROP_LOOT.invoke(null, remains);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Keep cleanup safe even when PixelGore changes its optional loot API.
        }
    }

    /**
     * Progressively erodes PixelGore's actual voxel body, including its bones, using the public
     * remains bite operation. Each increasing radius removes another outer shell and syncs it.
     */
    public static int dissolveRemains(Entity remains, Vec3 center, double radius) {
        if (BITE == null || !isCleanableRemains(remains)) return 0;
        try {
            Object result = BITE.invoke(remains, center, radius, true);
            return result instanceof Number number ? number.intValue() : 0;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }

    /** Final cleanup for any voxels left after the progressive dissolve. */
    public static void discardRemains(Entity remains) {
        if (!isAvailable() || remains == null || remains.isRemoved()
            || !REMAINS_CLASS.isInstance(remains)) return;
        if (REMAINS_BLEED_TICKS != null) {
            try {
                REMAINS_BLEED_TICKS.setInt(remains, 0);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Not every PixelGore build exposes the drip timer.
            }
        }
        dropLoot(remains);
        remains.discard();
    }

    /** Moves the entire PixelGore ragdoll through RemainsEntity.moveTo, preserving its pose. */
    public static void moveRagdoll(Entity corpse, double x, double y, double z, float yaw) {
        if (!isAvailable() || MOVE_TO == null || corpse == null || !REMAINS_CLASS.isInstance(corpse)) return;
        try {
            MOVE_TO.invoke(corpse, x, y, z, yaw, 0.0F);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // A removed or changed optional-mod entity should never crash maid AI.
        }
    }
}