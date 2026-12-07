package dev.visitorping;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;

final class SettingsScreen extends Screen {
    private final VisitorPing mod;
    private Settings settings;
    private int left;
    private int top;
    private int panelWidth;

    SettingsScreen(VisitorPing mod, Settings settings) {
        super(Component.literal("Liam's Lowballing Utilities"));
        this.mod = mod;
        this.settings = settings;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(360, width - 18);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 181) / 2);
        int column = (panelWidth - 8) / 2;
        addUtility(AppearanceScreen.Tab.ALERT, left, top + 24, column);
        addUtility(AppearanceScreen.Tab.CHAT, left + column + 8, top + 24, column);
        addUtility(AppearanceScreen.Tab.TOOLTIP, left, top + 85, column);
        addUtility(AppearanceScreen.Tab.TRADE, left + column + 8, top + 85, column);
        addRenderableWidget(Button.builder(LluStyle.label("Guide", LluStyle.LILAC), button ->
            minecraft.gui.setScreen(new GuideScreen(this)))
            .bounds(left, top + 147, column, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), button -> onClose())
            .bounds(left + column + 8, top + 147, column, 20).build());
    }

    private void addUtility(AppearanceScreen.Tab utility, int x, int y, int column) {
        addRenderableWidget(Button.builder(LluStyle.label(utility.title, utility.accent), button ->
            minecraft.gui.setScreen(new AppearanceScreen(this, settings, utility)))
            .bounds(x + 4, y + 4, column - 8, 20).build());
    }

    void apply(Settings next) throws IOException {
        mod.update(next);
        settings = next;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        LluStyle.menu(graphics, left, top, panelWidth, 179);
        int column = (panelWidth - 8) / 2;
        card(graphics, left, top + 24, column, "Island arrivals and sounds", settings.enabled() ? "On" : "Off");
        card(graphics, left + column + 8, top + 24, column, "Chat history and commands", "/llu recent");
        card(graphics, left, top + 85, column, "Keep /show tooltips visible", settings.shownItems() ? "On" : "Off");
        card(graphics, left + column + 8, top + 85, column, "Compare a seller's items",
            !settings.appearance().enabled(Appearance.Option.TRADE_ENABLED) ? "Off"
                : settings.appearance().enabled(Appearance.Option.TRADE_AUTO_CHECK) ? "Auto-check on" : "Manual selection");
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, top, LluStyle.TEXT);
    }

    private void card(GuiGraphicsExtractor graphics, int x, int y, int width, String description, String status) {
        LluStyle.surface(graphics, x, y, width, 53);
        graphics.text(font, font.plainSubstrByWidth(description, width - 12), x + 6, y + 28, LluStyle.TEXT, false);
        graphics.text(font, status, x + 6, y + 40, LluStyle.MUTED, false);
    }
}
