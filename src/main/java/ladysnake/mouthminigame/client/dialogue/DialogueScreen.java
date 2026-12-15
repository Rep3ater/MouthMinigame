package ladysnake.mouthminigame.client.dialogue;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking.Choice;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking.FamilyOption;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking.View;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold.Action;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold.Activity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DialogueScreen extends Screen {
    private static final int INK = 0xF01C1823;
    private static final int EDGE = 0xFF574759;
    private static final int PAPER = 0xFFFFEEDC;
    private static final int MUTED = 0xFFC7B5BC;
    private static final int HOSTILE_TEXT = 0xFFFFB39E;
    private static final int HOSTILE_EDGE = 0xFFBE665B;
    private static final int HOSTILE_FILL = 0xF0442529;
    private static final ResourceLocation STONE = ResourceLocation.withDefaultNamespace("textures/block/stone.png");
    private static final int TONE_WIDTH = 88;
    private static final int TONE_ROW = 16;
    private static final int REPLY_GAP = 3;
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
    private boolean pickingOffer;
    private int offerPage;
    private int offerSlot = -1;
    private net.minecraft.world.item.ItemStack selectedOffer = net.minecraft.world.item.ItemStack.EMPTY;
    private final List<OfferIcon> offerIcons = new ArrayList<>();

    private record OfferIcon(int x, int y, net.minecraft.world.item.ItemStack stack, boolean selected) {}
    private Tone selectedTone;
    private boolean householdMenu;
    private boolean hangoutsMenu;
    private boolean confirmingSeparation;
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
        selectedTone = null;
        String template = view.reply().getString();
        lingoStart = template.indexOf('\u0001');
        lingoEnd = lingoStart + view.lingo().length();
        reply = template.replace("\u0001", view.lingo());
        visible = 0;
        pronunciationCursor = 0;
        beat = view.playerLine().getString().isEmpty() ? 0 : 7;
        waitingTicks = 0;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(336, width - 20);
        panelX = (width - panelWidth) / 2;
        lines.clear();
        offerIcons.clear();
        font.getSplitter().splitLines(reply, panelWidth - 24, Style.EMPTY, false,
            (style, start, end) -> lines.add(new Line(start, end)));
        String playerLine = view.playerLine().getString().isEmpty() ? "" : Component.translatable(
            DialogueProfile.KEY + "you", view.playerLine()).getString();
        playerLines = playerLine.isEmpty() ? List.of() : font.getSplitter()
            .splitLines(playerLine, panelWidth - 24, Style.EMPTY).stream().map(line -> line.getString()).toList();

        panelY = height - 39 - 11 * (lines.size() + playerLines.size()) - (playerLines.isEmpty() ? 0 : 4);
        if (selectedTone != null) {
            addReplyMenu();
            if (selectedTone != Tone.HOSTILE) addToneButton(Tone.HOSTILE, 6);
            return;
        }
        if (view.robbery()) {
            if (pickingOffer) {
                addOfferPicker();
                return;
            }
            int y = Math.max(6, (panelY - 3 * TONE_ROW - 6) / 2);
            int buttonWidth = Math.min(184, panelWidth);
            addRenderableWidget(new ToneButton(10, y, buttonWidth, Tone.FRIENDLY,
                Component.translatable(DialogueProfile.KEY + "robbery.button.comply"),
                () -> {
                    pickingOffer = true;
                    rebuildWidgets();
                }));
            addRenderableWidget(new ToneButton(10, y + TONE_ROW + 2, buttonWidth, Tone.QUESTION,
                Component.translatable(DialogueProfile.KEY + "robbery.button.talk_down"),
                () -> choose(DialogueNetworking.ROBBERY_TALK_DOWN)));
            addRenderableWidget(new ToneButton(10, y + (TONE_ROW + 2) * 2, buttonWidth, Tone.HOSTILE,
                Component.translatable(DialogueProfile.KEY + "robbery.button.resist"),
                () -> choose(DialogueNetworking.ROBBERY_RESIST)));
            return;
        }
        if (view.opening()) {
            int y = Math.max(6, (panelY - 2 * TONE_ROW) / 2);
            var greeting = new ToneButton(10, y, TONE_WIDTH, Tone.FRIENDLY,
                Component.translatable(DialogueProfile.KEY + "generated.opening.button"), () -> choose(DialogueNetworking.GREET));
            addRenderableWidget(greeting);
            addToneButton(Tone.HOSTILE, y + TONE_ROW);
            return;
        }
        if (view.asksRelationship()) {
            var choices = new ArrayList<Button.Builder>();
            choices.add(relationshipButton("relationship.friendship", () -> choose(DialogueNetworking.FRIENDSHIP_CHOICE)));
            if (view.npcMarried()) {
                choices.add(relationshipButton("generated.relationship.keep_talking", () -> choose(DialogueNetworking.KEEP_TALKING)));
            } else {
                choices.add(relationshipButton("relationship.romance", () -> choose(DialogueNetworking.ROMANCE_CHOICE)));
            }
            choices.add(relationshipButton("household.button.later", this::onClose));
            addRelationshipGrid(choices, panelY);
            addToneButton(Tone.HOSTILE, 6);
            return;
        }
        if (householdMenu && !view.relationship().isEmpty()) {
            addHouseholdMenu();
            addToneButton(Tone.HOSTILE, 6);
            return;
        }
        addToneMenu();
    }

    private void addToneMenu() {
        int count = view.options().size() / DialogueNetworking.REPLIES_PER_TONE;
        int sideY = Math.max(6, (panelY - count * TONE_ROW) / 2);
        int y = sideY;
        for (Tone tone : Tone.values()) {
            if (!view.offers(tone)) break;
            addToneButton(tone, y);
            y += TONE_ROW;
        }

        var actions = new ArrayList<Button.Builder>();
        if (view.canKiss()) {
            actions.add(favorButton("kiss", DialogueNetworking.KISS));
        }
        if (view.offeredGiftValue() > 0) {
            actions.add(favorButton("give_item", DialogueNetworking.GIVE_GIFT));
        }
        if (view.canReceiveGift()) {
            actions.add(favorButton("receive", DialogueNetworking.RECEIVE_GIFT));
        }
        if (!view.relationship().isEmpty()) {
            actions.add(relationshipButton("household.button.menu", () -> {
                householdMenu = true;
                rebuildWidgets();
            }));
        }
        int actionWidth = Math.min(132, (width - 30) / 2);
        for (int i = 0; i < actions.size(); i++) {
            Button button = actions.get(i).bounds(width - actionWidth - 10, sideY + i * 18, actionWidth, 16).build();
            button.active = waitingTicks == 0;
            addRenderableWidget(button);
        }
    }

    private void addToneButton(Tone tone, int y) {
        String key = switch (tone) {
            case HOSTILE -> DialogueProfile.KEY + "generated.roast.button";
            case NEUTRAL -> DialogueProfile.KEY + "generated.response.button";
            default -> tone.key();
        };
        addRenderableWidget(new ToneButton(10, y, TONE_WIDTH, tone, Component.translatable(key), () -> openTone(tone)));
    }

    private void openTone(Tone tone) {
        selectedTone = tone;
        rebuildWidgets();
    }

    private void addReplyMenu() {
        int first = selectedTone.ordinal() * DialogueNetworking.REPLIES_PER_TONE;
        int summaryWidth = Math.min(216, panelWidth);
        int x = (width - summaryWidth) / 2;
        int y = panelY - 6;
        var replies = new ArrayList<ReplyButton>();
        for (int i = first; i < first + DialogueNetworking.REPLIES_PER_TONE; i++) {
            var button = new ReplyButton(x, summaryWidth, i, view.options().get(i));
            replies.add(button);
            y -= button.getHeight() + REPLY_GAP;
        }

        int offset = Math.max(0, 25 - y);
        panelY += offset;
        y += offset;
        var back = Button.builder(CommonComponents.GUI_BACK, button -> openTone(null))
            .bounds(x, y - 21, TONE_WIDTH, 16).build();
        back.active = waitingTicks == 0;
        addRenderableWidget(back);
        for (ReplyButton button : replies) {
            button.setY(y);
            addRenderableWidget(button);
            y += button.getHeight() + REPLY_GAP;
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && selectedTone != null && waitingTicks == 0) {
            openTone(null);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    private void addHouseholdMenu() {
        var choices = new ArrayList<Button.Builder>();
        boolean canHangOut = view.score() >= DialogueProfile.RELATIONSHIP_BOND
            && (view.spouse() || !view.npcMarried() && view.relationship().equals("romance"));
        if (view.familyOption() == FamilyOption.CONFIRM) {
            choices.add(relationshipButton("family.button.confirm", () -> choose(DialogueNetworking.START_FAMILY)));
            choices.add(relationshipButton("family.button.later", () -> choose(DialogueNetworking.DEFER_FAMILY)));
            addRelationshipGrid(choices, panelY);
            return;
        }
        if (hangoutsMenu && canHangOut) {
            for (Activity activity : Activity.hangouts()) choices.add(activityButton(activity));
            choices.add(relationshipButton("activity.button.back", () -> {
                hangoutsMenu = false;
                rebuildWidgets();
            }));
            addRelationshipGrid(choices, panelY);
            return;
        }
        hangoutsMenu = false;
        if (confirmingSeparation && view.spouse()) {
            choices.add(relationshipButton("household.button.confirm", () -> {
                confirmingSeparation = false;
                choose(Action.SEPARATE.choice());
            }));
            choices.add(relationshipButton("household.button.cancel", () -> {
                confirmingSeparation = false;
                rebuildWidgets();
            }));
        } else {
            if (view.spouse()) {
                for (Action action : List.of(Action.SET_HOME, Action.RETURN_HOME, Action.FOLLOW, Action.STAY, Action.RESUME)) {
                    choices.add(actionButton(action));
                }
                choices.add(relationshipButton("household.button.separate", () -> {
                    confirmingSeparation = true;
                    rebuildWidgets();
                }));
            } else if (view.relationship().equals("romance")) {
                if (!view.npcMarried()) choices.add(actionButton(Action.PROPOSE));
                choices.add(actionButton(Action.FRIENDSHIP));
            } else if (!view.npcMarried()) {
                choices.add(actionButton(Action.COURT));
            }
            if (canHangOut) {
                for (Activity activity : Activity.forProfile(profile)) {
                    choices.add(activityButton(activity));
                }
                choices.add(relationshipButton("activity.button.hangouts", () -> {
                    hangoutsMenu = true;
                    rebuildWidgets();
                }));
            }
            if (view.familyOption() == FamilyOption.START) {
                choices.add(relationshipButton("family.button.discuss", () -> choose(DialogueNetworking.DISCUSS_FAMILY)));
            } else if (view.familyOption() == FamilyOption.CHECK_IN) {
                choices.add(relationshipButton("family.button.check_in", () -> choose(DialogueNetworking.CHECK_PREGNANCY)));
            }
            choices.add(relationshipButton("household.button.back", () -> {
                householdMenu = false;
                rebuildWidgets();
            }));
        }
        addRelationshipGrid(choices, panelY);
    }

    private Button.Builder actionButton(Action action) {
        return relationshipButton("household.button." + action.key(), () -> choose(action.choice()));
    }

    private Button.Builder activityButton(Activity activity) {
        return relationshipButton("activity.button." + activity.key(), () -> choose(activity.choice()));
    }

    private Button.Builder relationshipButton(String key, Runnable action) {
        return Button.builder(Component.translatable(DialogueProfile.KEY + key), button -> action.run());
    }

    private void addRelationshipGrid(List<Button.Builder> choices, int bottom) {
        int buttonWidth = Math.min(148, (panelWidth - 6) / 2);
        int rows = (choices.size() + 1) / 2;
        int y = Math.max(4, bottom - rows * 22 - 4);
        for (int i = 0; i < choices.size(); i++) {
            int x = i % 2 == 0 ? width / 2 - buttonWidth - 3 : width / 2 + 3;
            Button button = choices.get(i).bounds(x, y + (i / 2) * 22, buttonWidth, 20).build();
            button.active = waitingTicks == 0;
            addRenderableWidget(button);
        }
    }

    private Button.Builder favorButton(String label, int action, Object... args) {
        return Button.builder(Component.translatable(DialogueProfile.KEY + "favor.button." + label, args),
            button -> choose(action));
    }

    private void addOfferPicker() {
        if (minecraft == null || minecraft.player == null) return;
        var inventory = minecraft.player.getInventory();
        int columns = Math.max(1, Math.min(9, (panelWidth - 12) / 20));
        int rows = Math.max(1, Math.min(5, (panelY - 31) / 20));
        int pageSize = columns * rows;
        int pageCount = (inventory.getContainerSize() + pageSize - 1) / pageSize;
        offerPage = Math.min(offerPage, pageCount - 1);
        int x = (width - columns * 20) / 2;
        int y = Math.max(3, (panelY - rows * 20 - 26) / 2);
        for (int index = 0; index < pageSize; index++) {
            int slot = offerPage * pageSize + index;
            if (slot >= inventory.getContainerSize()) break;
            var stack = inventory.getItem(slot);
            int sx = x + index % columns * 20;
            int sy = y + index / columns * 20;
            var button = Button.builder(stack.getHoverName(), widget -> {
                offerSlot = slot;
                selectedOffer = inventory.getItem(slot).copyWithCount(1);
                rebuildWidgets();
            }).bounds(sx, sy, 20, 20).build();
            button.active = !stack.isEmpty();
            if (!stack.isEmpty()) {
                button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(stack.getHoverName()));
            }
            addWidget(button);
            offerIcons.add(new OfferIcon(sx, sy, stack.copy(), slot == offerSlot));
        }
        int footer = y + rows * 20 + 4;
        int confirmWidth = Math.min(108, panelWidth - 108);
        int controls = (width - (100 + confirmWidth)) / 2;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            offerPage--;
            rebuildWidgets();
        }).bounds(controls, footer, 20, 20).build()).active = offerPage > 0;
        addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            offerPage++;
            rebuildWidgets();
        }).bounds(controls + 22, footer, 20, 20).build()).active = offerPage + 1 < pageCount;
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> {
            pickingOffer = false;
            rebuildWidgets();
        }).bounds(controls + 44, footer, 48, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(DialogueProfile.KEY + "robbery.offer_confirm"), b -> {
            PacketDistributor.sendToServer(new Choice(view.token(), DialogueNetworking.ROBBERY_COMPLY,
                offerSlot, selectedOffer));
            minecraft.setScreen(null);
        }).bounds(controls + 94, footer, confirmWidth, 20).build()).active = !selectedOffer.isEmpty();
    }

    private void choose(int choice) {
        visible = reply.length();
        waitingTicks = 100;
        PacketDistributor.sendToServer(new Choice(view.token(), choice));
        if (view.robbery()) {
            if (minecraft != null) minecraft.setScreen(null);
            return;
        }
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
        int playerColor = view.playerLine().getStyle().getColor() == null ? MUTED : HOSTILE_TEXT;
        for (String line : playerLines) {
            graphics.drawString(font, line, panelX + 12, y, playerColor, false);
            y += 11;
        }
        if (!playerLines.isEmpty()) y += 4;
        for (Line line : lines) {
            drawReply(graphics, line.start(), Math.min(line.end(), visible), y);
            y += 11;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        for (OfferIcon icon : offerIcons) {
            graphics.fill(icon.x(), icon.y(), icon.x() + 20, icon.y() + 20, INK);
            graphics.renderOutline(icon.x(), icon.y(), 20, 20, icon.selected() ? PAPER : EDGE);
            graphics.renderItem(icon.stack(), icon.x() + 2, icon.y() + 2);
            graphics.renderItemDecorations(font, icon.stack(), icon.x() + 2, icon.y() + 2);
            if (!icon.stack().isEmpty() && mouseX >= icon.x() && mouseX < icon.x() + 20
                && mouseY >= icon.y() && mouseY < icon.y() + 20) {
                graphics.renderTooltip(font, icon.stack(), mouseX, mouseY);
            }
        }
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

    private final class ReplyButton extends Button {
        private final List<FormattedCharSequence> labelLines;
        private final boolean hostile;

        ReplyButton(int x, int width, int option, Component label) {
            super(x, 0, width, 16, label, button -> choose(option), DEFAULT_NARRATION);
            hostile = label.getStyle().getColor() != null;
            labelLines = font.split(Component.literal(label.getString()), width - 20);
            setHeight(Math.max(16, labelLines.size() * 10 + 6));
            active = waitingTicks == 0;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean highlighted = active && isHoveredOrFocused();
            int fill = hostile ? (highlighted ? 0xF0633338 : HOSTILE_FILL) : (highlighted ? 0xF03D3044 : INK);
            int edge = hostile ? (highlighted ? HOSTILE_TEXT : HOSTILE_EDGE) : (highlighted ? voice.color() : EDGE);
            graphics.fill(x, y, x + getWidth(), y + getHeight(), fill);
            graphics.renderOutline(x, y, getWidth(), getHeight(), edge);
            int labelY = y + (getHeight() - labelLines.size() * 10) / 2 + 1;
            for (FormattedCharSequence line : labelLines) {
                graphics.drawString(font, line, x + 12, labelY, active ? (hostile ? HOSTILE_TEXT : PAPER) : MUTED, false);
                labelY += 10;
            }
        }
    }

    private final class ToneButton extends Button {
        private final Glyph icon;
        private final boolean hostile;

        ToneButton(int x, int y, int width, Tone tone, Component label, Runnable action) {
            super(x, y, width, 14, label, button -> action.run(), DEFAULT_NARRATION);
            hostile = tone == Tone.HOSTILE;
            active = waitingTicks == 0;
            icon = switch (tone) {
                case HOSTILE -> new Glyph(HOSTILE_TEXT,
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
            int fill = hostile ? (highlighted ? 0x9B763139 : 0x9B54282D) : (highlighted ? 0x40000000 : 0x7B151517);
            graphics.fill(x, y, x + getWidth(), y + getHeight(), fill);
            graphics.renderOutline(x, y, getWidth(), getHeight(), highlighted ? icon.color() : (hostile ? HOSTILE_EDGE : 0xFF92908A));
            icon.draw(graphics, x + 5, y + 4);
            String label = font.plainSubstrByWidth(getMessage().getString(), getWidth() - 18);
            graphics.drawString(font, label, x + 16, y + 3, active ? (hostile ? HOSTILE_TEXT : PAPER) : MUTED);
        }
    }
}
