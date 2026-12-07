package dev.visitorping;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.regex.PatternSyntaxException;

import static dev.visitorping.Appearance.Color.*;
import static dev.visitorping.Appearance.Option.*;

final class AppearanceScreen extends Screen {
    enum Tab {
        ALERT("Visitor Alerts", LluStyle.MINT), CHAT("Recent Visitors", LluStyle.AQUA),
        TOOLTIP("Pinned Items", LluStyle.LILAC), TRADE("Trade Checks", LluStyle.AQUA);

        final String title;
        final int accent;

        Tab(String title, int accent) {
            this.title = title;
            this.accent = accent;
        }
    }

    private static final String[] ALERT_LABELS = {"Duration (s)", "Sound volume", "Sound pitch"};
    private record Preset(String name, int rgb) {}
    private record Swatch(Appearance.Color role, Preset preset, Button button) {}

    private static final List<Preset> PALETTE = List.of(
        new Preset("White", 0xFFFFFF), new Preset("Gray", 0xAAAAAA), new Preset("Green", 0x55FF55),
        new Preset("Aqua", 0x55FFFF), new Preset("Blue", 0x5599FF), new Preset("Pink", 0xFF55FF),
        new Preset("Red", 0xFF5555), new Preset("Gold", 0xFFCB55), new Preset("Orange", 0xFFAA00),
        new Preset("Yellow", 0xFFFF55), new Preset("Mint", 0xA7F27A),
        new Preset("Sea glass", 0x76E8DF), new Preset("Honey", 0xFFCF73), new Preset("Lilac", 0xC1A5FF)
    );
    private static final List<Appearance.Color> ALERT_COLORS = List.of(TITLE, VISITOR, MULTIPLIER);
    private static final List<Appearance.Color> CHAT_COLORS = List.of(HEADER, CHAT_NAME, AGE, ACTION);
    private static final List<Appearance.Color> TRADE_COLORS =
        List.of(TRADE_CHECKED, TRADE_MATCH, TRADE_CHANGED, TRADE_UNVERIFIED);
    private final SettingsScreen parent;
    private final Appearance initial;
    private final EnumMap<Appearance.Color, Integer> colors = new EnumMap<>(Appearance.Color.class);
    private final EnumMap<Appearance.Option, Boolean> options = new EnumMap<>(Appearance.Option.class);
    private final List<Swatch> swatches = new ArrayList<>();
    private float scale;
    private final Tab tab;
    private final String[] alertValues;
    private String pattern;
    private String recentActions;
    private String error = "";
    private boolean alertEnabled;
    private boolean shownItems;
    private boolean stylePage;
    private TooltipAppearance tooltip;
    private TradeAppearance trade;
    private int left;
    private int top;
    private int panelWidth;
    private Appearance preview;

    AppearanceScreen(SettingsScreen parent, Settings settings, Tab tab) {
        super(Component.literal(tab.title));
        this.parent = parent;
        this.tab = tab;
        this.initial = settings.appearance();
        alertValues = new String[] {Float.toString(settings.duration()), Float.toString(settings.volume()),
            Float.toString(settings.pitch())};
        pattern = settings.pattern();
        alertEnabled = settings.enabled();
        shownItems = settings.shownItems();
        recentActions = settings.recentActions();
        colors.putAll(initial.colors());
        options.putAll(initial.options());
        scale = initial.scale();
        tooltip = initial.tooltip();
        trade = initial.trade();
        updatePreview();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(360, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 220) / 2);
        int third = (panelWidth - 8) / 3;
        swatches.clear();
        if (tab == Tab.ALERT || tab == Tab.TRADE) {
            int half = (panelWidth - 6) / 2;
            button("Settings", left, 15, half, () -> switchPage(false)).active = stylePage;
            button("Appearance", left + panelWidth - half, 15, half, () -> switchPage(true)).active = !stylePage;
        }

        switch (tab) {
            case ALERT -> {
                if (stylePage) alertAndChatControls();
                else alertControls();
            }
            case CHAT -> {
                button("Edit clickable commands", left, 15, panelWidth, () ->
                    minecraft.gui.setScreen(new RecentActionsScreen(this, recentActions)));
                alertAndChatControls();
            }
            case TOOLTIP -> tooltipControls();
            case TRADE -> {
                if (stylePage) tradeControls();
                else tradeDisplayControls();
            }
        }

