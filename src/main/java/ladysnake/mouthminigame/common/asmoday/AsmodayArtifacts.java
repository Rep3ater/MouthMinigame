package ladysnake.mouthminigame.common.asmoday;

import java.util.Comparator;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import ladysnake.mouthminigame.common.castle.CastleSecurity;
import ladysnake.mouthminigame.common.compat.PixelGoreCompat;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.item.AsmodayArtifactItem.Artifact;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Persistent, per-player progression for the three edible parts of Asmoday. */
public final class AsmodayArtifacts {
    private static final String PROGRESS_KEY = "kingsrequiem_asmoday_artifact_mask";
    private static final int ALL_ARTIFACTS = Artifact.LAMB_SKIN.bit()
        | Artifact.BULL_EYES.bit() | Artifact.ASMODAY_EYES.bit();
    private static final double EATING_RANGE = 8.0D;

    private AsmodayArtifacts() {}

    public static LiteralArgumentBuilder<CommandSourceStack> resetCommand() {
        var target = Commands.argument("player", EntityArgument.player())
            .then(Commands.literal("all").executes(context ->
                reset(context.getSource(), EntityArgument.getPlayer(context, "player"), ALL_ARTIFACTS, "all artifacts")))
            .then(resetArtifact("lamb_skin", Artifact.LAMB_SKIN))
            .then(resetArtifact("bull_eyes", Artifact.BULL_EYES))
            .then(resetArtifact("cracked_horn", Artifact.ASMODAY_EYES));
        return Commands.literal("asmodayartifacts")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("reset").then(target));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> resetArtifact(String name, Artifact artifact) {
        return Commands.literal(name).executes(context -> reset(context.getSource(),
            EntityArgument.getPlayer(context, "player"), artifact.bit(), artifact.displayName()));
    }

    private static int reset(CommandSourceStack source, ServerPlayer player, int bits, String name) {
        int before = progress(player);
        int after = before & ~bits;
        if (before == after) {
            source.sendFailure(Component.literal("No matching artifact progress for " + player.getGameProfile().getName()));
            return 0;
        }
        if (after == 0) player.getPersistentData().remove(PROGRESS_KEY);
        else player.getPersistentData().putInt(PROGRESS_KEY, after);
        source.sendSuccess(() -> Component.literal("Reset " + name + " for " + player.getGameProfile().getName()), true);
        return 1;
    }

    /** Keep consumed artifacts when a player is cloned on death or dimension-related respawn. */
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) {
            Player original = event.getOriginal();
            Player replacement = event.getEntity();
            int savedMask = original.getPersistentData().getInt(PROGRESS_KEY) & ALL_ARTIFACTS;
            if (savedMask != 0) replacement.getPersistentData().putInt(PROGRESS_KEY, savedMask);
            CastleSecurity.copyTrust(original, replacement);
        }
    }

    public static int progress(Player player) {
        return player == null ? 0 : player.getPersistentData().getInt(PROGRESS_KEY) & ALL_ARTIFACTS;
    }

    public static boolean hasAll(Player player) {
        return progress(player) == ALL_ARTIFACTS;
    }

    public static boolean has(Player player, Artifact artifact) {
        return (progress(player) & artifact.bit()) != 0;
    }

    public static boolean canConsume(Player player, Artifact artifact) {
        return player != null && player.isAlive()
            && !has(player, artifact)
            && findSleepingAsmoday(player) != null;
    }

    public static String failureReason(Player player, Artifact artifact) {
        if (player == null || !player.isAlive()) {
            return "You cannot consume this artifact right now.";
        }
        if (has(player, artifact)) {
            return "You have already consumed " + artifact.displayName() + ".";
        }
        if (findSleepingAsmoday(player) == null) {
            return "You must be close to Asmoday while he is sleeping to consume this artifact.";
        }
        return "This artifact cannot be consumed right now.";
    }

    public static boolean consume(ServerPlayer player, Artifact artifact) {
        if (!canConsume(player, artifact)) return false;

        int mask = progress(player) | artifact.bit();
        player.getPersistentData().putInt(PROGRESS_KEY, mask);

        int rankCount = Integer.bitCount(mask);
        boolean rankGranted = PixelGoreCompat.grantArtifactRank(player, rankCount);
        player.displayClientMessage(
            Component.literal(rankGranted
                ? artifact.displayName() + " consumed. A Goetic rank has awakened within you."
                : artifact.displayName() + " consumed. Install Pixelgore to receive its Goetic rank."),
            true
        );

        if (mask == ALL_ARTIFACTS) {
            AsmodayEntity asmoday = findSleepingAsmoday(player);
            if (asmoday != null) {
                asmoday.setWeakened(true);
                if (player.serverLevel() != null) {
                    player.serverLevel().sendParticles(
                        ParticleTypes.WITCH,
                        asmoday.getX(), asmoday.getEyeY(), asmoday.getZ(),
                        36, 0.55D, 0.7D, 0.55D, 0.02D
                    );
                }
            }
            player.displayClientMessage(
                Component.literal("All three parts are yours. Asmoday has been weakened; the glowing king can now be challenged."),
                false
            );
        }
        return true;
    }

    public static AsmodayEntity findSleepingAsmoday(Player player) {
        if (player == null) return null;
        AABB bounds = player.getBoundingBox().inflate(EATING_RANGE);
        return player.level().getEntitiesOfClass(
            AsmodayEntity.class,
            bounds,
            entity -> entity.isAlive() && entity.isSleeping()
                && entity.distanceToSqr(player) <= EATING_RANGE * EATING_RANGE
        ).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }
}
