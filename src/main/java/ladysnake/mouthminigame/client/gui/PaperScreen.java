package ladysnake.mouthminigame.client.gui;

import ladysnake.mouthminigame.common.entity.pvp.QuizPaper;
import ladysnake.mouthminigame.common.network.PaperSubmitPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class PaperScreen extends Screen {
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 300;

    private final int mobId;
    private final QuizPaper paper;
    private EditBox answerBox;

    public PaperScreen(int mobId, QuizPaper paper) {
        super(Component.literal(paper.displayName() + "'s Paper"));
        this.mobId = mobId;
        this.paper = paper;
    }

    @Override
    protected void init() {
        this.clearWidgets();

        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;

        this.answerBox = new EditBox(
            this.font,
            left + 70,
            top + 258,
            160,
            20,
            Component.literal("Type the answer...")
        );
        this.answerBox.setMaxLength(32);
        this.addRenderableWidget(this.answerBox);

        this.addRenderableWidget(Button.builder(Component.literal("Submit"), button -> this.submit())
            .bounds(left + 70, top + 282, 80, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> this.onClose())
            .bounds(left + 150, top + 282, 80, 20)
            .build());

        this.answerBox.setFocused(true);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);

        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        graphics.fill(RenderType.GUI, left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xEE000000);
        graphics.renderOutline(left, top, PANEL_WIDTH, PANEL_HEIGHT, 0xFF666666);

        int paperWidth = 160;
        int paperHeight = 202;
        int paperX = left + (PANEL_WIDTH - paperWidth) / 2;
        int paperY = top + 36;
        graphics.blit(this.paper.texture(), paperX, paperY, 0.0F, 0.0F, paperWidth, paperHeight, 143, 180);

        graphics.drawString(this.font, "Answer the question:", left + 20, top + 242, 0xFFFFFF, false);
        String title = this.title.getString();
        graphics.drawString(this.font, title, this.width / 2 - this.font.width(title) / 2, top + 10, 0xFFFFFF, false);
    }

    private void submit() {
        String answer = this.answerBox.getValue().trim();
        if (answer.isEmpty()) {
            return;
        }
        PacketDistributor.sendToServer(new PaperSubmitPayload(this.mobId, answer));
        this.onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int x, int y) {
        if (keyCode == 257) {
            this.submit();
            return true;
        }
        return super.keyPressed(keyCode, x, y);
    }
}