        button("Save", left, 204, third, this::save);
        button(tab == Tab.CHAT ? "Reset appearance" : "Reset utility", left + (panelWidth - third) / 2, 204, third, this::resetTab);
        button("Cancel", left + panelWidth - third, 204, third, this::onClose);
    }

    private void alertControls() {
        button("Visitor alerts " + (alertEnabled ? "On" : "Off"), left, 42, panelWidth, () -> {
            alertEnabled = !alertEnabled;
            refresh();
        });
        for (int i = 0; i < alertValues.length; i++) {
            int index = i;
            field(ALERT_LABELS[i], left + 104, top + 67 + 23 * i, panelWidth - 104, 16, alertValues[i])
                .setResponder(value -> alertValues[index] = value);
        }
        field("Message regex", left, top + 159, panelWidth, Settings.PATTERN_LIMIT, pattern)
            .setResponder(value -> pattern = value);
    }

    private EditBox field(String label, int x, int y, int width, int limit, String value) {
        var field = new EditBox(font, x, y, width, 18, Component.literal(label));
        field.setMaxLength(limit);
        field.setValue(value);
        return addRenderableWidget(field);
    }

    private float number(int index) {
        try {
            return Float.parseFloat(alertValues[index].strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(ALERT_LABELS[index] + " must be a number.");
        }
    }

    void setRecentActions(String actions) {
        recentActions = actions;
    }

    private void save() {
        try {
            parent.apply(new Settings(alertEnabled, number(0), number(1), number(2), pattern.strip(),
                recentActions, preview, shownItems));
            onClose();
        } catch (PatternSyntaxException e) {
            error = "Invalid regex. " + e.getDescription();
            if (tab == Tab.ALERT) switchPage(false);
        } catch (IllegalArgumentException e) {
            error = e.getMessage();
            if (tab == Tab.ALERT) switchPage(false);
        } catch (IOException e) {
            error = "Could not save settings.";
        }
    }

    private void tradeControls() {
        int half = (panelWidth - 6) / 2;
        int right = left + panelWidth - half;
        for (int i = 0; i < TRADE_COLORS.size(); i++) {
            addSwatches(TRADE_COLORS.get(i), tradeRow(i));
        }
        toggle(TRADE_BOLD, 104, left, half);
        toggle(TRADE_BACKGROUND, 124, right, half);
        button(trade.position().label, left, 124, half, () -> {
            var positions = TradeAppearance.Position.values();
            trade = new TradeAppearance(positions[(trade.position().ordinal() + 1) % positions.length],
                trade.scalePercent(), trade.soundPercent());
            refresh();
        });
        button("Sound: " + (trade.soundPercent() == 0 ? "Off" : trade.soundPercent() + "%"), left, 144, half, () -> {
            int next = trade.soundPercent() == 100 ? 0 : (trade.soundPercent() / 25 + 1) * 25;
            trade = new TradeAppearance(trade.position(), trade.scalePercent(), next);
            refresh();
        });
        button("-", right, 144, 22, () -> changeTradeScale(-5)).active = trade.scalePercent() > 75;
        button("+", left + panelWidth - 22, 144, 22, () -> changeTradeScale(5)).active = trade.scalePercent() < 150;
    }

    private void tradeDisplayControls() {
        toggle(TRADE_ENABLED, 41, left, panelWidth);
        toggle(TRADE_AUTO_CHECK, 65, left, panelWidth);
        int half = (panelWidth - 6) / 2;
        toggle(TRADE_ITEM_LIST, 89, left, half);
        toggle(TRADE_SLOT_BADGES, 89, left + panelWidth - half, half);
        toggle(TRADE_VERIFICATION_DETAILS, 113, left, panelWidth);
    }

    private void switchPage(boolean appearance) {
        stylePage = appearance;
        rebuildWidgets();
    }

    private int tradeRow(int index) {
        return 37 + index * 16;
    }

    private void changeTradeScale(int amount) {
        trade = new TradeAppearance(trade.position(), Math.clamp(trade.scalePercent() + amount, 75, 150),
            trade.soundPercent());
        refresh();
    }

    private void alertAndChatControls() {
        int half = (panelWidth - 6) / 2;
        var roles = tab == Tab.CHAT ? CHAT_COLORS : ALERT_COLORS;
        for (int i = 0; i < roles.size(); i++) {
            addSwatches(roles.get(i), row(i));
        }
        if (tab == Tab.CHAT) {
            toggle(BOLD_HEADER, 117, left, half);
            toggle(BOLD_NAMES, 117, left + panelWidth - half, half);
            toggle(COMPACT, 140, left, panelWidth);
        } else {
            button("-", left + 105, 98, 22, () -> changeScale(-0.25f)).active = scale > 1;
            button("+", left + 163, 98, 22, () -> changeScale(0.25f)).active = scale < 6;
            toggle(BOLD_TITLE, 120, left, half);
            toggle(SHADOW, 120, left + panelWidth - half, half);
            toggle(SHOW_MULTIPLIER, 142, left, panelWidth);
        }

    }

    private void tooltipControls() {
        int half = (panelWidth - 6) / 2;
        int right = left + panelWidth - half;
        button("Pin shown item tooltips " + (shownItems ? "On" : "Off"), left, 17, panelWidth, () -> {
            shownItems = !shownItems;
            refresh();
        });
        button("Position: " + tooltip.corner().label, left, 41, panelWidth, () -> {
            var corners = TooltipAppearance.Corner.values();
            setTooltip(new TooltipAppearance(corners[(tooltip.corner().ordinal() + 1) % corners.length],
                tooltip.scalePercent(), tooltip.border(), tooltip.icon(), tooltip.autoHideSeconds(),
                tooltip.showInAuctionHouse()));
        });
        button("-", left + 75, 64, 22, () -> changeTooltipScale(-10)).active = tooltip.scalePercent() > 50;
        button("+", left + 138, 64, 22, () -> changeTooltipScale(10)).active = tooltip.scalePercent() < 150;
        button("Item icon " + (tooltip.icon() ? "On" : "Off"), right, 87, half,
            () -> setTooltip(new TooltipAppearance(tooltip.corner(), tooltip.scalePercent(), tooltip.border(),
                !tooltip.icon(), tooltip.autoHideSeconds(), tooltip.showInAuctionHouse())));
        int borderIndex = -1;
        for (int i = 0; i < PALETTE.size(); i++) {
            if (PALETTE.get(i).rgb() == tooltip.border()) {
                borderIndex = i;
                break;
            }
        }
        int nextBorder = borderIndex + 1;
        button("Border: " + (borderIndex < 0 ? "Off" : PALETTE.get(borderIndex).name()), left, 87, half,
            () -> setTooltip(new TooltipAppearance(tooltip.corner(), tooltip.scalePercent(),
                nextBorder < PALETTE.size() ? PALETTE.get(nextBorder).rgb() : -1,
                tooltip.icon(), tooltip.autoHideSeconds(), tooltip.showInAuctionHouse())));
        int seconds = tooltip.autoHideSeconds();
        button("Auto-hide: " + (seconds == 0 ? "Off" : seconds + "s"), left, 110, half, () -> {
            int next = seconds < 5 ? 5 : seconds < 10 ? 10 : seconds < 20 ? 20
                : seconds < 30 ? 30 : seconds < 60 ? 60 : 0;
            setTooltip(new TooltipAppearance(tooltip.corner(), tooltip.scalePercent(), tooltip.border(),
                tooltip.icon(), next, tooltip.showInAuctionHouse()));
        });
        button("Auction House: " + (tooltip.showInAuctionHouse() ? "On" : "Off"), right, 110, half,
            () -> setTooltip(new TooltipAppearance(tooltip.corner(), tooltip.scalePercent(), tooltip.border(),
                tooltip.icon(), tooltip.autoHideSeconds(), !tooltip.showInAuctionHouse())));
    }

    private void changeTooltipScale(int amount) {
        setTooltip(new TooltipAppearance(tooltip.corner(), Math.clamp(tooltip.scalePercent() + amount, 50, 150),
            tooltip.border(), tooltip.icon(), tooltip.autoHideSeconds(), tooltip.showInAuctionHouse()));
    }

    private void setTooltip(TooltipAppearance value) {
        tooltip = value;
        refresh();
    }

    private int row(int index) {
        return 41 + index * 18;
    }

    private Button button(String label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(label.equals("Save") ? LluStyle.label(label, LluStyle.MINT) : Component.literal(label), ignored -> action.run())
            .bounds(x, top + y, width, 18).build());
    }

    private void addSwatches(Appearance.Color role, int y) {
        List<Preset> choices = new ArrayList<>(PALETTE);
        int original = initial.color(role);
        if (choices.stream().noneMatch(preset -> preset.rgb() == original)) {
            choices.add(new Preset("Saved color", original));
        }
        int spacing = Math.max(3, Math.min(18, (panelWidth - 95) / choices.size()));
        int size = Math.min(15, spacing - 1);
        for (int i = 0; i < choices.size(); i++) {
            Preset preset = choices.get(i);
            Button swatch = Button.builder(Component.empty(), ignored -> {
                colors.put(role, preset.rgb());
                updatePreview();
            }).bounds(left + 95 + spacing * i, top + y, size, 15)
                .tooltip(Tooltip.create(Component.literal(preset.name())))
                .createNarration(ignored -> Component.literal(role.label + ", " + preset.name()
                    + (preview.color(role) == preset.rgb() ? ", selected" : "")))
                .build();
            swatches.add(new Swatch(role, preset, addRenderableWidget(swatch)));
        }
    }

    private void toggle(Appearance.Option option, int y, int x, int width) {
        button(option.label + (preview.enabled(option) ? " On" : " Off"), x, y, width, () -> {
            options.put(option, !preview.enabled(option));
            refresh();
        });
    }

    private void changeScale(float amount) {
        scale = Math.clamp(scale + amount, 1, 6);
        refresh();
    }

    private void resetTab() {
        if (tab == Tab.TOOLTIP) {
            shownItems = Settings.DEFAULT.shownItems();
            setTooltip(TooltipAppearance.DEFAULT);
            return;
        }
        if (tab == Tab.TRADE) {
            TRADE_COLORS.forEach(colors::remove);
            List.of(TRADE_ENABLED, TRADE_BOLD, TRADE_BACKGROUND, TRADE_ITEM_LIST,
                TRADE_SLOT_BADGES, TRADE_AUTO_CHECK, TRADE_VERIFICATION_DETAILS).forEach(options::remove);
            trade = TradeAppearance.DEFAULT;
            refresh();
            return;
        }
        (tab == Tab.CHAT ? CHAT_COLORS : ALERT_COLORS).forEach(colors::remove);
        if (tab == Tab.CHAT) {
            List.of(BOLD_HEADER, BOLD_NAMES, COMPACT).forEach(options::remove);
        } else {
            List.of(BOLD_TITLE, SHADOW, SHOW_MULTIPLIER).forEach(options::remove);
            scale = Appearance.DEFAULT.scale();
            alertValues[0] = Float.toString(Settings.DEFAULT.duration());
            alertValues[1] = Float.toString(Settings.DEFAULT.volume());
            alertValues[2] = Float.toString(Settings.DEFAULT.pitch());
            alertEnabled = Settings.DEFAULT.enabled();
            pattern = Settings.DEFAULT.pattern();
        }
        refresh();
    }

    private void refresh() {
        updatePreview();
        rebuildWidgets();
    }

    private void updatePreview() {
        preview = new Appearance(scale, colors, options, tooltip, trade);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        LluStyle.menu(graphics, left, top, panelWidth, 226);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, top, tab.accent);
        if (!error.isEmpty()) {
            graphics.text(font, font.plainSubstrByWidth(error, panelWidth), left, top + 191, 0xFFFF8494, true);
        }
        if (tab == Tab.ALERT || tab == Tab.TRADE) {
            int half = (panelWidth - 6) / 2;
            int tabX = stylePage ? left + panelWidth - half : left;
            graphics.fill(tabX + 3, top + 32, tabX + half - 3, top + 33, tab.accent);
            if (!stylePage) {
                if (tab == Tab.ALERT) {
                    for (int i = 0; i < ALERT_LABELS.length; i++) {
                        graphics.text(font, ALERT_LABELS[i], left, top + 72 + 23 * i, LluStyle.TEXT, false);
                    }
                    graphics.text(font, "Message regex (optional visitor group)", left, top + 145, LluStyle.MUTED, false);
                } else {
                    graphics.text(font, "Set trade shortcuts in Controls > Key Binds.", left, top + 141, LluStyle.MUTED, false);
                }
                return;
            }
        }
        if (tab == Tab.TOOLTIP) {
            graphics.text(font, "Scale", left, top + 69, 0xFFFFFFFF, true);
            graphics.text(font, tooltip.scalePercent() + "%", left + 100, top + 69, 0xFFFFFFFF, true);
            graphics.text(font, "Set the toggle in Controls → Key Binds.", left, top + 131, LluStyle.MUTED, true);
            graphics.fill(left, top + 144, left + panelWidth, top + 196, 0xD0101010);
            ShownItemPreview.drawExample(graphics, font, tooltip, left + 4, top + 146, panelWidth - 8, 48);
            return;
        }
        var roles = tab == Tab.TRADE ? TRADE_COLORS : tab == Tab.CHAT ? CHAT_COLORS : ALERT_COLORS;
        for (int i = 0; i < roles.size(); i++) {
            int y = tab == Tab.TRADE ? tradeRow(i) : row(i);
            graphics.text(font, roles.get(i).label, left, top + y + 4, 0xFFFFFFFF, true);
        }
        for (Swatch swatch : swatches) {
            Button button = swatch.button();
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            graphics.fill(x + 1, y + 2, x + w - 1, y + 13, 0xFF000000 | swatch.preset().rgb());
            if (preview.color(swatch.role()) == swatch.preset().rgb()) {
                graphics.outline(x, y, w, 15, 0xFFFFFFFF);
                graphics.outline(x + 1, y + 1, w - 2, 13, 0xFF202020);
            }
        }
        graphics.fill(left, top + (tab == Tab.TRADE ? 186 : 164), left + panelWidth, top + 197, 0xD0101010);
        if (tab == Tab.TRADE) {
            graphics.centeredText(font, Component.literal(trade.scalePercent() + "%"),
                left + panelWidth - (panelWidth - 6) / 4, top + 149, 0xFFFFFFFF);
            if (!preview.enabled(TRADE_ENABLED)) {
                graphics.centeredText(font, Component.literal("Trade comparison off"),
                    left + panelWidth / 2, top + 188, 0xFFAAAAAA);
            } else {
                float sampleScale = trade.scalePercent() / 100f;
                var pose = graphics.pose();
                pose.pushMatrix();
                pose.translate(left + 8, top + 187);
                pose.scale(sampleScale, sampleScale);
                int x = 0;
                for (var status : List.of(TradeComparison.Status.CHECKED, TradeComparison.Status.MATCH,
                    TradeComparison.Status.CHANGED)) {
                    var label = preview.text(status.label, status.color, preview.enabled(TRADE_BOLD));
                    int labelWidth = font.width(label);
                    if (preview.enabled(TRADE_BACKGROUND)) {
                        graphics.fill(x - 3, -3, x + labelWidth + 3, font.lineHeight + 3, 0xCF000000);
                    }
                    graphics.text(font, label, x, 0, 0xFFFFFFFF, true);
                    x += labelWidth + 12;
                }
                pose.popMatrix();
            }
        } else if (tab == Tab.CHAT) {
            graphics.text(font, preview.text("Recent visitors", HEADER, preview.enabled(BOLD_HEADER)),
                left + 6, top + 166, 0xFFFFFFFF, true);
            var sample = preview.text("ExampleVisitor", CHAT_NAME, preview.enabled(BOLD_NAMES))
                .append(preview.text("  12s ago", AGE, false));
            var actions = preview.text("[Profile]  [Visit]", ACTION, false);
            if (preview.enabled(COMPACT)) {
                sample.append("  ").append(actions);
            } else {
                graphics.text(font, actions, left + 12, top + 187, 0xFFFFFFFF, true);
            }
            graphics.text(font, sample, left + 6, top + 176, 0xFFFFFFFF, true);
        } else {
            graphics.text(font, "Title scale", left, top + 103, 0xFFFFFFFF, true);
            graphics.text(font, Float.toString(scale), left + 131, top + 103, 0xFFFFFFFF, true);
            graphics.enableScissor(left, top + 164, left + panelWidth, top + 197);
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(left + panelWidth / 2f, top + 177);
            pose.scale(0.45f, 0.45f);
            VisitorPing.drawAlert(graphics, font, preview, "ExampleVisitor, SkyGuest", "×2",
                0, 0, (panelWidth - 12) / 0.45f, 1);
            pose.popMatrix();
            graphics.disableScissor();
        }
    }
}
