package dev.visitorping;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static dev.visitorping.Appearance.Color.*;
import static dev.visitorping.Appearance.Option.*;

public final class TradeComparison {
    public static final TradeComparison INSTANCE = new TradeComparison();
    private static final Pattern TRADE_TITLE = Pattern.compile(
        "You\\h{5,}(?:\\[[^\\]\\r\\n]+\\]\\h*)?([A-Za-z0-9_]{1,16})\\h*");
    private static final Pattern SERVER_TRANSFER =
        Pattern.compile("Sending to server (?:mini|mega)[A-Za-z0-9]+(?:\\.\\.\\.|…)");
    static final long OFFER_STABILITY = TimeUnit.MILLISECONDS.toNanos(450);
    private KeyMapping markKey;
    private KeyMapping allKey;
    private Slot selected;
    private final Map<String, TradeOffer.CheckedItems> initialOffers = new HashMap<>();
    private final SlotSnapshot[] slotSnapshots = new SlotSnapshot[36];
    private final IslandVisit visit = new IslandVisit();
    private final TradeSoundCue soundCue = new TradeSoundCue();
    private Appearance appearance = Appearance.DEFAULT;
    private boolean onHypixel;
    private AbstractContainerMenu activeMenu;
    private String partner;
    private TradeOffer check;
    private String lastTradeScreen = "No trade window seen this connection.";

    private record SlotSnapshot(ItemStack stack, TradeOffer.OfferedItem offered, long since) {}

    private TradeComparison() {}

    void registerKeys() {
        markKey = registerKey("mark_trade_item");
        allKey = registerKey("check_all_trade_items");
    }

