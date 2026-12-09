package ladysnake.mouthminigame.common.entity.pvp;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.item.MouthItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The three school papers the PvP mobs carry. Each paper has one arithmetic question;
 * the player can read it in the GUI and submit the answer. Correct answers make the
 * mob leave, wrong answers start the fight.
 */
public enum QuizPaper {
    BARNABEI("Barnabei", 441, "21^2 = X", "barnabei_paper"),
    PURUSHOTTAM("Purushottam", 66, "22 + 44 = X", "purshottam_paper"),
    FREDERICH("Frederich", 57, "35 + 22 = X", "frederich_paper");

    private final String displayName;
    private final int answer;
    private final String question;
    private final String textureName;

    QuizPaper(String displayName, int answer, String question, String textureName) {
        this.displayName = displayName;
        this.answer = answer;
        this.question = question;
        this.textureName = textureName;
    }

    public String displayName() {
        return this.displayName;
    }

    public int answer() {
        return this.answer;
    }

    public String question() {
        return this.question;
    }

    public ResourceLocation texture() {
        return MouthMinigameMod.id("textures/item/" + this.textureName + ".png");
    }

    public Item getItem() {
        return switch (this) {
            case BARNABEI -> MouthItems.BARNABEI_PAPER.get();
            case PURUSHOTTAM -> MouthItems.PURUSHOTTAM_PAPER.get();
            case FREDERICH -> MouthItems.FREDERICH_PAPER.get();
        };
    }

    public ItemStack createItem() {
        return new ItemStack(this.getItem());
    }

    /**
     * Accepts a plain answer, an equation with an {@code =}, or trailing text.
     * Non-numeric characters around the answer are ignored.
     */
    public boolean matches(String raw) {
        if (raw == null) {
            return false;
        }
        String value = raw.trim();
        int equals = value.lastIndexOf('=');
        if (equals >= 0) {
            value = value.substring(equals + 1);
        }
        value = value.replaceAll("[^0-9.-]", "");
        if (value.isEmpty()) {
            return false;
        }
        try {
            return Math.abs(Double.parseDouble(value) - this.answer) < 1.0E-6D;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }
}