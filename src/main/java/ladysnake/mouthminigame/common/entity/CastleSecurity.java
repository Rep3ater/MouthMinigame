package ladysnake.mouthminigame.common.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import java.util.Comparator;

/** Night-time castle intrusion checks shared by the guards and the maids. */
public final class CastleSecurity {
    private static final double ALERT_RADIUS = 96.0D;
    private static final double VIEW_DOT_MINIMUM = 0.34D; // Approximately a 140-degree forward field.

    private CastleSecurity() {}

    public static boolean isNight(Level level) {
        return level != null && !level.isDay();
    }

    public static boolean isHidden(Player player) {
        return player == null || player.hasEffect(MobEffects.INVISIBILITY) || player.isInvisible();
    }

    /** True only when the living, non-spectator player is in the observer's forward view and ray. */
    public static boolean canSeeIntruder(DialogueNpc observer, Player player, double range) {
        if (observer == null || player == null || !isNight(observer.level())
            || !player.isAlive() || player.isSpectator() || isHidden(player)
            || observer.level() != player.level()) {
            return false;
        }

        Vec3 eye = observer.getEyePosition();
        Vec3 target = player.getEyePosition();
        Vec3 delta = target.subtract(eye);
        double distanceSqr = delta.lengthSqr();
        if (distanceSqr < 1.0E-4D || distanceSqr > range * range) return false;

        Vec3 direction = delta.normalize();
        if (observer.getViewVector(1.0F).dot(direction) < VIEW_DOT_MINIMUM) return false;

        return observer.level().clip(new ClipContext(
            eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, observer
        )).getType() == HitResult.Type.MISS;
    }

    public static Player findVisibleIntruder(DialogueNpc observer, double range) {
        if (observer == null || !isNight(observer.level())) return null;
        AABB bounds = observer.getBoundingBox().inflate(range);
        return observer.level().getEntitiesOfClass(Player.class, bounds,
                player -> canSeeIntruder(observer, player, range))
            .stream()
            .min(Comparator.comparingDouble(observer::distanceToSqr))
            .orElse(null);
    }

    /**
     * A maid's alarm or a guard's sighting is propagated to every loaded guard around the
     * sighting. The guard's own home-radius check prevents a propagated target from dragging
     * a post far away across the entire world.
     */
    public static void alertNearbyGuards(DialogueNpc source, Player intruder) {
        if (source == null || intruder == null || !(source.level() instanceof ServerLevel server)
            || !isNight(server) || !intruder.isAlive() || isHidden(intruder)) {
            return;
        }

        AABB bounds = source.getBoundingBox().inflate(ALERT_RADIUS);
        for (DialogueNpc npc : server.getEntitiesOfClass(
            DialogueNpc.class, bounds,
            candidate -> candidate != source && candidate.getType() == MouthEntities.KNIGHT.get()
                && candidate.isAlive()
        )) {
            npc.receiveCastleAlarm(intruder);
        }
        if (source.getType() == MouthEntities.KNIGHT.get()) {
            source.receiveCastleAlarm(intruder);
        }
    }
}
