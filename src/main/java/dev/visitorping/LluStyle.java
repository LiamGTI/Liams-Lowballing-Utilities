package dev.visitorping;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class LluStyle {
    static final int MINT = 0xFFA7F27A;
    static final int AQUA = 0xFF76E8DF;
    static final int LILAC = 0xFFC1A5FF;
    static final int TEXT = 0xFFF0F4FA;
    static final int MUTED = 0xFFB3C0D2;

    private LluStyle() {}

    static MutableComponent label(String text, int color) {
        return Component.literal(text).withColor(color & 0xFFFFFF);
    }

    static void menu(GuiGraphicsExtractor graphics, int left, int top, int width, int height) {
        int x = Math.max(2, left - 7);
        int y = Math.max(2, top - 4);
        int right = Math.min(graphics.guiWidth() - 2, left + width + 7);
        int bottom = Math.min(graphics.guiHeight() - 2, top + height);
        surface(graphics, x, y, right - x, bottom - y);
        graphics.fill(x + 1, top + 11, right - 1, top + 12, 0xFF334759);
    }

    static void surface(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.fillGradient(x, y, x + width, y + height, 0xF51C2C3C, 0xF50C1421);
        graphics.outline(x, y, width, height, 0xFF40566C);
    }
}
