package dev.visitorping;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import org.joml.Vector2i;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class ShownItemPreview {
    public static final ShownItemPreview INSTANCE = new ShownItemPreview();
    private static final Pattern FORMATTING = Pattern.compile("(?i)\u00A7[0-9A-FK-OR]");
    private static final Pattern AUCTION_MENU = Pattern.compile(
        "(?:Auction House|Auctions? Browser|(?:BIN )?Auction View|Manage Auctions|Your Bids|"
            + "Auction Search)(?:\\h+\\(\\d+/\\d+\\))?|Auctions:\\h+\\S.*",
        Pattern.CASE_INSENSITIVE
    );
    // A SkyBlock level tag can be followed by a rank or profile icon.
    private static final Pattern SHOW = Pattern.compile(
        "^\\h*(?:\\[[^\\]\\r\\n]{1,32}\\]\\h*(?:[^\\w\\s\\[\\]:]{1,8}\\h*)?)*"
            + "([A-Za-z0-9_]{1,16})\\h+is\\h+(?:holding|wearing)\\h+\\[([^\\]\\r\\n]{1,160})\\]",
        Pattern.CASE_INSENSITIVE
    );
    private static final int REMEMBERED_LINKS = 128;
    private static final int CLOSE_SIZE = 14;
    private final IdentityHashMap<HoverEvent, Link> links = new IdentityHashMap<>();
    private final ArrayDeque<HoverEvent> linkOrder = new ArrayDeque<>();
    private PinnedTooltip pinned;
    private TooltipAppearance appearance = TooltipAppearance.DEFAULT;
    private boolean hidden;
    private long visibleSince;
    private CloseButton closeButton;
    private HoverEvent lastHovered;

    private ShownItemPreview() {}

    private record PinnedTooltip(Font font, List<ClientTooltipComponent> contents, Identifier style,
                                 HoverEvent hover, ItemStack item) {}
    private record Area(int x, int y, int width, int height) {}
    private record CloseButton(int x, int y) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + CLOSE_SIZE && mouseY >= y && mouseY < y + CLOSE_SIZE;
        }
    }

    record Link(String sender, HoverEvent hover, String name) {}

    static Optional<Link> findLink(Component message, String plain) {
        var match = SHOW.matcher(plain);
        if (!match.find()) {
            return Optional.empty();
        }
        int start = match.start(2);
        int end = match.end(2);
        int[] offset = {0};
        return message.visit((style, text) -> {
            int from = offset[0];
            offset[0] += FORMATTING.matcher(text).replaceAll("").length();
            if (from < end && offset[0] > start) {
                HoverEvent hover = style.getHoverEvent();
                if (hover instanceof HoverEvent.ShowItem || hover instanceof HoverEvent.ShowText) {
                    return Optional.of(new Link(match.group(1), hover, match.group(2)));
                }
            }
            return Optional.empty();
        }, Style.EMPTY);
    }

    void receive(Component message, String plain) {
        findLink(message, plain).ifPresent(this::remember);
    }

    void test() {
        postTestLink("Example shown item", null, new HoverEvent.ShowItem(new ItemStackTemplate(Items.DIAMOND_SWORD)));
    }

    void testHead() {
        String name = "Harmony Rune III";
        postTestLink(name, name, new HoverEvent.ShowText(
            Component.literal("Harmony Rune III").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal("\nSample tooltip for testing the indexed head").withStyle(ChatFormatting.GRAY))
        ));
    }

    private void postTestLink(String label, String name, HoverEvent hover) {
        remember(new Link(null, hover, name));
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
            Component.literal("Hover over ")
                .append(Component.literal("[" + label + "]")
                    .withStyle(style -> style.withColor(ChatFormatting.GOLD).withHoverEvent(hover)))
                .append(", then close chat to test pinning.")
        );
    }

    private void remember(Link link) {
        if (links.put(link.hover(), link) == null) linkOrder.addLast(link.hover());
        if (linkOrder.size() > REMEMBERED_LINKS) links.remove(linkOrder.removeFirst());
    }

    public HoverEvent shownItemHover(Style style) {
        HoverEvent hover = style.getHoverEvent();
        return Minecraft.getInstance().gui.screen() instanceof ChatScreen && links.containsKey(hover) ? hover : null;
    }

    public void capture(Font font, List<ClientTooltipComponent> contents, Identifier style,
                        HoverEvent hover, ItemStack renderedItem) {
        if (contents.isEmpty()) {
            return;
        }
        boolean newItem = pinned == null || pinned.hover() != hover;
        boolean entering = lastHovered != hover;
        ItemStack item = pinned == null ? ItemStack.EMPTY : pinned.item();
        Link link = links.get(hover);
        String name = link == null ? null : link.name();
        if (newItem) {
            ItemStack source = renderedItem;
            if (source.isEmpty() && hover instanceof HoverEvent.ShowItem shown) {
                source = shown.item().create();
            }
            item = name == null ? source.copy()
                : SkyBlockItemIcons.resolve(Minecraft.getInstance().getResourceManager(), source.copy(), name);
        }
        lastHovered = hover;
        pinned = new PinnedTooltip(font, List.copyOf(contents), style, hover, item);
        if (newItem || entering) {
            hidden = false;
            visibleSince = System.nanoTime();
        }
    }

    public void endHover() {
        lastHovered = null;
    }

    Component inspect() {
        if (pinned == null) {
            return Component.literal("LLU: Hover over a shown item first.");
        }
        String hoverType = pinned.hover() instanceof HoverEvent.ShowItem ? "Item-stack hover" : "Text hover";
        var profile = pinned.item().get(DataComponents.PROFILE);
        if (profile != null && pinned.item().is(Items.PLAYER_HEAD)) {
            String source = "VisitorPing".equals(profile.partialProfile().name()) ? "NEU index" : "shown item";
            return Component.literal("LLU: " + hoverType + " — using a 3D head profile from the " + source + ".");
        }
        Identifier model = pinned.item().get(DataComponents.ITEM_MODEL);
        String result = pinned.item().isEmpty() ? "no matching item model"
            : model == null ? "item stack present with no model ID" : "icon model " + model;
        return Component.literal("LLU: " + hoverType + " — " + result + ".");
    }

    void setAppearance(TooltipAppearance appearance) {
        this.appearance = appearance;
    }

    private boolean isVisible() {
        int timeout = appearance.autoHideSeconds();
        return pinned != null && !hidden
            && (timeout == 0 || System.nanoTime() - visibleSince < TimeUnit.SECONDS.toNanos(timeout));
    }

    void toggle() {
        if (pinned != null) {
            hidden = isVisible();
            if (!hidden) {
                visibleSince = System.nanoTime();
            }
        }
    }

    void clear() {
        pinned = null;
        closeButton = null;
        endHover();
    }

    void reset() {
        clear();
        links.clear();
        linkOrder.clear();
    }

    void render(GuiGraphicsExtractor graphics) {
        if (!isVisible() || Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        draw(graphics, pinned, appearance, new Area(10, 10, graphics.guiWidth() - 20,
            graphics.guiHeight() - 45), false);
    }

    public void renderInAuction(GuiGraphicsExtractor graphics, Component title, int menuLeft, int menuWidth) {
        if (!appearance.showInAuctionHouse() || !isVisible() || !isAuctionMenu(title.getString())) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight() - 20;
        int menuRight = menuLeft + menuWidth;
        Area leftSide = new Area(10, 10, menuLeft - 18, height);
        Area rightSide = new Area(menuRight + 8, 10, width - menuRight - 18, height);
        Area preferred = appearance.corner().right ? rightSide : leftSide;
        Area other = appearance.corner().right ? leftSide : rightSide;
        Area target = preferred.width() >= 120 ? preferred
            : other.width() >= 120 ? other : new Area(10, 10, width - 20, height);
        graphics.nextStratum();
        draw(graphics, pinned, appearance, target, false);
    }

    static boolean isAuctionMenu(String title) {
        return AUCTION_MENU.matcher(FORMATTING.matcher(title).replaceAll("").strip()).matches();
    }

    public void renderInChat(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        closeButton = null;
        if (!isVisible()) {
            return;
        }
        graphics.nextStratum();
        closeButton = draw(graphics, pinned, appearance, new Area(10, 10, graphics.guiWidth() - 20,
            graphics.guiHeight() - 56), true);
        if (closeButton != null) {
            int x = closeButton.x();
            int y = closeButton.y();
            boolean hovered = closeButton.contains(mouseX, mouseY);
            graphics.fill(x, y, x + CLOSE_SIZE, y + CLOSE_SIZE, hovered ? 0xEB743045 : 0xD0121C29);
            graphics.centeredText(pinned.font(), "×", x + CLOSE_SIZE / 2, y + 3, hovered ? 0xFFFFA2AC : LluStyle.TEXT);
        }
    }

    public boolean closeAt(double mouseX, double mouseY) {
        if (!isVisible() || closeButton == null || !closeButton.contains(mouseX, mouseY)) {
            return false;
        }
        hidden = true;
        closeButton = null;
        return true;
    }

    static void drawExample(GuiGraphicsExtractor graphics, Font font, TooltipAppearance appearance,
                            int x, int y, int width, int height) {
        var title = Component.literal("Diamond Sword").withStyle(ChatFormatting.AQUA);
        var detail = Component.literal("Sample item tooltip").withStyle(ChatFormatting.GRAY);
        var example = new PinnedTooltip(font, List.of(
            ClientTooltipComponent.create(title.getVisualOrderText()),
            ClientTooltipComponent.create(detail.getVisualOrderText())
        ), null, null, appearance.icon() ? new ItemStack(Items.DIAMOND_SWORD) : ItemStack.EMPTY);
        draw(graphics, example, appearance, new Area(x, y, width, height), false);
    }

    private static CloseButton draw(GuiGraphicsExtractor graphics, PinnedTooltip tooltip,
                                    TooltipAppearance appearance, Area area, boolean close) {
        int width = 0;
        int height = 2;
        for (var line : tooltip.contents()) {
            width = Math.max(width, line.getWidth(tooltip.font()));
            height += line.getHeight(tooltip.font());
        }
        int closeSpace = close ? CLOSE_SIZE + 2 : 0;
        if (area.width() < 32 || area.height() - closeSpace < 24) {
            return null;
        }
        boolean icon = appearance.icon() && !tooltip.item().isEmpty();
        int iconSpace = icon ? 24 : 0;
        int outerWidth = width + 22 + iconSpace;
        int outerHeight = Math.max(height + 22, icon ? 39 : 0);
        float scale = Math.min(appearance.scalePercent() / 100f,
            Math.min((float) area.width() / outerWidth, (float) (area.height() - closeSpace) / outerHeight));
        float left = area.x() + (appearance.corner().right ? area.width() - outerWidth * scale : 0);
        float top = area.y() + (appearance.corner().bottom
            ? area.height() - outerHeight * scale : closeSpace);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(left, top);
        pose.scale(scale, scale);
        if (appearance.border() >= 0) {
            graphics.outline(0, 0, outerWidth, outerHeight, 0xFF000000 | appearance.border());
        }
        graphics.tooltip(tooltip.font(), tooltip.contents(), 11 + iconSpace, 11,
            (guiWidth, guiHeight, x, y, tooltipWidth, tooltipHeight) -> new Vector2i(x, y),
            tooltip.style());
        if (icon) {
            graphics.nextStratum();
            graphics.fill(3, 8, 25, 30, 0xE0181426);
            graphics.outline(3, 8, 22, 22, 0xFF625878);
            graphics.item(tooltip.item(), 6, 11);
        }
        pose.popMatrix();
        return close ? new CloseButton((int) (left + outerWidth * scale) - CLOSE_SIZE,
            (int) top - closeSpace) : null;
    }
}
