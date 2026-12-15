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
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * Server-authoritative momentum for Asmoday's Spear.
 *
 * Tracks actual server-side horizontal displacement per tick (because {@code ServerPlayer#getDeltaMovement()}
 * is near-zero on dedicated/integrated servers), builds uncapped Arcane momentum while moving with the spear,
 * boosts movement speed, and scales melee &amp; thrown damage.
 */
public final class AsmodaysSpearMomentum {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<UUID, Double> MOMENTUM = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static final Map<UUID, Integer> GRACE_TICKS = new HashMap<>();
    private static final Set<UUID> LOGGED_ACTIVE_PLAYERS = new HashSet<>();

    private static final double MOMENTUM_GAIN_PER_TICK = 0.032D;
    private static final double MOMENTUM_DECAY_PER_TICK = 0.025D;
    private static final double SPEED_PER_MOMENTUM = 0.04D;
    private static final double DAMAGE_PER_MOMENTUM = 0.14D;

    private static final DustParticleOptions ARCANE_PURPLE =
            new DustParticleOptions(new Vector3f(0.36F, 0.08F, 0.72F), 0.95F);
    private static final DustParticleOptions ARCANE_MAGENTA =
            new DustParticleOptions(new Vector3f(0.98F, 0.18F, 0.82F), 0.85F);
    private static final DustParticleOptions ARCANE_BLACK =
            new DustParticleOptions(new Vector3f(0.04F, 0.01F, 0.08F), 0.9F);

    private static final net.minecraft.resources.ResourceLocation SPEED_MODIFIER_ID =
            MouthMinigameMod.id("asmodays_spear_momentum_speed");

    private AsmodaysSpearMomentum() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        UUID playerId = player.getUUID();
        Vec3 pos = player.position();
        Vec3 prev = LAST_POS.put(playerId, pos);

        if (!player.isAlive() || !player.getMainHandItem().is(MouthItems.ASMODAYS_SPEAR.get())) {
            clear(player);
            return;
        }

        double horizDist = 0.0D;
        if (prev != null) {
            double dx = pos.x - prev.x;
            double dz = pos.z - prev.z;
            double d = Math.hypot(dx, dz);
            if (d < 4.0D) {
                horizDist = d;
            }
        }

        boolean movingNow = horizDist > 0.075D || player.isSprinting();
        if (movingNow) {
            GRACE_TICKS.put(playerId, 4);
        } else {
            int grace = GRACE_TICKS.getOrDefault(playerId, 0);
            if (grace > 0) {
                GRACE_TICKS.put(playerId, grace - 1);
                movingNow = true;
            }
        }

        double momentum = MOMENTUM.getOrDefault(playerId, 0.0D);
        if (movingNow) {
            double speedFactor = Math.min(2.4D, 0.75D + horizDist * 4.2D);
            momentum += MOMENTUM_GAIN_PER_TICK * speedFactor;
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
        if (movingNow && LOGGED_ACTIVE_PLAYERS.add(playerId)) {
            LOGGER.info("Asmoday's Spear momentum activated for {}", player.getGameProfile().getName());
        }

        if (movingNow) {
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

        double damageMultiplier = 1.0D + momentum * DAMAGE_PER_MOMENTUM;
        event.setAmount((float) (event.getAmount() * damageMultiplier));

        if (player instanceof ServerPlayer sp) {
            Vec3 hit = event.getEntity().getBoundingBox().getCenter();
            sp.serverLevel().sendParticles(ARCANE_MAGENTA, hit.x, hit.y, hit.z, 12, 0.30, 0.35, 0.30, 0.05);
            sp.serverLevel().sendParticles(ARCANE_PURPLE, hit.x, hit.y, hit.z, 10, 0.35, 0.40, 0.35, 0.04);
            sp.serverLevel().sendParticles(ARCANE_BLACK, hit.x, hit.y, hit.z, 6, 0.25, 0.25, 0.25, 0.02);
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        clear(event.getEntity());
        LAST_POS.remove(event.getEntity().getUUID());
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
        double x = player.getX() - look.x * 0.45D;
        double y = player.getY() + 0.35D;
        double z = player.getZ() - look.z * 0.45D;

        level.sendParticles(ARCANE_PURPLE, x, y, z, 2, 0.16, 0.20, 0.16, 0.01);
        level.sendParticles(ARCANE_MAGENTA, x, y + 0.25D, z, momentum > 1.5D ? 2 : 1, 0.18, 0.24, 0.18, 0.015);
        level.sendParticles(ARCANE_BLACK, x, y + 0.1D, z, 1, 0.12, 0.16, 0.12, 0.005);
    }

    private static void clear(Player player) {
        UUID id = player.getUUID();
        MOMENTUM.remove(id);
        GRACE_TICKS.remove(id);
        LOGGED_ACTIVE_PLAYERS.remove(id);
        removeSpeedModifier(player);
    }
}
