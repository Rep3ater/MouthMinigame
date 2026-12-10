package ladysnake.mouthminigame.common.item;

import com.mojang.logging.LogUtils;
import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;

/**
 * Server-authoritative momentum for Asmoday's Spear.
 *
 * Momentum is deliberately uncapped: sprinting while holding the spear builds it
 * continuously. It increases movement speed and the damage of spear hits, and
 * bleeds away when the player stops sprinting or puts the spear away.
 */
public final class AsmodaysSpearMomentum {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<UUID, Double> MOMENTUM = new HashMap<>();
    private static final Set<UUID> LOGGED_ACTIVE_PLAYERS = new HashSet<>();

    private static final double MOMENTUM_GAIN_PER_TICK = 0.02D;
    private static final double MOMENTUM_DECAY_PER_TICK = 0.025D;
    private static final double SPEED_PER_MOMENTUM = 0.035D;
    private static final double DAMAGE_PER_MOMENTUM = 0.10D;

    private static final net.minecraft.resources.ResourceLocation SPEED_MODIFIER_ID =
        MouthMinigameMod.id("asmodays_spear_momentum_speed");

    private AsmodaysSpearMomentum() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        UUID playerId = player.getUUID();
        if (!player.isAlive() || !player.getMainHandItem().is(MouthItems.ASMODAYS_SPEAR.get())) {
            clear(player);
            return;
        }

        Vec3 velocity = player.getDeltaMovement();
        double horizontalSpeedSqr = velocity.x * velocity.x + velocity.z * velocity.z;
        // Use actual horizontal movement rather than isSprinting(): sprint state can be
        // suppressed by other combat mods or movement states even while the player runs.
        boolean buildingMomentum = horizontalSpeedSqr > 1.0E-6D;

        double momentum = MOMENTUM.getOrDefault(playerId, 0.0D);
        if (buildingMomentum) {
            momentum += MOMENTUM_GAIN_PER_TICK;
        } else {
            momentum = Math.max(0.0D, momentum - MOMENTUM_DECAY_PER_TICK);
        }

        if (momentum <= 0.0D) {
            MOMENTUM.remove(playerId);
            removeSpeedModifier(player);
            return;
        }

        MOMENTUM.put(playerId, momentum);
        applySpeedModifier(player, momentum);
        if (buildingMomentum && LOGGED_ACTIVE_PLAYERS.add(playerId)) {
            LOGGER.info("Asmoday's Spear momentum activated for {}", player.getGameProfile().getName());
        }

        if (buildingMomentum) {
            spawnMomentumParticles(player, momentum);
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }

        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof Player player)) {
            return;
        }

        Entity direct = event.getSource().getDirectEntity();
        boolean spearMeleeHit = direct == player
            && player.getMainHandItem().is(MouthItems.ASMODAYS_SPEAR.get());
        boolean thrownSpearHit = direct instanceof ItemSupplier projectile
            && projectile.getItem().is(MouthItems.ASMODAYS_SPEAR.get());
        if (!spearMeleeHit && !thrownSpearHit) {
            return;
        }

        double momentum = MOMENTUM.getOrDefault(player.getUUID(), 0.0D);
        if (momentum <= 0.0D) {
            return;
        }

        // Apply after vanilla's attack damage calculation but before mitigation,
        // so armor and other target-side defenses still work normally.
        double damageMultiplier = 1.0D + momentum * DAMAGE_PER_MOMENTUM;
        event.setAmount((float) (event.getAmount() * damageMultiplier));
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        clear(event.getEntity());
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        clear(event.getEntity());
    }

    private static void applySpeedModifier(Player player, double momentum) {
        AttributeInstance movementSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movementSpeed == null) {
            return;
        }

        movementSpeed.addOrUpdateTransientModifier(new AttributeModifier(
            SPEED_MODIFIER_ID,
            momentum * SPEED_PER_MOMENTUM,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        ));
    }

    private static void removeSpeedModifier(Player player) {
        AttributeInstance movementSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movementSpeed != null) {
            movementSpeed.removeModifier(SPEED_MODIFIER_ID);
        }
    }

    private static void spawnMomentumParticles(ServerPlayer player, double momentum) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();

        // Leave the purple trail just behind the runner rather than at the spear tip.
        double x = player.getX() - look.x * 0.4D;
        double y = player.getY() + 0.18D;
        double z = player.getZ() - look.z * 0.4D;
        float particleScale = (float) (0.35D + momentum * 0.015D);

        level.sendParticles(
            new DustParticleOptions(new Vector3f(0.52F, 0.12F, 0.95F), particleScale),
            x, y, z,
            2,
            0.10D, 0.12D, 0.10D,
            0.005D
        );
    }

    private static void clear(Player player) {
        MOMENTUM.remove(player.getUUID());
        LOGGED_ACTIVE_PLAYERS.remove(player.getUUID());
        removeSpeedModifier(player);
    }
}
