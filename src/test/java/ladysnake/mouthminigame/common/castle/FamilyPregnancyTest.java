package ladysnake.mouthminigame.common.castle;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FamilyPregnancyTest {
    private static final long START_TIME = 1_800_000_000_000L;
    private static final long ONE_WEEK = Duration.ofDays(7).toMillis();

    @Test
    void savedPregnancyReachesItsDueDateAfterAWeekOffline() {
        UUID coParent = UUID.randomUUID();
        FamilyPregnancy original = FamilyPregnancy.begin(coParent, START_TIME);
        FamilyPregnancy loaded = FamilyPregnancy.load(original.save());

        assertEquals(original.child(), loaded.child());
        assertEquals(coParent, loaded.coParent());
        assertEquals(0, loaded.progress(START_TIME));
        assertEquals(FamilyPregnancy.FULL_PROGRESS / 2, loaded.progress(START_TIME + ONE_WEEK / 2));
        assertEquals(1, loaded.remaining(START_TIME + ONE_WEEK - 1));
        assertEquals(FamilyPregnancy.FULL_PROGRESS - 1, loaded.progress(START_TIME + ONE_WEEK - 1));
        assertEquals(0, loaded.remaining(START_TIME + ONE_WEEK));
        assertEquals(FamilyPregnancy.FULL_PROGRESS, loaded.progress(START_TIME + ONE_WEEK));
    }

    @Test
    void activeLaborSurvivesSavingAndAClockAdjustment() {
        FamilyPregnancy labor = FamilyPregnancy.begin(UUID.randomUUID(), START_TIME).advanceLabor().advanceLabor();
        FamilyPregnancy loaded = FamilyPregnancy.load(labor.save());

        assertEquals(labor, loaded);
        assertEquals(1, loaded.laborTicks());
        assertEquals(FamilyPregnancy.FULL_PROGRESS, loaded.progress(START_TIME));
    }

    @Test
    void changingTheAgePreservesBothIdentities() {
        FamilyPregnancy original = FamilyPregnancy.begin(UUID.randomUUID(), START_TIME);
        FamilyPregnancy aged = original.atAge(START_TIME, ONE_WEEK / 2);
        assertEquals(original.coParent(), aged.coParent());
        assertEquals(original.child(), aged.child());
        assertEquals(ONE_WEEK / 2, aged.remaining(START_TIME));
        assertEquals(0, aged.atAge(START_TIME, ONE_WEEK).remaining(START_TIME));
    }

    @Test
    void worldsWithoutPregnancyDataLoadWithoutAnActivePregnancy() {
        assertNull(FamilyPregnancy.load(new net.minecraft.nbt.CompoundTag()));
    }
}
