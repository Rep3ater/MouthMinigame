package ladysnake.mouthminigame.common.drunk;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import ladysnake.mouthminigame.common.effect.UnknownIdentityEffects;
import ladysnake.mouthminigame.common.network.DrunkLeanPayload;
import ladysnake.mouthminigame.common.network.DrunkRagdollPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-side drunkenness: stacking levels per shot plus the ragdoll pose. */
public final class DrunkHandler {
    /** Highest amplifier (level 10). */
    public static final int MAX_AMPLIFIER = 9;
    /** Safety cap: a fallen player is always stood back up after this many ticks. */
    private static final int MAX_RAGDOLL_TICKS = 100;
    private static final Map<UUID, Integer> RAGDOLLED = new HashMap<>();

    private DrunkHandler() {}

    /** Called when a shot has been drunk. Each shot raises the drunk level by one. */
    public static void addShot(ServerPlayer player) {
        MobEffectInstance current = player.getEffect(UnknownIdentityEffects.DRUNK);
        int amplifier = current == null ? 0 : Math.min(MAX_AMPLIFIER, current.getAmplifier() + 1);
        int level = amplifier + 1;

        // 1 minute + 30s per level, so heavier drinking lasts longer.
        int duration = 20 * (60 + 30 * level);
        player.addEffect(new MobEffectInstance(UnknownIdentityEffects.DRUNK, duration, amplifier, false, false, true));

        // Screen distortion is handled by the drunk shader, so no vanilla nausea.
        if (level >= 7) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, level >= 9 ? 1 : 0, false, false, false));
        }
    }

    /** Relays a player's body lean to everyone else tracking them. */
    public static void handleLean(DrunkLeanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            float lean = Float.isFinite(payload.lean()) ? Math.max(-90.0F, Math.min(90.0F, payload.lean())) : 0.0F;
            PacketDistributor.sendToPlayersTrackingEntity(player, new DrunkLeanPayload(player.getId(), lean));
        });
    }

    public static void handleRagdoll(DrunkRagdollPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (payload.fallen()) {
                // Only drunk players may ragdoll.
                if (!player.hasEffect(UnknownIdentityEffects.DRUNK) || RAGDOLLED.containsKey(player.getUUID())) return;
                RAGDOLLED.put(player.getUUID(), MAX_RAGDOLL_TICKS);
                player.setForcedPose(Pose.SWIMMING);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    MouthSoundEvents.PLAYER_DRUNK_FALL.get(), SoundSource.PLAYERS, 1.0F, 0.9F);
            } else {
                standUp(player);
            }
        });
    }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Integer>> it = RAGDOLLED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            int left = entry.getValue() - 1;
            if (player == null) {
                it.remove();
            } else if (left <= 0 || !player.isAlive()) {
                player.setForcedPose(null);
                it.remove();
            } else {
                entry.setValue(left);
            }
        }
    }

    private static void standUp(ServerPlayer player) {
        if (RAGDOLLED.remove(player.getUUID()) != null) {
            player.setForcedPose(null);
        }
    }
}