    private KeyMapping registerKey(String name) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.visitorping." + name, InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
    }

    public boolean keyPressed(AbstractContainerMenu menu, KeyEvent event) {
        return markKey != null && handleShortcut(menu, markKey.matches(event), allKey.matches(event));
    }

    public boolean mousePressed(AbstractContainerMenu menu, MouseButtonEvent event) {
        return markKey != null && handleShortcut(menu, markKey.matchesMouse(event), allKey.matchesMouse(event));
    }

    private boolean handleShortcut(AbstractContainerMenu menu, boolean mark, boolean all) {
        if ((!mark && !all) || menu != activeMenu || !check.recording()) {
            return false;
        }
        var current = currentOffer(menu);
        check.reconcile(current);
        if (mark) {
            if (selected != null) {
                var item = offered(selected);
                if (item != null) check.toggle(new TradeOffer.Hover(selected.index, item));
            }
        } else {
            current.forEach(check::mark);
        }
        saveChecks();
        return true;
    }

    private void saveChecks() {
        var saved = check.checked();
        if (saved.byUuid().isEmpty() && saved.withoutUuid().isEmpty()) initialOffers.remove(partner);
        else initialOffers.put(partner, saved);
    }

    enum Status {
        CHECKED("Checked", TRADE_CHECKED), MATCH("✓ Match", TRADE_MATCH),
        CHANGED("⚠ Changed", TRADE_CHANGED), DETAILS_MATCH("Details only", TRADE_UNVERIFIED),
        UNVERIFIED("Unverified", TRADE_UNVERIFIED), READY("Mark items to check", TRADE_UNVERIFIED),
        WAITING("Waiting for offer", TRADE_UNVERIFIED), CHECKING("Auto-checking offer", TRADE_UNVERIFIED);

        final String label;
        final Appearance.Color color;

        Status(String label, Appearance.Color color) {
            this.label = label;
            this.color = color;
        }
    }

    void setAppearance(Appearance appearance) {
        this.appearance = appearance;
        if (!appearance.enabled(TRADE_ENABLED)) {
            reset();
        }
    }

    void setOnHypixel(boolean onHypixel) {
        this.onHypixel = onHypixel;
        visit.reset();
        initialOffers.clear();
        lastTradeScreen = "No trade window seen this connection.";
        reset();
    }

    void noticeServerWarp(Component message) {
        if (onHypixel) {
            String text = TradeOffer.clean(message.getString(100));
            if (SERVER_TRANSFER.matcher(text).matches()) {
                initialOffers.clear();
                reset();
            }
            if (text.startsWith("Sending to server ") || text.equals("Warping you to your SkyBlock island...")) {
                visit.pollSoon();
            }
        }
    }

    public void close(AbstractContainerMenu menu) {
        if (activeMenu == menu) {
            reset();
        }
    }

    private void reset() {
        activeMenu = null;
        partner = null;
        check = null;
        selected = null;
        Arrays.fill(slotSnapshots, null);
        soundCue.reset();
    }

    void tickSounds(Minecraft client) {
        if (onHypixel && visit.tick(client)) {
            initialOffers.clear();
            reset();
        }
        if (activeMenu == null) {
            return;
        }
        var note = soundCue.poll(System.nanoTime());
        float volume = appearance.trade().soundPercent() / 100f;
        if (note == null || volume == 0) {
            return;
        }
        float pitch = switch (note) {
            case DING -> 1.45f;
            case BASS_FIRST -> 0.85f;
            case BASS_SECOND -> 0.7f;
            case BASS_THIRD -> 0.55f;
        };
        var sound = note == TradeSoundCue.Note.DING ? SoundEvents.NOTE_BLOCK_BELL : SoundEvents.NOTE_BLOCK_BASS;
        client.getSoundManager().play(SimpleSoundInstance.forUI(sound.value(), pitch, volume));
    }

    boolean forget(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (key.equals(partner)) {
            reset();
        }
        return initialOffers.remove(key) != null;
    }

    Component diagnostic() {
        return Component.literal("LLU trade check: " + (appearance.enabled(TRADE_ENABLED) ? "On" : "Off")
            + " · " + visit.location() + " · " + lastTradeScreen);
    }

    static String tradePartner(String title, int rows) {
        if (rows != 5) {
            return null;
        }
        var match = TRADE_TITLE.matcher(TradeOffer.clean(title));
        return match.matches() ? match.group(1) : null;
    }

    static String tradePartner(Component title, int rows) {
        String plain = TradeOffer.stripFormatting(title.getString());
        String visible = tradePartner(plain, rows);
        if (visible == null) return null;

        int start = plain.stripTrailing().length() - visible.length();
        int end = start + visible.length();
        int[] offset = {0};
        var names = new java.util.HashSet<String>();
        title.visit((style, text) -> {
            int from = offset[0];
            offset[0] += TradeOffer.stripFormatting(text).length();
            if (from < end && offset[0] > start
                && style.getHoverEvent() instanceof HoverEvent.ShowEntity hover
                && hover.entity().type == EntityTypes.PLAYER) {
                hover.entity().name.map(Component::getString)
                    .filter(name -> name.matches("[A-Za-z0-9_]{1,16}"))
                    .ifPresent(names::add);
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        if (names.size() > 1) return null;
        if (names.isEmpty()) return visible;
        String full = names.iterator().next();
        return full.regionMatches(true, 0, visible, 0, visible.length()) ? full : null;
    }

    static boolean isOfferSlot(int index) {
        return index >= 0 && index < 36 && index % 9 >= 5;
    }

    private TradeOffer.OfferedItem offered(Slot slot) {
        int index = slot.index;
        ItemStack stack = slot.getItem();
        SlotSnapshot snapshot = slotSnapshots[index];
        if (snapshot == null || !ItemStack.matches(snapshot.stack(), stack)) {
            snapshot = new SlotSnapshot(stack.copy(), TradeOffer.fromStack(stack), System.nanoTime());
            slotSnapshots[index] = snapshot;
        }
        return snapshot.offered();
    }

    public void render(GuiGraphicsExtractor graphics, Component title, AbstractContainerMenu menu,
                       Slot hovered, int mouseX, int mouseY, int left, int top, int menuWidth, int menuHeight) {
        if (!onHypixel || !appearance.enabled(TRADE_ENABLED) || !(menu instanceof ChestMenu chest)) {
            return;
        }
        String titleText = title.getString();
        String name = tradePartner(title, chest.getRowCount());
        if (name == null) {
            if (TradeOffer.clean(titleText).startsWith("You") && chest.getRowCount() == 5) {
                lastTradeScreen = "Unrecognized title: " + TradeOffer.clean(titleText);
            }
            return;
        }
        String key = name.toLowerCase(Locale.ROOT);
        if (activeMenu != menu || !key.equals(partner)) {
            reset();
            activeMenu = menu;
            partner = key;
            check = new TradeOffer(initialOffers.get(key));
        }

        selected = hoveredOfferSlot(menu, hovered, mouseX - left, mouseY - top);
        var current = currentOffer(menu);
        long now = System.nanoTime();
        boolean autoCheck = appearance.enabled(TRADE_AUTO_CHECK);
        if (check.recording()) {
            check.reconcile(current);
            if (autoCheck) autoCheckOffer(current, now);
        }
        var rows = check.rows(current);
        var result = check.status(rows);
        lastTradeScreen = "Trade with " + name + (check.recording() ? " (marking)" : " (comparing)");
        Status status = Status.WAITING;
        if (result != null) status = result.status();
        else if (check.recording()) {
            if (!autoCheck) status = Status.READY;
            else if (!current.isEmpty()) {
                status = hasPendingAutoCheck(current, now) ? Status.CHECKING : Status.READY;
            }
        }
        soundCue.observe(status, now);
        var message = statusMessage(status, result);
        var font = Minecraft.getInstance().font;
        float scale = Math.min(appearance.trade().scalePercent() / 100f,
            Math.max(1, graphics.guiWidth() - 12) / (float) (font.width(message) + 10));
        int width = (int) Math.ceil((font.width(message) + 10) * scale);
        int height = (int) Math.ceil((font.lineHeight + 6) * scale);
        int x = switch (appearance.trade().position()) {
            case OFFER -> left + 133 - width / 2;
            case TOP_LEFT -> 8;
            case TOP_RIGHT -> graphics.guiWidth() - width - 8;
        };
        int y = appearance.trade().position() == TradeAppearance.Position.OFFER ? Math.max(4, top - height - 3) : 8;
        x = Math.clamp(x, 0, Math.max(0, graphics.guiWidth() - width));
        graphics.nextStratum();
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        if (appearance.enabled(TRADE_BACKGROUND)) {
            graphics.fill(0, 0, font.width(message) + 10, font.lineHeight + 6, 0xCE121C29);
        }
        graphics.text(font, message, 5, 3, 0xFFFFFFFF, true);
        pose.popMatrix();
        if (appearance.enabled(TRADE_SLOT_BADGES)) drawBadges(graphics, menu, rows, left, top);
        if (appearance.enabled(TRADE_ITEM_LIST)) {
            drawList(graphics, rows, left, top, menuWidth, menuHeight, x, y, width, height);
        }
    }

    private List<TradeOffer.Hover> currentOffer(AbstractContainerMenu menu) {
        var current = new ArrayList<TradeOffer.Hover>(16);
        for (int index = 5; index < 36; index++) {
            if (isOfferSlot(index)) {
                var item = offered(menu.slots.get(index));
                if (item != null) current.add(new TradeOffer.Hover(index, item));
            }
        }
        return current;
    }

    private boolean hasPendingAutoCheck(List<TradeOffer.Hover> current, long now) {
        return current.stream().anyMatch(slot -> now - slotSnapshots[slot.slot()].since() < OFFER_STABILITY);
    }

    private void autoCheckOffer(List<TradeOffer.Hover> current, long now) {
        boolean changed = false;
        for (var slot : current) {
            if (now - slotSnapshots[slot.slot()].since() >= OFFER_STABILITY) {
                changed |= check.autoMark(slot);
            }
        }
        if (changed) saveChecks();
    }

    private void drawBadges(GuiGraphicsExtractor graphics, AbstractContainerMenu menu, List<TradeOffer.Row> rows,
                             int left, int top) {
        var font = Minecraft.getInstance().font;
        for (var row : rows) {
            if (row.slot() == null || row.status() == Status.READY) continue;
            var slot = menu.slots.get(row.slot().slot());
            String badge = switch (row.status()) {
                case CHECKED -> "+";
                case MATCH -> "\u2713";
                case CHANGED -> "\u00D7";
                default -> "?";
            };
            int right = left + slot.x + 16;
            int y = top + slot.y;
            int x = right - font.width(badge) - 1;
            graphics.fill(x - 1, y - 1, right, y + 9, 0xE0132131);
            graphics.fill(x - 1, y + 8, right, y + 9, appearance.argb(row.status().color));
            graphics.text(font, appearance.text(badge, row.status().color, false), x, y, 0xFFFFFFFF, false);
        }
    }

    private void drawList(GuiGraphicsExtractor graphics, List<TradeOffer.Row> rows,
                          int left, int top, int menuWidth, int menuHeight,
                          int bannerX, int bannerY, int bannerWidth, int bannerHeight) {
        int gap = 6;
        int right = left + menuWidth;
        int leftSpace = left - 2 * gap;
        int rightSpace = graphics.guiWidth() - right - 2 * gap;
        boolean onRight = rightSpace >= leftSpace;
        int roomWidth = Math.max(leftSpace, rightSpace);
        int belowY = top + menuHeight + gap;
        boolean below = roomWidth < 85 && graphics.guiHeight() - belowY >= 54;
        if (below) roomWidth = graphics.guiWidth() - 2 * gap;
        if (roomWidth < 36) return;

        var font = Minecraft.getInstance().font;
        var labels = new ArrayList<Component>();
        var heading = appearance.text("Current Trade", TRADE_CHECKED, appearance.enabled(TRADE_BOLD));
        int headingWidth = font.width(heading);
        if (appearance.enabled(TRADE_VERIFICATION_DETAILS) && selected != null) {
            rows.stream().filter(row -> row.slot() != null && row.slot().slot() == selected.index)
                .findFirst().ifPresent(row -> appendVerificationDetails(labels, row));
        }
        int headerRows = labels.size();
        rows.stream().sorted(Comparator
            .comparingInt((TradeOffer.Row row) -> row.status() == Status.CHANGED ? 0 : row.status() == Status.READY ? 2 : 1)
            .thenComparingInt(row -> row.slot() == null ? -1 : row.slot().slot()))
            .map(this::rowLabel).forEach(labels::add);

        int padding = 4;
        int lineHeight = font.lineHeight + 2;
        int naturalWidth = labels.stream().mapToInt(font::width).reduce(headingWidth, Math::max) + 2 * padding;
        float scale = appearance.trade().scalePercent() / 100f;
        int panelWidth;
        int x;
        int y;
        int capacity;
        List<List<FormattedCharSequence>> wrapped;
        int totalLines;
        while (true) {
            panelWidth = Math.min(naturalWidth, (int) (roomWidth / scale));
            int scaledWidth = (int) Math.ceil(panelWidth * scale);
            x = below ? (graphics.guiWidth() - scaledWidth) / 2
                : onRight ? right + gap : left - gap - scaledWidth;
            y = below ? belowY : Math.max(gap, top);
            if (x < bannerX + bannerWidth && x + scaledWidth > bannerX && y < bannerY + bannerHeight) {
                y = bannerY + bannerHeight + gap;
            }
            capacity = ((int) ((graphics.guiHeight() - y - gap) / scale) - 2 * padding) / lineHeight;
            int textWidth = panelWidth - 2 * padding;
            wrapped = labels.stream().map(label -> font.split(label, textWidth)).toList();
            totalLines = 1 + wrapped.stream().mapToInt(List::size).sum();
            if (totalLines <= capacity || scale <= 0.75f) break;
            scale = Math.max(0.75f, Math.min(scale - 0.10f, scale * capacity / totalLines));
        }

        int shown = wrapped.size();
        if (totalLines > capacity) {
            // Keep each visible row intact and reserve a line for the number of omitted entries.
            while (shown > headerRows && totalLines >= capacity) {
                totalLines -= wrapped.get(--shown).size();
            }
            if (totalLines >= capacity) return;
        }
        boolean hasMore = shown < wrapped.size();
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        if (appearance.enabled(TRADE_BACKGROUND)) {
            graphics.fill(0, 0, panelWidth,
                (totalLines + (hasMore ? 1 : 0)) * lineHeight + 2 * padding, 0xDF121C29);
            graphics.fill(1, padding + lineHeight - 1, panelWidth - 1, padding + lineHeight, 0xFF34495D);
        }
        float headingScale = Math.min(1f, (panelWidth - 2 * padding) / (float) headingWidth);
        pose.pushMatrix();
        pose.translate(padding, padding + (font.lineHeight * (1 - headingScale)) / 2);
        pose.scale(headingScale, headingScale);
        graphics.text(font, heading, 0, 0, 0xFFFFFFFF, true);
        pose.popMatrix();

        int lineY = padding + lineHeight;
        for (int index = 0; index < shown; index++) {
            for (var line : wrapped.get(index)) {
                graphics.text(font, line, padding, lineY, 0xFFFFFFFF, true);
                lineY += lineHeight;
            }
        }
        if (hasMore) {
            String more = "+ " + (wrapped.size() - shown) + " more";
            graphics.text(font, font.width(more) <= panelWidth - 2 * padding ? more : "\u2026",
                padding, lineY, 0xFFAAAAAA, true);
        }
        pose.popMatrix();
    }

    private void appendVerificationDetails(List<Component> labels, TradeOffer.Row row) {
        switch (row.status()) {
            case MATCH -> {
                labels.add(appearance.text("UUID: Same item", TRADE_MATCH, false));
                labels.add(appearance.text("Item data: Match", TRADE_MATCH, false));
            }
            case CHANGED -> {
                // A changed row with a live slot is paired by UUID. Missing items have no slot.
                labels.add(appearance.text("UUID: Same item", TRADE_MATCH, false));
                labels.add(appearance.text("Item data: Changed", TRADE_CHANGED, false));
            }
            case DETAILS_MATCH, UNVERIFIED -> {
                String uuid = row.slot().item().uuid() == null ? "UUID: Unavailable" : "UUID: No saved UUID";
                labels.add(appearance.text(uuid, TRADE_UNVERIFIED, false));
                labels.add(appearance.text("Item data: Details match", TRADE_UNVERIFIED, false));
            }
            case CHECKED -> {
                boolean hasUuid = row.slot().item().uuid() != null;
                labels.add(appearance.text(hasUuid ? "UUID: Recorded" : "UUID: Unavailable",
                    hasUuid ? TRADE_CHECKED : TRADE_UNVERIFIED, false));
                labels.add(appearance.text("Item data: Recorded", TRADE_CHECKED, false));
            }
            default -> {}
        }
    }

    private Component rowLabel(TradeOffer.Row row) {
        String prefix = row.slot() == null ? "Missing: " : switch (row.status()) {
            case MATCH -> "\u2713 ";
            case CHANGED -> "\u00D7 ";
            case CHECKED -> "+ ";
            case DETAILS_MATCH, UNVERIFIED -> "? ";
            default -> "- ";
        };
        return appearance.text(prefix + row.details().name(), row.status().color, false);
    }

    private Component statusMessage(Status status, TradeOffer.Result result) {
        boolean bold = appearance.enabled(TRADE_BOLD);
        if (result == null) {
            return appearance.text(status.label, status.color, bold);
        }
        if (result.checked() > 0) {
            if (result.changed() > 0) {
                String items = result.changed() == 1 ? "checked item" : "checked items";
                return appearance.text("\u26A0 " + result.changed() + " " + items + " changed or missing", TRADE_CHANGED, bold);
            }
            String count = result.checked() == 1 ? "1 item" : result.checked() + " items";
            return appearance.text("Checked · " + count, TRADE_CHECKED, bold);
        }
        var message = Component.empty();
        appendCount(message, result.matches(),
            result.matches() == 1 ? "\u2713 %d checked item matched" : "\u2713 %d checked items matched",
            TRADE_MATCH, bold);
        appendCount(message, result.changed(), "\u26A0 %d checked changed/missing", TRADE_CHANGED, bold);
        appendCount(message, result.detailsMatches(), "? %d details only", TRADE_UNVERIFIED, bold);
        appendCount(message, result.unverified(), "%d unverified", TRADE_UNVERIFIED, bold);
        return message;
    }

    private void appendCount(MutableComponent message, int count, String format, Appearance.Color color, boolean bold) {
        if (count > 0) {
            if (!message.getSiblings().isEmpty()) {
                message.append(Component.literal(" · "));
            }
            message.append(appearance.text(format.formatted(count), color, bold));
        }
    }

    static Slot hoveredOfferSlot(AbstractContainerMenu menu, Slot hovered, int mouseX, int mouseY) {
        if (hovered != null) {
            return isOfferSlot(hovered.index) ? hovered : null;
        }
        // Some screen integrations update the cursor tooltip without keeping the vanilla hovered slot.
        for (int index = 5; index < 36; index++) {
            if (isOfferSlot(index)) {
                Slot slot = menu.slots.get(index);
                if (slot.isActive() && mouseX >= slot.x && mouseX < slot.x + 16
                    && mouseY >= slot.y && mouseY < slot.y + 16) {
                    return slot;
                }
            }
        }
        return null;
    }
}
