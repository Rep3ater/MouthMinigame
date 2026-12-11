package ladysnake.mouthminigame.common.cutscene;

import ladysnake.mouthminigame.common.network.CutscenePayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side sequencer for the full-screen client cutscenes.
 *
 * <p>Each cutscene lasts {@link #durationTicks(Type)} server ticks. While one is active the caller is
 * responsible for freezing gameplay; the sequence/chase code skips its per-player updates. The client
 * opens the corresponding full-screen image or GIF and closes it after the same duration.</p>
 */
public final class Cutscene {
    public static final int DURATION_TICKS = 80;
    public static final int CLOSE = -1;

    public enum Type {
        BULL,
        SHEEP,
        MENINO,
        WIGGLYPAINT,
        SPARE,
        KILL;

        public boolean usesGif() {
            return this == WIGGLYPAINT || this == SPARE || this == KILL;
        }
    }

    /** Exact playback lengths for the authored ending GIFs at 20 game ticks per second. */
    public static int durationTicks(Type type) {
        return switch (type) {
            case SPARE -> 24; // 12 frames × 2 ticks
            case KILL -> 36;  // 18 frames × 2 ticks
            default -> DURATION_TICKS;
        };
    }

    private static final Map<UUID, Entry> ENTRIES = new HashMap<>();

    private Cutscene() {}

    private static final class Entry {
        final Type type;
        final int endTick;
        boolean closed;

        Entry(Type type, int endTick) {
            this.type = type;
            this.endTick = endTick;
        }
    }

    public static void start(ServerPlayer player, Type type) {
        int endTick = player.serverLevel().getServer().getTickCount() + durationTicks(type);
        ENTRIES.put(player.getUUID(), new Entry(type, endTick));
        PacketDistributor.sendToPlayer(player, new CutscenePayload(type.ordinal()));
    }

    public static void close(ServerPlayer player) {
        if (ENTRIES.containsKey(player.getUUID())) {
            PacketDistributor.sendToPlayer(player, new CutscenePayload(CLOSE));
        }
    }

    public static boolean isActive(ServerPlayer player) {
        Entry entry = ENTRIES.get(player.getUUID());
        return entry != null && player.serverLevel().getServer().getTickCount() < entry.endTick;
    }

    public static boolean isFinished(ServerPlayer player) {
        Entry entry = ENTRIES.get(player.getUUID());
        return entry != null && player.serverLevel().getServer().getTickCount() >= entry.endTick;
    }

    /**
     * @return the finished cutscene type and removes its state, or {@code null} if still running/not active.
     */
    @Nullable
    public static Type finish(ServerPlayer player) {
        Entry entry = ENTRIES.get(player.getUUID());
        if (entry == null || player.serverLevel().getServer().getTickCount() < entry.endTick) {
            return null;
        }
        ENTRIES.remove(player.getUUID());
        return entry.type;
    }

    public static void clear(ServerPlayer player) {
        ENTRIES.remove(player.getUUID());
    }

    public static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Entry entry = ENTRIES.get(player.getUUID());
            if (entry == null) {
                continue;
            }
            if (!entry.closed && now >= entry.endTick) {
                entry.closed = true;
                PacketDistributor.sendToPlayer(player, new CutscenePayload(CLOSE));
            }
            if (now > entry.endTick + 200) {
                ENTRIES.remove(player.getUUID());
            }
        }
        ENTRIES.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            return player == null && now > entry.getValue().endTick + 200;
        });
    }
}