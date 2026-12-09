package ladysnake.mouthminigame.client.gui;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * Full-screen cutscene viewer. Plays the GIF frames converted to PNG for {@value #DURATION_TICKS}
 * client ticks, then closes. All input is consumed so the cutscene cannot be skipped.
 */
public class CutsceneScreen extends Screen {
    private static final int FRAME_COUNT = 3;
    private static final int FRAME_TICKS = 2; // 100 ms per GIF frame at 20 fps
    private static final int DURATION_TICKS = 80; // 4 seconds
    private static final int IMAGE_WIDTH = 355;
    private static final int IMAGE_HEIGHT = 261;

    private final Cutscene.Type type;
    private int frame;
    private int frameTimer;
    private int elapsed;

    public CutsceneScreen(Cutscene.Type type) {
        super(Component.literal(""));
        this.type = type;
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xFF000000);

        String folder = this.type.name().toLowerCase(Locale.ROOT);
        ResourceLocation texture = MouthMinigameMod.id(
            "textures/cutscene/" + folder + "/frame_" + this.frame + ".png");

        float scale = Math.min(this.width / (float) IMAGE_WIDTH, this.height / (float) IMAGE_HEIGHT);
        int width = Math.max(1, Math.round(IMAGE_WIDTH * scale));
        int height = Math.max(1, Math.round(IMAGE_HEIGHT * scale));
        int x = (this.width - width) / 2;
        int y = (this.height - height) / 2;

        graphics.blit(texture, x, y, 0.0F, 0.0F, width, height, IMAGE_WIDTH, IMAGE_HEIGHT);
    }

    @Override
    public void tick() {
        this.elapsed++;
        this.frameTimer++;
        if (this.frameTimer >= FRAME_TICKS) {
            this.frameTimer = 0;
            this.frame = (this.frame + 1) % FRAME_COUNT;
        }
        if (this.elapsed >= DURATION_TICKS) {
            this.minecraft.setScreen(null);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int x, int y) {
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return true;
    }
}