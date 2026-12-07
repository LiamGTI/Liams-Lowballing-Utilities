package dev.visitorping;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.Arrays;
import java.util.List;

final class GuideScreen extends Screen {
    private record Section(AppearanceScreen.Tab utility, String... bullets) {}

    private static final Section[] SECTIONS = {
        new Section(AppearanceScreen.Tab.ALERT,
            "Get a title and sound when someone visits your island.",
            "The multiplier counts visitors grouped into the same alert."),
        new Section(AppearanceScreen.Tab.CHAT,
            "Run /llu recent to see who visited.",
            "Use Edit clickable commands to add actions. Put {player} where the visitor's name should go."),
        new Section(AppearanceScreen.Tab.TOOLTIP,
            "Hover over a /show item in chat to keep its tooltip on screen.",
            "Click X in chat to hide it. Hover over the link again to bring it back.",
            "Enable Auction House to compare listings side by side with the pin. Trade Checks use items selected in the trade window."),
        new Section(AppearanceScreen.Tab.TRADE,
            "Auto-check saves items from your first trade with a seller.",
            "Bind LLU: Toggle trade item check in Minecraft's Key Binds. Hover and press it to select or deselect an item.",
            "Only checked items are compared. Green means UUID verified, gray means details only, and red means changed or missing.",
            "Returning to the Hub clears saved checks.")
    };
    private static final int SECTION_HEIGHT = 24;
    private static final int BODY_PADDING = 5;
    private static final int BULLET_GAP = 3;

    private final SettingsScreen parent;
    private Section expanded;
    private List<List<FormattedCharSequence>> bullets = List.of();
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int bodyY;
    private int bodyHeight;
    private float bodyScale;

    GuideScreen(SettingsScreen parent) {
        super(Component.literal("LLU Guide"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(350, width - 20);
        left = (width - panelWidth) / 2;
        int baseHeight = 49 + SECTIONS.length * SECTION_HEIGHT;
        int maxBodyHeight = Math.max(10, height - baseHeight - 14);
        top = Math.max(5, (height - baseHeight - Math.min(75, maxBodyHeight)) / 2);

        bullets = expanded == null ? List.of() : Arrays.stream(expanded.bullets())
            .map(text -> font.split(Component.literal(text), panelWidth - 26)).toList();
        int fullBodyHeight = bullets.isEmpty() ? 0 : 2 * BODY_PADDING + bullets.stream()
            .mapToInt(lines -> lines.size() * font.lineHeight + BULLET_GAP).sum() - BULLET_GAP;
        bodyScale = fullBodyHeight == 0 ? 1f : Math.min(1f, maxBodyHeight / (float) fullBodyHeight);
        bodyHeight = (int) Math.ceil(fullBodyHeight * bodyScale);
        panelHeight = baseHeight + bodyHeight;
        top = Math.min(top, Math.max(5, height - panelHeight - 4));

        int y = top + 18;
        for (var section : SECTIONS) {
            boolean open = expanded == section;
            String label = (open ? "-  " : "+  ") + section.utility().title;
            addRenderableWidget(Button.builder(LluStyle.label(label, open ? section.utility().accent : LluStyle.TEXT),
                button -> toggle(section)).bounds(left, y, panelWidth, 20).build());
            y += SECTION_HEIGHT;
            if (open) {
                bodyY = y;
                y += bodyHeight;
            }
        }
        int doneWidth = Math.min(100, panelWidth);
        addRenderableWidget(Button.builder(LluStyle.label("Back to home", LluStyle.MINT), button -> onClose())
            .bounds((width - doneWidth) / 2, y + 3, doneWidth, 20).build());
    }

    private void toggle(Section section) {
        expanded = expanded == section ? null : section;
        rebuildWidgets();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        LluStyle.menu(graphics, left, top, panelWidth, panelHeight);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, top, LluStyle.LILAC);
        if (expanded == null) return;

        graphics.fill(left + 2, bodyY - 2, left + panelWidth - 2, bodyY + bodyHeight - 1, 0x80101C29);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(left + 9, bodyY);
        pose.scale(bodyScale, bodyScale);
        int y = BODY_PADDING;
        for (var bullet : bullets) {
            graphics.fill(0, y + 3, 2, y + 5, expanded.utility().accent);
            for (var line : bullet) {
                graphics.text(font, line, 8, y, LluStyle.TEXT, false);
                y += font.lineHeight;
            }
            y += BULLET_GAP;
        }
        pose.popMatrix();
    }
}
