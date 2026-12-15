package ladysnake.mouthminigame.common.castle;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CastleReign extends SavedData {
    private static final Factory<CastleReign> FACTORY = new Factory<>(CastleReign::new, CastleReign::load);
    private static final int RADIUS = 64;
    private final Map<BlockPos, Court> courts = new HashMap<>();

    public enum Policy {
        OPEN("open"), STANDARD("standard"), LOCKDOWN("lockdown");

        final String key;

        Policy(String key) {
            this.key = key;
        }
    }

    static final class Court {
        final BlockPos throne;
        UUID ruler;
        String rulerName;
        Policy policy = Policy.STANDARD;
        DyeColor color = DyeColor.PURPLE;
        int emeralds;

        Court(BlockPos throne, UUID ruler, String rulerName) {
            this.throne = throne.immutable();
            this.ruler = ruler;
            this.rulerName = rulerName;
        }
    }

    BlockPos assignNearest(ServerLevel level, Vec3 origin, ServerPlayer player) {
        BlockPos throne = null;
        double bestDistance = RADIUS * RADIUS;
        for (BlockPos saved : courts.keySet()) {
            double distance = saved.distToCenterSqr(origin);
            if (distance < bestDistance) {
                throne = saved;
                bestDistance = distance;
            }
        }
        AABB search = AABB.ofSize(origin, RADIUS * 2, RADIUS * 2, RADIUS * 2);
        for (DialogueNpc npc : level.getEntitiesOfClass(DialogueNpc.class, search, DialogueNpc::isAlive)) {
            BlockPos candidate = npc instanceof AsmodayEntity asmoday ? asmoday.castleThrone()
                : npc.hasThroneDuty() ? npc.blockPosition() : null;
            if (candidate == null) continue;
            double distance = candidate.distToCenterSqr(origin);
            if (distance < bestDistance) {
                throne = candidate;
                bestDistance = distance;
            }
        }
        if (throne == null) return null;
        Court court = courts.computeIfAbsent(throne, pos ->
            new Court(pos, player.getUUID(), player.getGameProfile().getName()));
        court.ruler = player.getUUID();
        court.rulerName = player.getGameProfile().getName();
        setDirty();
        return throne;
    }

    static CastleReign get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "kingsrequiem_castles");
    }

    public static boolean crown(ServerLevel level, BlockPos throne, ServerPlayer player) {
        CastleReign reign = get(level);
        if (reign.courts.putIfAbsent(throne.immutable(),
            new Court(throne, player.getUUID(), player.getGameProfile().getName())) == null) {
            reign.setDirty();
            return true;
        }
        return false;
    }

    Court courtAt(BlockPos position) {
        Court nearest = null;
        double bestDistance = RADIUS * RADIUS;
        for (var entry : courts.entrySet()) {
            double distance = entry.getKey().distSqr(position);
            if (distance < bestDistance) {
                nearest = entry.getValue();
                bestDistance = distance;
            }
        }
        return nearest;
    }

    private static CastleReign load(CompoundTag tag, HolderLookup.Provider registries) {
        CastleReign reign = new CastleReign();
        ListTag entries = tag.getList("Courts", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            if (!entry.hasUUID("Ruler") || !entry.contains("Throne", Tag.TAG_LONG)) continue;
            BlockPos throne = BlockPos.of(entry.getLong("Throne"));
            Court court = new Court(throne, entry.getUUID("Ruler"), entry.getString("RulerName"));
            for (Policy policy : Policy.values()) {
                if (policy.key.equals(entry.getString("Policy"))) court.policy = policy;
            }
            court.emeralds = Math.max(0, entry.getInt("Emeralds"));
            court.color = DyeColor.byName(entry.getString("Color"), DyeColor.PURPLE);
            reign.courts.put(throne, court);
        }
        return reign;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        courts.forEach((throne, court) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Throne", throne.asLong());
            entry.putUUID("Ruler", court.ruler);
            entry.putString("RulerName", court.rulerName);
            entry.putString("Policy", court.policy.key);
            entry.putString("Color", court.color.getName());
            entry.putInt("Emeralds", court.emeralds);
            entries.add(entry);
        });
        tag.put("Courts", entries);
        return tag;
    }
}
