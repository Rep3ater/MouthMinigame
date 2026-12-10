package ladysnake.mouthminigame.common.dialogue;

import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.DialogueNpc;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import net.minecraft.world.entity.Entity;

import java.util.Locale;

public enum DialogueProfile {
    ASMODAY,
    BELETH,
    PURSON;

    public static final String KEY = "dialogue.kingsrequiem.";
    public static final int LINES_PER_TONE = 4;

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
        if (entity instanceof DialogueNpc) return entity.getType() == MouthEntities.BELETH.get() ? BELETH : PURSON;
        return null;
    }

    public String key() {
        return KEY + name().toLowerCase(Locale.ROOT) + ".";
    }

    public static String standing(int friendship) {
        if (friendship <= -6) return "wary";
        if (friendship >= 8) return "close";
        return "neutral";
    }

    public int influence(Tone tone, int option) {
        return switch (this) {
            case ASMODAY -> tone == Tone.QUESTION && option == 2 ? -1 : tone.influence;
            case BELETH -> tone == Tone.FRIENDLY && option == 1 ? 4 : tone.influence;
            case PURSON -> tone == Tone.QUESTION && option == 1 ? -2 : tone.influence;
        };
    }
}
