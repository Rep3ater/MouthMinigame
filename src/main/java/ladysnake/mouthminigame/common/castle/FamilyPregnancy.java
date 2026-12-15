package ladysnake.mouthminigame.common.castle;

import java.time.Duration;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

record FamilyPregnancy(UUID coParent, UUID child, long dueAt, int laborTicks) {
    static final long WEEK_MILLIS = Duration.ofDays(7).toMillis();
    static final int FULL_PROGRESS = 200;
    static final int LABOR_TICKS = 30 * 20;

    static FamilyPregnancy begin(UUID coParent, long now) {
        return new FamilyPregnancy(coParent, UUID.randomUUID(), now + WEEK_MILLIS, -1);
    }

    FamilyPregnancy atAge(long now, long elapsedMillis) {
        long elapsed = Math.clamp(elapsedMillis, 0, WEEK_MILLIS);
        return new FamilyPregnancy(coParent, child, now + WEEK_MILLIS - elapsed, -1);
    }
    long remaining(long now) {
        return Math.clamp(dueAt - now, 0, WEEK_MILLIS);
    }

    int progress(long now) {
        if (laborTicks >= 0) return FULL_PROGRESS;
        return (int) ((WEEK_MILLIS - remaining(now)) * FULL_PROGRESS / WEEK_MILLIS);
    }

    FamilyPregnancy advanceLabor() {
        return new FamilyPregnancy(coParent, child, dueAt, Math.min(LABOR_TICKS, laborTicks + 1));
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putUUID("CoParent", coParent);
        tag.putUUID("Child", child);
        tag.putLong("DueAt", dueAt);
        tag.putInt("LaborTicks", laborTicks);
        return tag;
    }

    static FamilyPregnancy load(CompoundTag tag) {
        if (!tag.hasUUID("CoParent") || !tag.hasUUID("Child") || tag.getLong("DueAt") <= 0) return null;
        int laborTicks = tag.contains("LaborTicks", Tag.TAG_INT)
            ? Math.clamp(tag.getInt("LaborTicks"), -1, LABOR_TICKS) : -1;
        return new FamilyPregnancy(tag.getUUID("CoParent"), tag.getUUID("Child"), tag.getLong("DueAt"), laborTicks);
    }
}
