package ladysnake.mouthminigame.common.castle;

import java.util.Comparator;

import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Shared visibility, weapon-detection, and alarm rules for the castle staff. */
public final class CastleSecurity {
    private static final double ALERT_RADIUS = 96.0D;
    private static final double VIEW_DOT_MINIMUM = 0.34D; // Approximately a 140-degree forward field.
    private static final double ASMODAY_PERSONAL_SPACE = 12.0D;
    private static final String TRUSTED_PLAYER_TAG = "kingsrequiem_asmoday_trusted";

    private CastleSecurity() {}

    public static boolean isTrustedByAsmoday(Player player) {
        return player != null && player.getPersistentData().getBoolean(TRUSTED_PLAYER_TAG);
    }

    public static void trustPlayer(Player player) {
        if (player != null) player.getPersistentData().putBoolean(TRUSTED_PLAYER_TAG, true);
    }

    public static void copyTrust(Player original, Player replacement) {
        if (isTrustedByAsmoday(original)) trustPlayer(replacement);
    }

    public static boolean isNight(Level level) {
        return level != null && !level.isDay();
    }

    public static boolean isHidden(Player player) {
        return player == null || player.hasEffect(MobEffects.INVISIBILITY) || player.isInvisible();
    }

    /** A drawn melee or ranged weapon in either hand counts as an armed intrusion. */
    public static boolean isArmed(Player player) {
        return player != null && (isWeapon(player.getMainHandItem()) || isWeapon(player.getOffhandItem()));
    }

    private static boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return stack.getItem() instanceof SwordItem
            || stack.getItem() instanceof AxeItem
            || stack.getItem() instanceof MaceItem
            || stack.getItem() instanceof TridentItem
            || stack.getItem() instanceof BowItem
            || stack.getItem() instanceof CrossbowItem
            || stack.getItem() instanceof ladysnake.mouthminigame.common.item.AsmodaysSpearItem;
    }

    /** The king's immediate area is guarded even during the day and even against unarmed guests. */
    public static boolean isNearAsmoday(Player player, double range) {
        if (player == null || range <= 0.0D) return false;
        AABB bounds = player.getBoundingBox().inflate(range);
        return !player.level().getEntitiesOfClass(
            AsmodayEntity.class, bounds,
            king -> king.isAlive() && king.distanceToSqr(player) <= range * range
        ).isEmpty();
    }

    /** True only when the living player is in view and the observer has a reason to raise an alarm. */
    public static boolean canSeeIntruder(DialogueNpc observer, Player player, double range) {
        if (observer == null || player == null || isTrustedByAsmoday(player)
            || !player.isAlive() || player.isSpectator() || isHidden(player)
            || observer.level() != player.level()) {
            return false;
        }

        boolean isSecurityConcern = isNight(observer.level())
            || isArmed(player)
            || isNearAsmoday(player, ASMODAY_PERSONAL_SPACE);
        if (!isSecurityConcern) return false;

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

    /** Finds any visible-to-the-world guest who has entered the king's immediate personal space. */
    public static Player findPlayerNearAsmoday(AsmodayEntity king, double range) {
        if (king == null || range <= 0.0D) return null;
        AABB bounds = king.getBoundingBox().inflate(range);
        return king.level().getEntitiesOfClass(Player.class, bounds,
                player -> player.isAlive() && !player.isSpectator() && !isHidden(player)
                    && !isTrustedByAsmoday(player)
                    && king.distanceToSqr(player) <= range * range)
            .stream()
            .min(Comparator.comparingDouble(king::distanceToSqr))
            .orElse(null);
    }

    /** Used by every staff member's combat target goal: armed players only. */
    public static boolean canSeeArmedIntruder(DialogueNpc observer, Player player, double range) {
        if (observer instanceof AsmodayEntity king && king.isSpared()) return false;
        return isArmed(player) && canSeeIntruder(observer, player, range);
    }

    public static Player findVisibleIntruder(DialogueNpc observer, double range) {
        if (observer == null) return null;
        AABB bounds = observer.getBoundingBox().inflate(range);
        return observer.level().getEntitiesOfClass(Player.class, bounds,
                player -> canSeeIntruder(observer, player, range))
            .stream()
            .min(Comparator.comparingDouble(observer::distanceToSqr))
            .orElse(null);
    }

    /**
     * A guard or maid sighting is propagated to nearby guards. Asmoday can also raise this alarm
     * when a player enters his personal space, ensuring the guards close in from their posts.
     */
    public static void alertNearbyGuards(DialogueNpc source, Player intruder) {
        if (source == null || intruder == null || !(source.level() instanceof ServerLevel server)
            || !intruder.isAlive() || intruder.isSpectator() || isHidden(intruder)
            || (!isNight(server) && !isArmed(intruder)
                && !isNearAsmoday(intruder, ASMODAY_PERSONAL_SPACE))) {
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
