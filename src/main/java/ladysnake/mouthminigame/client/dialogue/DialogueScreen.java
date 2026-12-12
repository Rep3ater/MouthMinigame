package ladysnake.mouthminigame.client.dialogue;

import java.util.ArrayList;
import java.util.List;

import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking.Choice;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking.View;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DialogueScreen extends Screen {
    private static final int INK = 0xF01C1823;
    private static final int EDGE = 0xFF574759;
    private static final int PAPER = 0xFFFFEEDC;
    private static final int MUTED = 0xFFC7B5BC;
    private static final ResourceLocation STONE = ResourceLocation.withDefaultNamespace("textures/block/stone.png");
    private static final int TONE_WIDTH = 88;
    private static final int ROW = 16;
    private static final int LINGO = 0xFFFF9F47;
    private static final Glyph HEART = new Glyph(0xFFF092A7,
        ".##.##.", "#######", "#######", ".#####.", "..###..", "...#...", ".......");

    private final Entity npc;
    private final DialogueProfile profile;
    private final DialogueVoice voice;
    private final List<Line> lines = new ArrayList<>();
    private View view;
    private String reply;
    private int visible;
    private int beat;
    private int waitingTicks;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int lingoStart;
    private int lingoEnd;
    private List<String> playerLines;

    private DialogueScreen(Entity npc, DialogueProfile profile, View view) {
        super(npc.getName());
        this.npc = npc;
        this.profile = profile;
        voice = DialogueVoice.valueOf(profile.name());
        show(view);
    }

    public static void receive(View view) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;
        if (view.previousToken() != 0) {
            if (client.screen instanceof DialogueScreen screen && screen.view.token() == view.previousToken()) {
                screen.show(view);
                screen.rebuildWidgets();
            }
            return;
        }
        Entity npc = client.level.getEntity(view.entityId());
        DialogueProfile profile = DialogueProfile.of(npc);
        if (profile != null) client.setScreen(new DialogueScreen(npc, profile, view));
    }

    public static void hideHud(RenderGuiLayerEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof DialogueScreen
            && (event.getName().equals(VanillaGuiLayers.CROSSHAIR)
                || event.getName().equals(VanillaGuiLayers.HOTBAR))) {
            event.setCanceled(true);
        }
    }

    private void show(View view) {
        this.view = view;
        String template = view.lingo().isEmpty() ? Component.translatable(view.reply()).getString()
            : Component.translatable(view.reply(), "\u0001").getString();
        if (!view.aside().isEmpty()) template += " " + Component.translatable(view.aside()).getString();
        lingoStart = template.indexOf('\u0001');
        lingoEnd = lingoStart + view.lingo().length();
        reply = template.replace("\u0001", view.lingo());
        visible = 0;
        pronunciationCursor = 0;
        beat = view.playerLine().isEmpty() ? 0 : 7;
        waitingTicks = 0;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(336, width - 20);
        panelX = (width - panelWidth) / 2;
        lines.clear();
        font.getSplitter().splitLines(reply, panelWidth - 24, Style.EMPTY, false,
            (style, start, end) -> lines.add(new Line(start, end)));
        String playerLine = view.playerLine().isEmpty() ? "" : Component.translatable(
            DialogueProfile.KEY + "you", Component.translatable(view.playerLine())).getString();
        playerLines = playerLine.isEmpty() ? List.of() : font.getSplitter()
            .splitLines(playerLine, panelWidth - 24, Style.EMPTY).stream().map(line -> line.getString()).toList();

        panelY = height - 39 - 11 * (lines.size() + playerLines.size()) - (playerLines.isEmpty() ? 0 : 4);
        boolean toast = profile == DialogueProfile.BELETH && view.score() >= 8;
        int count = Tone.values().length - (toast ? 0 : 1);
        int sideY = Math.max(6, (panelY - count * ROW) / 2);
        for (int i = 0; i < count; i++) {
            var button = new ToneButton(10, sideY + i * ROW, TONE_WIDTH, Tone.values()[i]);
            button.active = waitingTicks == 0;
            addRenderableWidget(button);
        }
    }

    private void choose(Tone tone) {
        visible = reply.length();
        waitingTicks = 100;
        PacketDistributor.sendToServer(new Choice(view.token(), tone.ordinal()));
        for (var child : children()) {
            if (child instanceof Button button) button.active = false;
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Let the surrounding world and the speaker stay visible.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int right = panelX + panelWidth;
        int bottom = height - 8;
        graphics.fill(panelX + 2, panelY + 3, right + 2, bottom + 3, 0x59000000);
        graphics.fill(panelX, panelY, right, bottom, INK);
        graphics.renderOutline(panelX, panelY, panelWidth, bottom - panelY, EDGE);
        graphics.fill(panelX + 1, panelY + 1, panelX + 4, panelY + 20, voice.color());
        graphics.fill(panelX + 8, panelY + 20, right - 8, panelY + 21, EDGE);

        Component standing = Component.translatable(DialogueProfile.KEY + "standing."
            + DialogueProfile.standing(view.score()), view.score());
        int standingX = right - 10 - font.width(standing);
        HEART.draw(graphics, standingX - 11, panelY + 7);
        graphics.drawString(font, standing, standingX, panelY + 7, MUTED, false);
        String name = font.plainSubstrByWidth(title.getString(), Math.max(0, standingX - panelX - 27));
        graphics.drawString(font, name, panelX + 11, panelY + 7, voice.color(), false);

        int y = panelY + 27;
        for (String line : playerLines) {
            graphics.drawString(font, line, panelX + 12, y, MUTED, false);
            y += 11;
        }
        if (!playerLines.isEmpty()) y += 4;
        for (Line line : lines) {
            drawReply(graphics, line.start(), Math.min(line.end(), visible), y);
            y += 11;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawReply(GuiGraphics graphics, int start, int end, int y) {
        if (start >= end) return;
        int x = panelX + 12;
        if (lingoStart < 0 || lingoEnd <= start || lingoStart >= end) {
            graphics.drawString(font, reply.substring(start, end), x, y, PAPER, false);
            return;
        }
        int first = Math.max(start, lingoStart);
        int last = Math.min(end, lingoEnd);
        String before = reply.substring(start, first);
        String word = reply.substring(first, last);
        graphics.drawString(font, before, x, y, PAPER, false);
        x += font.width(before);
        graphics.drawString(font, word, x, y, LINGO, false);
        x += font.width(word);
        graphics.drawString(font, reply.substring(last, end), x, y, PAPER, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && visible < reply.length() && mouseX >= panelX
            && mouseX < panelX + panelWidth && mouseY >= panelY && mouseY < height - 8) {
            visible = reply.length();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void tick() {
        if (minecraft.player == null || !DialogueNetworking.canTalk(minecraft.player, npc)
            || (waitingTicks > 0 && --waitingTicks == 0)) {
            onClose();
            return;
        }
        if (visible >= reply.length() || beat-- > 0) return;
        if (visible >= lingoStart && visible < lingoEnd && lingoStart >= 0) {
            pronounceLingo();
            return;
        }
        int start = visible;
        for (int i = 0; i < voice.letters() && visible < reply.length(); i++) {
            if (visible == lingoStart) break;
            int codePoint = reply.codePointAt(visible);
            visible += Character.charCount(codePoint);
            if (",.!?…;:".indexOf(codePoint) != -1) break;
        }
        beat = voice.pause(reply, visible);
        voice.speak(minecraft.getSoundManager(), reply, start, visible);
    }

    private int pronunciationCursor;

    private void pronounceLingo() {
        String speech = view.pronunciation();
        int end = Math.min(speech.length(), pronunciationCursor + voice.letters());
        if (end < speech.length() && Character.isLowSurrogate(speech.charAt(end))) end++;
        if (end > pronunciationCursor) voice.speak(minecraft.getSoundManager(), speech, pronunciationCursor, end);
        visible = lingoStart + (lingoEnd - lingoStart) * end / Math.max(1, speech.length());
        if (end == speech.length()) visible = lingoEnd;
        if (visible < lingoEnd && Character.isLowSurrogate(reply.charAt(visible))) visible++;
        pronunciationCursor = end;
        beat = end == 0 ? 0 : voice.pause(speech, end);
    }

    @Override
    public void onClose() {
        if (minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(new Choice(view.token(), -1));
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Line(int start, int end) {}

    private record Glyph(int color, String... pixels) {
        void draw(GuiGraphics graphics, int x, int y) {
            for (int row = 0; row < pixels.length; row++) {
                for (int col = 0; col < pixels[row].length(); col++) {
                    if (pixels[row].charAt(col) == '#') {
                        graphics.fill(x + col, y + row, x + col + 1, y + row + 1, color);
                    }
                }
            }
        }
    }

    private final class ToneButton extends Button {
        private final Glyph icon;

        ToneButton(int x, int y, int width, Tone tone) {
            super(x, y, width, 14, Component.translatable(tone.key()), button -> choose(tone), DEFAULT_NARRATION);
            icon = switch (tone) {
                case HOSTILE -> new Glyph(0xFFFF9D88,
                    "...##..", "..##...", ".####..", "..###..", "..##...", ".##....", ".#.....");
                case NEUTRAL -> new Glyph(0xFF91D2E4,
                    ".#####.", "#.....#", "#.#.#.#", "#.....#", ".#####.", "..#....", ".#.....");
                case QUESTION -> new Glyph(0xFFEBC981,
                    "..###..", ".#...#.", "....#..", "...#...", "...#...", ".......", "...#...");
                case FRIENDLY -> HEART;
                case PRAISE -> new Glyph(0xFFF5D784,
                    "...#...", "...#...", "..###..", "#######", "..###..", "...#...", "...#...");
                case STORY -> new Glyph(0xFFAEC6F4,
                    "###.###", "#.###.#", "#..#..#", "#..#..#", "#..#..#", "###.###", ".......");
                case TOAST -> new Glyph(0xFFF1AE6E,
                    ".#####.", ".#...#.", ".#...#.", "..###..", "...#...", "...#...", "..###..");
            };
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean highlighted = active && isHoveredOrFocused();
            for (int offset = 0; offset < getWidth(); offset += 16) {
                graphics.blit(STONE, x + offset, y, 0F, 0F, Math.min(16, getWidth() - offset), getHeight(), 16, 16);
            }
            graphics.fill(x, y, x + getWidth(), y + getHeight(), highlighted ? 0x40000000 : 0x7B151517);
            graphics.renderOutline(x, y, getWidth(), getHeight(), highlighted ? icon.color() : 0xFF92908A);
            icon.draw(graphics, x + 5, y + 4);
            String label = font.plainSubstrByWidth(getMessage().getString(), getWidth() - 18);
            graphics.drawString(font, label, x + 16, y + 3, active ? PAPER : MUTED);
        }
    }
}
