package ladysnake.mouthminigame.client.castle;

import ladysnake.mouthminigame.common.castle.CastleCommand;
import ladysnake.mouthminigame.common.castle.CastleManagement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CastleScreen extends Screen {
    private static final String KEY = "gui.kingsrequiem.castle.";
    private static final String COMMAND_KEY = "command.kingsrequiem.castle.";
    private static final int GOLD = 0xFFF0C484;
    private static final int TEXT = 0xFFF0E8DC;
    private static final int MUTED = 0xFFB7A99E;
    private static final int BORDER = 0xFF51423B;
    private static final int PANEL = 0xFF211C21;
    private static final int VIEW_BG = 0xFF101A23;
    private static final double INITIAL_ANGLE = 2.67;
    private static final double INITIAL_TILT = 0.49;

    private enum Tab {
        RECRUIT("recruit"), TREASURY("treasury"), CUSTOMIZE("customize");

        final String key;

        Tab(String key) {
            this.key = key;
        }
    }

    private CastleManagement.View view;
    private Tab tab = Tab.RECRUIT;
    private EditBox amountBox;
    private String amount = "1";
    private Button deposit;
    private Button withdraw;
    private int pending;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int previewWidth;
    private int previewHeight;
    private int contentX;
    private int contentWidth;
    private double angle = INITIAL_ANGLE;
    private double tilt = INITIAL_TILT;
    private double zoom = 1;
    private boolean dragging;
    private boolean orbit = true;
    private Component feedback;

    private CastleScreen(CastleManagement.View view) {
        super(label("title"));
        this.view = view;
        feedback = view.feedback();
    }

    public static void receive(CastleManagement.View view) {
        Minecraft client = Minecraft.getInstance();
        if (view.open()) {
            client.setScreen(new CastleScreen(view));
        } else if (client.screen instanceof CastleScreen screen
            && view.throne().equals(screen.view.throne()) && view.dimension().equals(screen.view.dimension())) {
            screen.view = view;
            screen.feedback = view.feedback();
            screen.pending = 0;
            screen.rebuild();
        }
    }

    @Override
    protected void init() {
        panelWidth = Math.min(580, width - 16);
        panelHeight = Math.min(282, height - 14);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        previewWidth = panelWidth * 46 / 100 - 14;
        previewHeight = panelHeight - 72;
        contentX = left + previewWidth + 22;
        contentWidth = left + panelWidth - 9 - contentX;
        rebuild();
    }

    private void rebuild() {
        if (amountBox != null) amount = amountBox.getValue();
        clearWidgets();
        amountBox = null;
        deposit = null;
        withdraw = null;

        addButton(Component.literal("×"), left + panelWidth - 30, top + 9, 20, 18, false, null, this::onClose);
        int tabWidth = contentWidth / Tab.values().length;
        for (Tab option : Tab.values()) {
            int x = contentX + option.ordinal() * tabWidth;
            addButton(label(option.key), x, top + 39, tabWidth - 2, 18, tab == option, null, () -> {
                tab = option;
                rebuild();
            }).setTooltip(Tooltip.create(label(option.key)));
        }

        int previewBottom = top + 39 + previewHeight;
        addButton(label(orbit ? "pause" : "orbit"), left + 13, previewBottom - 22, 50, 16, false, null, () -> {
            orbit = !orbit;
            rebuild();
        });
        addButton(label("reset"), left + 67, previewBottom - 22, 49, 16, false, null, () -> {
            angle = INITIAL_ANGLE;
            tilt = INITIAL_TILT;
            zoom = 1;
        });

        switch (tab) {
            case RECRUIT -> addRecruitControls();
            case TREASURY -> addTreasuryControls();
            case CUSTOMIZE -> addCustomizationControls();
        }
    }

    private void addRecruitControls() {
        int rowHeight = recruitRowHeight();
        int y = top + 64;
        for (CastleCommand.Staff staff : CastleCommand.Staff.values()) {
            int buttonWidth = recruitButtonWidth();
            Button buy = addButton(label("hire", staff.cost), contentX + contentWidth - buttonWidth - 5,
                y + (rowHeight - 18) / 2, buttonWidth, 18, false, null, () -> request("buy", staff.key, 0));
            buy.active = canEdit() && view.balance() >= staff.cost;
            if (view.editable() && view.balance() < staff.cost) {
                buy.setTooltip(Tooltip.create(Component.translatable(COMMAND_KEY + "treasury_short")));
            }
            y += rowHeight + 4;
        }
    }

    private int recruitRowHeight() {
        return Math.min(44, Math.max(27, (panelHeight - 104) / 3));
    }

    private int recruitButtonWidth() {
        return Math.min(91, Math.max(55, contentWidth * 43 / 100));
    }

    private void addTreasuryControls() {
        int y = top + 106;
        amountBox = addRenderableWidget(new EditBox(font, contentX + 4, y, contentWidth - 8, 20, label("amount")));
        amountBox.setMaxLength(2);
        amountBox.setFilter(value -> value.matches("[0-9]{0,2}"));
        amountBox.setValue(amount);
        amountBox.setResponder(value -> updateTreasuryButtons());
        amountBox.setEditable(canEdit());
        int buttonWidth = (contentWidth - 11) / 2;
        deposit = addButton(Component.translatable(COMMAND_KEY + "deposit"), contentX + 4, y + 25,
            buttonWidth, 20, false, null, () -> request("deposit", "", transferAmount()));
        withdraw = addButton(Component.translatable(COMMAND_KEY + "withdraw"), contentX + 7 + buttonWidth,
            y + 25, buttonWidth, 20, false, null, () -> request("withdraw", "", transferAmount()));
        updateTreasuryButtons();
    }

    private void updateTreasuryButtons() {
        if (deposit == null || withdraw == null) return;
        int units = transferAmount();
        deposit.active = canEdit() && units >= 1 && units <= 64;
        withdraw.active = deposit.active && units <= view.balance();
    }

    private int transferAmount() {
        return amountBox.getValue().isEmpty() ? 0 : Integer.parseInt(amountBox.getValue());
    }

    private void addCustomizationControls() {
        int y = top + 78;
        int size = Math.min(22, Math.max(12, (contentWidth - 16) / 8));
        for (DyeColor color : DyeColor.values()) {
            int position = color.getId();
            Component name = Component.translatable("color.minecraft." + color.getName());
            Button swatch = addButton(name, contentX + 3 + position % 8 * size,
                y + position / 8 * (size + 2), size - 2, size, color.getName().equals(view.color()),
                color.getTextureDiffuseColor(), () -> request("color", color.getName(), 0));
            swatch.active = canEdit();
            swatch.setTooltip(Tooltip.create(name));
        }
        int policyY = y + (size + 2) * 2 + 23;
        String[] policies = {"open", "standard", "lockdown"};
        for (int i = 0; i < policies.length; i++) {
            String policy = policies[i];
            Component name = Component.translatable(COMMAND_KEY + "policy." + policy);
            Button choice = addButton(name, contentX + i * contentWidth / 3, policyY, contentWidth / 3 - 2,
                18, policy.equals(view.policy()), null, () -> request("security", policy, 0));
            choice.active = canEdit();
            choice.setTooltip(Tooltip.create(label("policy." + policy)));
        }
    }

    private Button addButton(Component text, int x, int y, int width, int height, boolean selected,
                             Integer swatch, Runnable click) {
        return addRenderableWidget(new CourtButton(x, y, width, height, text, selected, swatch, click));
    }

    private boolean canEdit() {
        return view.editable() && pending == 0;
    }

    private void request(String action, String option, int units) {
        if (!canEdit()) return;
        pending = 100;
        feedback = label("pending");
        PacketDistributor.sendToServer(new CastleManagement.Request(view.dimension(), view.throne(), action, option, units));
        rebuild();
    }

    @Override
    public void tick() {
        if (pending > 0 && --pending == 0) {
            feedback = label("timeout");
            rebuild();
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 0xE218151B, 0xF20B0E14);
        graphics.fill(left - 2, top - 2, left + panelWidth + 2, top + panelHeight + 2, 0x90000000);
        graphics.fillGradient(left, top, left + panelWidth, top + panelHeight, 0xFF2A2326, PANEL);
        graphics.renderOutline(left, top, panelWidth, panelHeight, BORDER);
        graphics.fill(left + 1, top + 1, left + panelWidth - 1, top + 2, 0xFFAA8053);
        graphics.drawString(font, title, left + 10, top + 9, GOLD, false);
        drawClipped(graphics, view.ruler().isEmpty() ? label("unavailable") : label("ruler", view.ruler()),
            left + 10, top + 22, panelWidth / 2 - 12, MUTED);
        Component balance = label("balance", view.balance());
        int balanceRight = left + panelWidth - 36;
        drawClipped(graphics, balance, Math.max(left + panelWidth / 2, balanceRight - font.width(balance)),
            top + 15, panelWidth / 2 - 36, GOLD);

        drawPreview(graphics);
        switch (tab) {
            case RECRUIT -> drawRecruits(graphics);
            case TREASURY -> drawTreasury(graphics);
            case CUSTOMIZE -> drawCustomization(graphics);
        }

        int footerY = top + panelHeight - 23;
        graphics.fill(left + 8, footerY, left + panelWidth - 8, footerY + 1, BORDER);
        Component status = !feedback.getString().isEmpty() ? feedback
            : view.editable() ? label("hint") : label("read_only");
        drawClipped(graphics, status, left + 10, footerY + 7, panelWidth - 20, MUTED);
    }

    private void drawPreview(GuiGraphics graphics) {
        int x = left + 8;
        int y = top + 39;
        graphics.fillGradient(x, y, x + previewWidth, y + previewHeight, VIEW_BG, 0xFF172932);
        graphics.renderOutline(x, y, previewWidth, previewHeight, 0xFF445158);
        graphics.drawString(font, label("preview"), x + 6, y + 7, TEXT, false);
        int previewTop = y + 19;
        int previewBottom = y + previewHeight - 24;
        graphics.enableScissor(x + 1, previewTop, x + previewWidth - 1, previewBottom);
        float scale = (float) (Math.min((previewWidth - 8) / 44.0, (previewBottom - previewTop) / 28.0) * zoom);
        DyeColor color = DyeColor.byName(view.color(), DyeColor.PURPLE);
        CastlePreview.draw(graphics, x + previewWidth / 2.0f, previewTop + (previewBottom - previewTop) * 0.67f,
            scale, angle, tilt, color.getTextureDiffuseColor());
        graphics.disableScissor();
    }

    private void drawRecruits(GuiGraphics graphics) {
        int y = top + 64;
        int rowHeight = recruitRowHeight();
        int textWidth = contentWidth - recruitButtonWidth() - 13;
        for (CastleCommand.Staff staff : CastleCommand.Staff.values()) {
            graphics.fillGradient(contentX, y, contentX + contentWidth, y + rowHeight, 0xFF372C2E, 0xFF2A2428);
            graphics.fill(contentX, y, contentX + 2, y + rowHeight, 0xFF84644E);
            drawClipped(graphics, label("staff." + staff.key), contentX + 6, y + rowHeight / 2 - 9, textWidth, TEXT);
            drawClipped(graphics, label("role." + staff.key), contentX + 6, y + rowHeight / 2 + 2, textWidth, MUTED);
            y += rowHeight + 4;
        }
    }

    private void drawTreasury(GuiGraphics graphics) {
        drawClipped(graphics, label("balance", view.balance()), contentX + 4, top + 69, contentWidth - 8, GOLD);
        drawClipped(graphics, label("amount"), contentX + 4, top + 94, contentWidth - 8, MUTED);
    }

    private void drawCustomization(GuiGraphics graphics) {
        Component color = Component.translatable("color.minecraft." + view.color());
        drawClipped(graphics, label("heraldry", color), contentX + 3, top + 64, contentWidth - 6, GOLD);
        int size = Math.min(22, Math.max(12, (contentWidth - 16) / 8));
        drawClipped(graphics, label("security"), contentX + 3, top + 78 + (size + 2) * 2 + 10,
            contentWidth - 6, GOLD);
    }

    private void drawClipped(GuiGraphics graphics, Component text, int x, int y, int area, int color) {
        graphics.drawString(font, font.width(text) <= area ? text.getVisualOrderText()
            : Component.literal(font.plainSubstrByWidth(text.getString(), Math.max(1, area - 6)) + "…")
                .getVisualOrderText(), x, y, color, false);
    }

    private boolean overPreview(double x, double y) {
        return x >= left + 8 && x < left + 8 + previewWidth && y >= top + 57 && y < top + 15 + previewHeight;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (button != 0 || !overPreview(x, y)) return false;
        dragging = true;
        orbit = false;
        rebuild();
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!dragging || button != 0) return super.mouseDragged(x, y, button, dx, dy);
        angle += dx * 0.017;
        tilt = Math.clamp(tilt + dy * 0.008, 0.15, 1.05);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!overPreview(x, y)) return super.mouseScrolled(x, y, horizontal, vertical);
        zoom = Math.clamp(zoom + vertical * 0.10, 0.65, 1.65);
        return true;
    }

    private long lastFrame = System.nanoTime();

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        if (orbit && !dragging) angle += Math.min((now - lastFrame) / 1_000_000_000.0, 0.1) * 0.28;
        lastFrame = now;
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private final class CourtButton extends Button {
        private final boolean selected;
        private final Integer swatch;

        CourtButton(int x, int y, int width, int height, Component title, boolean selected,
                    Integer swatch, Runnable click) {
            super(x, y, width, height, title, ignored -> click.run(), DEFAULT_NARRATION);
            this.selected = selected;
            this.swatch = swatch;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            int fill = selected ? 0xFF604734 : isHoveredOrFocused() && active ? 0xFF554036 : 0xFF372E31;
            int edge = selected || isHoveredOrFocused() ? GOLD : BORDER;
            graphics.fill(x, y, x + width, y + height, fill);
            graphics.renderOutline(x, y, width, height, edge);
            if (swatch != null) {
                graphics.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xFF000000 | swatch);
            } else {
                int textWidth = font.width(getMessage());
                float scale = Math.clamp((width - 6) / (float) Math.max(textWidth, 1), 0.72f, 1.0f);
                int textArea = (int) ((width - 6) / scale);
                graphics.pose().pushPose();
                graphics.pose().translate(x + (width - Math.min(textWidth, textArea) * scale) / 2,
                    y + (height - 8 * scale) / 2, 0);
                graphics.pose().scale(scale, scale, 1);
                drawClipped(graphics, getMessage(), 0, 0, textArea, active ? TEXT : 0xFF8F8480);
                graphics.pose().popPose();
            }
        }
    }
}
