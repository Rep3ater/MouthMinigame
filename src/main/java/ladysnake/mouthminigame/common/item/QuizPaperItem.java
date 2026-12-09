package ladysnake.mouthminigame.common.item;

import ladysnake.mouthminigame.common.entity.pvp.QuizPaper;
import net.minecraft.world.item.Item;

public class QuizPaperItem extends Item {
    private final QuizPaper paper;

    public QuizPaperItem(QuizPaper paper, Properties properties) {
        super(properties);
        this.paper = paper;
    }

    public QuizPaper getPaper() {
        return this.paper;
    }
}