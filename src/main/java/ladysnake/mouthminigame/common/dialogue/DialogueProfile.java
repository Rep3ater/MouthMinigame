package ladysnake.mouthminigame.common.dialogue;

import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.DialogueNpc;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import net.minecraft.world.entity.Entity;

import java.util.Locale;

public enum DialogueProfile {
    ASMODAY,
    BELETH,
    PURSON,
    MAID,
    KNIGHT;

    public static final String KEY = "dialogue.kingsrequiem.";
    public static final int GREETINGS_PER_STANDING = 6;
    public static final int MAX_BOND = 40;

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
            return null;
        }
        return null;
    }

    public String key() {
        return KEY + name().toLowerCase(Locale.ROOT) + ".";
    }

    public static String standing(int friendship) {
        if (friendship >= MAX_BOND) return "devoted";
        if (friendship >= 22) return "trusted";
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
<<<<<<< Updated upstream
            case PURSON, MAID, KNIGHT -> 10;
=======
            case PURSON -> 10;
>>>>>>> Stashed changes
        };
    }

    public int linesPerTone() {
<<<<<<< Updated upstream
        return this == PURSON || this == MAID || this == KNIGHT ? 11 : 14;
    }

    public boolean enjoysProvocation(int score) {
        return this == ASMODAY && score >= 14 || (this == PURSON) && score >= 22;
=======
        return this == PURSON ? 11 : 14;
    }

    public boolean enjoysProvocation(int score) {
        return this == ASMODAY && score >= 14 || this == PURSON && score >= 22;
>>>>>>> Stashed changes
    }

    public int influence(Tone tone, int option, int score) {
        if (tone == Tone.HOSTILE && enjoysProvocation(score)) return 2;
        return switch (this) {
            case ASMODAY -> tone == Tone.QUESTION && option == 2 ? -1 : tone.influence;
            case BELETH -> tone == Tone.FRIENDLY && option == 1 ? 4 : tone.influence;
            case PURSON -> tone == Tone.QUESTION && option == 1 ? -2 : tone.influence;
            case MAID -> tone == Tone.FRIENDLY && option == 0 ? 4 : tone.influence;
            case KNIGHT -> tone == Tone.PRAISE && option == 0 ? 4 : tone.influence;
        };
    }
}
