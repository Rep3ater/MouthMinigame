package ladysnake.mouthminigame.common.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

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
    private static final Method GORE_BODY_OF;
    private static final Field BODY_PLAN;
    private static final Field BODY_BITS;
    private static final Field PLAN_HEIGHT_PX;
    private static final Method PLAN_GEOMETRY;
    private static final Method HIT_FRAME_OF;
    private static final Method HIT_FRAME_TO_BODY;
    private static final Method CARVER_CAPSULE;
    private static final Class<?> GOETIC_RANK_CLASS;
    private static final Method GOETIC_RANK_BY_ID;
    private static final Method GOETIC_RANK_GET;
    private static final Method GOETIC_RANK_SET;
    private static final Method GOETIC_RANK_TIER;
    private static final Method GOETIC_HIERARCHY_DAMAGE;
    private static final Method GOETIC_IS_BACKSTAB;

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
        Method goreBodyOf = null;
        Field bodyPlan = null;
        Field bodyBits = null;
        Field planHeightPx = null;
        Method planGeometry = null;
        Method hitFrameOf = null;
        Method hitFrameToBody = null;
        Method carverCapsule = null;
        try {
            ClassLoader loader = PixelGoreCompat.class.getClassLoader();
            goreEntity = Class.forName("com.pixelg.gore.body.GoreEntity", false, loader);
            bodyAccessor = goreEntity.getMethod("pixelgore$body");
            Class<?> bodyState = Class.forName("com.pixelg.gore.body.BodyState", false, loader);
            bodyBleeds = bodyState.getField("bleeds");
            bodyChanged = bodyState.getMethod("changed");
            bodyPlan = bodyState.getField("plan");
            bodyBits = bodyState.getField("bits");

            Class<?> goreServer = Class.forName("com.pixelg.gore.server.GoreServer", false, loader);
            goreBodyOf = goreServer.getMethod("bodyOf", LivingEntity.class, boolean.class);

            Class<?> bodyPlanClass = Class.forName("com.pixelg.gore.body.BodyPlan", false, loader);
            planHeightPx = bodyPlanClass.getField("heightPx");
            planGeometry = bodyPlanClass.getMethod("geometry");

            Class<?> hitFrame = Class.forName("com.pixelg.gore.damage.HitLocator$Frame", false, loader);
            hitFrameOf = hitFrame.getMethod("of", LivingEntity.class, float.class);
            hitFrameToBody = hitFrame.getMethod("toBody", Vec3.class);

            Class<?> geometry = Class.forName("com.pixelg.gore.body.PlanGeometry", false, loader);
            Class<?> voxelBits = Class.forName("com.pixelg.gore.body.VoxelBits", false, loader);
            Class<?> carver = Class.forName("com.pixelg.gore.body.Carver", false, loader);
            carverCapsule = carver.getMethod("capsule",
                geometry, voxelBits,
                double.class, double.class, double.class,
                double.class, double.class, double.class,
                double.class, double.class, int.class,
                java.util.function.IntConsumer.class, int.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            goreEntity = null;
            bodyAccessor = null;
            bodyBleeds = null;
            bodyChanged = null;
            goreBodyOf = null;
            bodyPlan = null;
            bodyBits = null;
            planHeightPx = null;
            planGeometry = null;
            hitFrameOf = null;
            hitFrameToBody = null;
            carverCapsule = null;
        }
        GORE_ENTITY_CLASS = goreEntity;
        BODY_ACCESSOR = bodyAccessor;
        BODY_BLEEDS = bodyBleeds;
        BODY_CHANGED = bodyChanged;
        GORE_BODY_OF = goreBodyOf;
        BODY_PLAN = bodyPlan;
        BODY_BITS = bodyBits;
        PLAN_HEIGHT_PX = planHeightPx;
        PLAN_GEOMETRY = planGeometry;
        HIT_FRAME_OF = hitFrameOf;
        HIT_FRAME_TO_BODY = hitFrameToBody;
        CARVER_CAPSULE = carverCapsule;
    }

    static {
        Class<?> rankClass = null;
        Method rankById = null;
        Method rankGet = null;
        Method rankSet = null;
        Method rankTier = null;
        try {
            ClassLoader loader = PixelGoreCompat.class.getClassLoader();
            rankClass = Class.forName("com.pixelg.gore.goetic.GoeticRank", false, loader);
            Class<?> origins = Class.forName("com.pixelg.gore.goetic.GoeticOriginsSystem", false, loader);
            rankById = rankClass.getMethod("byId", String.class);
            rankGet = origins.getMethod("getRank", Player.class);
            rankSet = origins.getMethod("setRank", ServerPlayer.class, rankClass);
            rankTier = rankClass.getMethod("tier");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            rankClass = null;
            rankById = null;
            rankGet = null;
            rankSet = null;
            rankTier = null;
        }
        GOETIC_RANK_CLASS = rankClass;
        GOETIC_RANK_BY_ID = rankById;
        GOETIC_RANK_GET = rankGet;
        GOETIC_RANK_SET = rankSet;
        GOETIC_RANK_TIER = rankTier;

        Method hierarchyDamage = null;
        Method isBackstab = null;
        if (rankClass != null) {
            try {
                hierarchyDamage = rankClass.getMethod("computeHierarchyDamageMultiplier", rankClass, rankClass);
                isBackstab = rankClass.getMethod("isBackstab",
                    double.class, double.class, float.class, double.class, double.class);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Older PixelGore builds can still grant artifact ranks.
            }
        }
        GOETIC_HIERARCHY_DAMAGE = hierarchyDamage;
        GOETIC_IS_BACKSTAB = isBackstab;
    }

    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (GOETIC_HIERARCHY_DAMAGE == null || GOETIC_IS_BACKSTAB == null) return;

        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (attacker == null) attacker = event.getSource().getDirectEntity();
        if (victim.level().isClientSide() || attacker == null || attacker == victim) return;

        String attackerRankId = demonRankId(attacker);
        String victimRankId = demonRankId(victim);
        // PixelGore already applies these rules to player-versus-player combat.
        if (attackerRankId == null && victimRankId == null) return;
        if (attackerRankId == null && !(attacker instanceof Player)) return;
        if (victimRankId == null && !(victim instanceof Player)) return;

        try {
            Object attackerRank = combatRank(attacker, attackerRankId);
            Object victimRank = combatRank(victim, victimRankId);
            float multiplier = (float) GOETIC_HIERARCHY_DAMAGE.invoke(null, attackerRank, victimRank);
            if (victimRank == GOETIC_RANK_BY_ID.invoke(null, "duke")
                && Boolean.TRUE.equals(GOETIC_IS_BACKSTAB.invoke(null, victim.getX(), victim.getZ(),
                    victim.getYRot(), attacker.getX(), attacker.getZ()))) {
                multiplier *= 2.0F;
                if (victim instanceof ServerPlayer player) {
                    player.displayClientMessage(Component.translatable("pixelgore.goetic.duke.backstabbed"), true);
                }
            }
            if (multiplier != 1.0F) {
                event.setNewDamage(event.getNewDamage() * multiplier);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Keep normal combat available if the optional API changes.
        }
    }

    private static Object combatRank(Entity entity, String demonRankId) throws ReflectiveOperationException {
        if (demonRankId != null) return GOETIC_RANK_BY_ID.invoke(null, demonRankId);
        return GOETIC_RANK_GET.invoke(null, entity);
    }

    private static String demonRankId(Entity entity) {
        return demonRankId(EntityType.getKey(entity.getType()).toString());
    }

    private static String demonRankId(String entityId) {
        return switch (entityId) {
            case "kingsrequiem:asmoday", "kingsrequiem:baal", "kingsrequiem:beleth", "kingsrequiem:purson" -> "king";
            case "kingsrequiem:knight", "kingsrequiem:bull_demon", "kingsrequiem:throne_demon" -> "knight";
            default -> null;
        };
    }

    public static int socialTier(Entity entity) {
        String fixed = demonRankId(entity);
        if (GOETIC_RANK_GET != null && GOETIC_RANK_TIER != null) {
            try {
                return ((Number) GOETIC_RANK_TIER.invoke(combatRank(entity, fixed))).intValue();
            } catch (ReflectiveOperationException ignored) {
                // Role ranks remain available without the integration.
            }
        }
        return "king".equals(fixed) ? 7 : "knight".equals(fixed) ? 1 : 0;
    }

    private record BloodColors(Method get, Method set, Method apply) {
        private static final BloodColors API = load();

        private static BloodColors load() {
            if (!net.neoforged.fml.ModList.get().isLoaded("pixelgore")) return null;
            try {
                Class<?> colors = Class.forName("com.pixelg.gore.body.EntityColors");
                return new BloodColors(colors.getMethod("getOrCreate", Entity.class),
                    colors.getMethod("set", String.class, int.class),
                    colors.getMethod("setOnServer", Entity.class, colors));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }
    }

    private static void applyGreyBlood(Entity entity) {
        BloodColors api = BloodColors.API;
        if (api == null) return;
        try {
            Object colors = api.get().invoke(null, entity);
            api.set().invoke(colors, "blood", 0x797979);
            api.apply().invoke(null, entity, colors);
        } catch (ReflectiveOperationException ignored) {
            // Older builds may provide partial color support.
        }
    }

    public static void onRemainsJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity remains = event.getEntity();
        if (remains instanceof LivingEntity && EntityType.getKey(remains.getType()).getNamespace().equals("kingsrequiem")) {
            applyGreyBlood(remains);
        }
        if (REMAINS_CLASS == null || SOURCE_TYPE == null || !REMAINS_CLASS.isInstance(remains)) return;
        try {
            if (SOURCE_TYPE.get(remains) instanceof String type && type.startsWith("kingsrequiem:")) {
                applyGreyBlood(remains);
            }
        } catch (ReflectiveOperationException ignored) {
            // The living body's saved colors are copied with the remains on compatible builds.
        }
        if (GOETIC_RANK_BY_ID == null || DemonOrgans.API == null) return;

        DemonOrgans api = DemonOrgans.API;
        try {
            if (!Boolean.TRUE.equals(IS_CORPSE.invoke(remains))) return;
            String rankId = demonRankId((String) SOURCE_TYPE.get(remains));
            if (rankId == null) return;

            CompoundTag health = (CompoundTag) api.health().get(remains);
            boolean wasDemonic = health.getBoolean(api.demonicKey());
            // This is the same stored heart shape used for ranked player remains.
            String heartKey = "pixelgore.implanted_heart";
            if (!health.contains(heartKey, CompoundTag.TAG_COMPOUND)
                && (int) api.severity().invoke(null, health, "heart") != api.missing()) {
                Object rank = GOETIC_RANK_BY_ID.invoke(null, rankId);
                Object heart = api.createHeart().invoke(null, api.sourceUuid().get(remains),
                    api.sourceName().get(remains), rank);
                Object info = api.readHeart().invoke(null, heart);
                health.put(heartKey, (CompoundTag) api.writeHeartTag().invoke(null, info));
            }
            health.putBoolean(api.demonicKey(), true);
            if (!wasDemonic && api.organs().get(remains) instanceof List<?> slots) {
                api.decorate().invoke(null, remains, slots);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Optional PixelGore API.
        }
    }

    private record DemonOrgans(Field health, Field organs, Field sourceUuid, Field sourceName, String demonicKey,
                               int missing, Method severity, Method decorate, Method createHeart, Method readHeart,
                               Method writeHeartTag) {
        private static final DemonOrgans API = load();

        private static DemonOrgans load() {
            try {
                ClassLoader loader = PixelGoreCompat.class.getClassLoader();
                Class<?> health = Class.forName("com.pixelg.gore.server.OrganHealth", false, loader);
                Class<?> heart = Class.forName("com.pixelg.gore.goetic.DemonHeartData", false, loader);
                Method read = heart.getMethod("read", ItemStack.class);
                return new DemonOrgans(REMAINS_CLASS.getField("organHealth"), REMAINS_CLASS.getField("organs"),
                    REMAINS_CLASS.getField("sourceUuid"), REMAINS_CLASS.getField("sourceName"),
                    (String) health.getField("DEMONIC").get(null), health.getField("MISSING").getInt(null),
                    health.getMethod("severity", CompoundTag.class, String.class),
                    health.getMethod("decorate", REMAINS_CLASS, List.class),
                    heart.getMethod("createForDemon", UUID.class, String.class, GOETIC_RANK_CLASS),
                    read, heart.getMethod("toTag", read.getReturnType()));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }
    }

    /**
     * Gives the progressive rank associated with the number of unique Asmoday artifacts eaten.
     * The bridge intentionally uses reflection so this mod still loads when PixelGore is absent.
     * Artifact one grants Knight, two grants President, and all three grant Count.
     */
    public static boolean grantArtifactRank(ServerPlayer player, int artifactCount) {
        if (player == null || artifactCount < 1 || artifactCount > 3
            || GOETIC_RANK_CLASS == null || GOETIC_RANK_BY_ID == null
            || GOETIC_RANK_GET == null || GOETIC_RANK_SET == null || GOETIC_RANK_TIER == null) {
            return false;
        }
        String[] progression = {"knight", "president", "count"};
        try {
            Object requested = GOETIC_RANK_BY_ID.invoke(null, progression[artifactCount - 1]);
            Object current = GOETIC_RANK_GET.invoke(null, player);
            if (requested == null) return false;

            int requestedTier = ((Number) GOETIC_RANK_TIER.invoke(requested)).intValue();
            int currentTier = current == null ? 0
                : ((Number) GOETIC_RANK_TIER.invoke(current)).intValue();
            // Do not downgrade a rank the player already earned independently.
            if (currentTier < requestedTier) {
                GOETIC_RANK_SET.invoke(null, player, requested);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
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
     * Removes one narrow, through-and-through spear channel from a living PixelGore body.
     * This uses PixelGore's own body-space transform and voxel carver, avoiding its normal
     * damage-scaled wound radius/depth. The channel is less than one pixel wide.
     */
    public static boolean stabThroughPixels(LivingEntity target, Entity attacker) {
        if (target == null || attacker == null || target.isRemoved()
            || GORE_ENTITY_CLASS == null || BODY_ACCESSOR == null || BODY_CHANGED == null
            || BODY_PLAN == null || BODY_BITS == null || PLAN_HEIGHT_PX == null
            || PLAN_GEOMETRY == null || HIT_FRAME_OF == null || HIT_FRAME_TO_BODY == null
            || CARVER_CAPSULE == null) return false;

        try {
            Object body = GORE_BODY_OF != null
                ? GORE_BODY_OF.invoke(null, target, true)
                : BODY_ACCESSOR.invoke(target);
            if (body == null) return false;

            Object plan = BODY_PLAN.get(body);
            Object bits = BODY_BITS.get(body);
            if (plan == null || bits == null) return false;

            int heightPx = PLAN_HEIGHT_PX.getInt(plan);
            Object geometry = PLAN_GEOMETRY.invoke(plan);
            if (geometry == null || heightPx <= 0) return false;

            var bounds = target.getBoundingBox();
            Vec3 center = bounds.getCenter();
            Vec3 direction = new Vec3(center.x - attacker.getX(), 0.0D, center.z - attacker.getZ());
            if (direction.lengthSqr() < 1.0E-6D) {
                Vec3 look = attacker.getLookAngle();
                direction = new Vec3(look.x, 0.0D, look.z);
            }
            if (direction.lengthSqr() < 1.0E-6D) return false;
            direction = direction.normalize();

            // Extend the shaft slightly past both sides of the hitbox so the channel is
            // guaranteed to pass through the whole visible body, not stop at its centre.
            double halfLength =
                Math.abs(direction.x) * bounds.getXsize() * 0.5D
                + Math.abs(direction.y) * bounds.getYsize() * 0.5D
                + Math.abs(direction.z) * bounds.getZsize() * 0.5D
                + 0.12D;
            Vec3 entry = center.subtract(direction.scale(halfLength));
            Vec3 exit = center.add(direction.scale(halfLength));

            Object frame = HIT_FRAME_OF.invoke(null, target, (float) heightPx);
            double[] a = (double[]) HIT_FRAME_TO_BODY.invoke(frame, entry);
            double[] b = (double[]) HIT_FRAME_TO_BODY.invoke(frame, exit);
            int seed = target.getRandom().nextInt();

            // PixelGore stores body geometry in pixels. A 0.9px radius makes a fine
            // one-voxel shaft; it avoids the broad crater caused by a large damage value.
            Object removed = CARVER_CAPSULE.invoke(null,
                geometry, bits,
                a[0], a[1], a[2],
                b[0], b[1], b[2],
                0.90D, 0.025D, seed, null, -1
            );
            if (!(removed instanceof Number count) || count.intValue() <= 0) return false;

            BODY_CHANGED.invoke(body);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Keep the cutscene functional when an optional PixelGore API changes.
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
