package ladysnake.mouthminigame.common.dialogue;

import java.util.Locale;

import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

public enum DialogueProfile {
    ASMODAY,
    BELETH,
    PURSON,
    MAID,
    KNIGHT,
    BAAL,
    CITIZEN,
    COURT_DEMON,
    BEGGAR;

    public static final String KEY = "dialogue.kingsrequiem.";
    public static final int MAX_BOND = 100;
    public static final int RELATIONSHIP_BOND = MAX_BOND / 2;

    public enum Tone {
        HOSTILE(-4),
        NEUTRAL(0),
        QUESTION(1),
        FRIENDLY(3),
        PRAISE(2),
        STORY(1),
        TOAST(2);

        private final int influence;

        Tone(int influence) {
            this.influence = influence;
        }

        public String key() {
            return KEY + "tone." + name().toLowerCase(Locale.ROOT);
        }
    }

    public static DialogueProfile of(Entity entity) {
        if (entity instanceof AsmodayEntity) return ASMODAY;
        if (entity instanceof DialogueNpc) {
            if (entity.getType() == MouthEntities.BELETH.get()) return BELETH;
            if (entity.getType() == MouthEntities.MAID.get()) return MAID;
            if (entity.getType() == MouthEntities.KNIGHT.get()) return KNIGHT;
            if (entity.getType() == MouthEntities.PURSON.get()) return PURSON;
            if (entity.getType() == MouthEntities.BAAL.get()) return BAAL;
            if (entity.getType() == MouthEntities.BAAL_CITIZEN.get()) return CITIZEN;
            if (entity.getType() == MouthEntities.THRONE_DEMON.get()) return COURT_DEMON;
            if (entity.getType() == MouthEntities.BEGGAR.get()) return BEGGAR;
            return null;
        }
        return null;
    }

    public String key() {
        return KEY + name().toLowerCase(Locale.ROOT) + ".";
    }

    public static String standing(int friendship) {
        if (friendship >= MAX_BOND) return "devoted";
        if (friendship >= RELATIONSHIP_BOND) return "trusted";
        return responseStanding(friendship);
    }

    public static String responseStanding(int friendship) {
        if (friendship <= -6) return "wary";
        if (friendship >= 8) return "close";
        return "neutral";
    }

    public int loreFragments() {
        return switch (this) {
            case ASMODAY, BELETH -> 18;
            case PURSON, MAID, KNIGHT -> 10;
            case BEGGAR -> 6;
            case BAAL, CITIZEN, COURT_DEMON -> 0;
        };
    }

    public boolean enjoysProvocation(int score) {
        return this == ASMODAY && score >= 14 || (this == PURSON) && score >= 22;
    }

    public int influence(Tone tone, int score, RandomSource random) {
        if (tone == Tone.HOSTILE && enjoysProvocation(score)) return 2;
        return switch (this) {
            case ASMODAY -> tone == Tone.QUESTION && random.nextInt(14) == 0 ? -1 : tone.influence;
            case BELETH -> tone == Tone.FRIENDLY && random.nextInt(14) == 0 ? 4 : tone.influence;
            case PURSON -> tone == Tone.QUESTION && random.nextInt(11) == 0 ? -2 : tone.influence;
            case MAID -> tone == Tone.FRIENDLY && random.nextInt(11) == 0 ? 4 : tone.influence;
            case KNIGHT -> tone == Tone.PRAISE && random.nextInt(11) == 0 ? 4 : tone.influence;
            case BEGGAR -> tone == Tone.FRIENDLY && random.nextInt(10) == 0 ? 4 : tone.influence;
            case BAAL, CITIZEN, COURT_DEMON -> tone.influence;
        };
    }
}
