package ladysnake.mouthminigame.common.network;

import ladysnake.mouthminigame.common.effect.UnknownIdentityEffects;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class UnknownIdentitySync {
    private static final Map<UUID, Boolean> SYNCED = new ConcurrentHashMap<>();

    private UnknownIdentitySync() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(UnknownIdentitySync::onServerTick);
        NeoForge.EVENT_BUS.addListener(UnknownIdentitySync::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(UnknownIdentitySync::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(UnknownIdentitySync::onPlayerLogout);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tick(player);
        }
    }

    private static void tick(ServerPlayer player) {
        if (player.tickCount % 5 != 0) return;
        boolean visible = player.getEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY) != null;
        Boolean previous = SYNCED.get(player.getUUID());
        if (previous == null) {
            if (visible) sync(player);
            else SYNCED.put(player.getUUID(), false);
        } else if (previous != visible) {
            sync(player);
        }
    }

    public static void sync(ServerPlayer player) {
        boolean visible = player.getEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY) != null;
        SYNCED.put(player.getUUID(), visible);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            player,
            new UnknownIdentitySyncPayload(player.getId(), visible)
        );
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) SYNCED.remove(player.getUUID());
    }
}