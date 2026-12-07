package dev.visitorping;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import static dev.visitorping.TradeComparison.Status.*;

final class TradeOffer {
    private static final Pattern FORMATTING = Pattern.compile("(?i)\u00A7[0-9A-FK-OR]");

    record Details(Item type, String name, int count, List<String> lore,
                   Map<DataComponentType<?>, Object> components) {
        Details {
            components = Map.copyOf(components);
        }
    }

    record OfferedItem(UUID uuid, Details details) {}

    record Hover(int slot, OfferedItem item) {}

    record CheckedItems(Map<UUID, Details> byUuid, List<Details> withoutUuid) {
        CheckedItems {
            byUuid = Map.copyOf(byUuid);
            withoutUuid = List.copyOf(withoutUuid);
        }
    }

    record Row(Hover slot, Details details, TradeComparison.Status status) {}

    record Result(int checked, int matches, int changed, int detailsMatches, int unverified) {
        TradeComparison.Status status() {
            if (changed > 0) return CHANGED;
            if (checked > 0) return CHECKED;
            if (unverified > 0) return UNVERIFIED;
            if (detailsMatches > 0) return DETAILS_MATCH;
            return MATCH;
        }
    }

    private final CheckedItems original;
    private final Map<UUID, Details> checkedByUuid = new LinkedHashMap<>();
    private final List<Hover> checkedWithoutUuid = new ArrayList<>();
    private final Set<UUID> excludedUuids = new HashSet<>();
    private final List<Hover> excludedWithoutUuid = new ArrayList<>();
    private boolean comparing;

    TradeOffer(CheckedItems original) {
        this.original = original;
    }

    boolean recording() {
        return original == null;
    }

    CheckedItems checked() {
        return new CheckedItems(checkedByUuid, checkedWithoutUuid.stream().map(slot -> slot.item().details()).toList());
    }

    // Treat indistinguishable UUID-less stacks as a count of matching details. Keep existing slot
    // assignments when possible, then give each saved occurrence at most one current slot.
    void reconcile(List<Hover> current) {
        if (!recording() || checkedWithoutUuid.isEmpty() && excludedWithoutUuid.isEmpty()) return;
        var available = new ArrayList<>(current.stream().filter(slot -> slot.item().uuid() == null).toList());
        reserveCurrentSlots(checkedWithoutUuid, available);
        reserveCurrentSlots(excludedWithoutUuid, available);
        reassignMovedItems(checkedWithoutUuid, available);
        reassignMovedItems(excludedWithoutUuid, available);
    }

    private static void reserveCurrentSlots(List<Hover> tracked, List<Hover> available) {
        for (int i = 0; i < tracked.size(); i++) {
            var slot = tracked.get(i);
            if (slot.slot() >= 0 && !available.remove(slot)) {
                tracked.set(i, new Hover(-1, slot.item()));
            }
        }
    }

    private static void reassignMovedItems(List<Hover> tracked, List<Hover> available) {
        for (int i = 0; i < tracked.size(); i++) {
            var slot = tracked.get(i);
            if (slot.slot() >= 0) continue;
            Hover replacement = take(available, slot.item()::equals);
            if (replacement != null) tracked.set(i, replacement);
        }
    }

    void mark(Hover slot) {
        UUID uuid = slot.item().uuid();
        if (uuid == null) {
            excludedWithoutUuid.remove(slot);
            if (!checkedWithoutUuid.contains(slot)) checkedWithoutUuid.add(slot);
        } else {
            excludedUuids.remove(uuid);
            checkedByUuid.putIfAbsent(uuid, slot.item().details());
        }
    }

    boolean autoMark(Hover slot) {
        UUID uuid = slot.item().uuid();
        if (uuid == null) {
            if (excludedWithoutUuid.contains(slot) || checkedWithoutUuid.contains(slot)) return false;
            return checkedWithoutUuid.add(slot);
        }
        return !excludedUuids.contains(uuid) && checkedByUuid.putIfAbsent(uuid, slot.item().details()) == null;
    }

    void toggle(Hover slot) {
        UUID uuid = slot.item().uuid();
        if (uuid != null && checkedByUuid.remove(uuid) != null) {
            excludedUuids.add(uuid);
        } else if (uuid == null && checkedWithoutUuid.remove(slot)) {
            excludedWithoutUuid.add(slot);
        } else {
            mark(slot);
        }
    }

    List<Row> rows(List<Hover> current) {
        if (!recording()) {
            comparing |= !current.isEmpty();
            return comparing ? compareRows(original, current) : List.of();
        }
        var rows = new ArrayList<Row>();
        for (var slot : current) {
            var item = slot.item();
            var saved = item.uuid() == null
                ? (checkedWithoutUuid.contains(slot) ? item.details() : null)
                : checkedByUuid.get(item.uuid());
            var status = saved == null ? READY : saved.equals(item.details()) ? CHECKED : CHANGED;
            rows.add(new Row(slot, item.details(), status));
        }
        checkedByUuid.forEach((uuid, details) -> {
            if (current.stream().noneMatch(slot -> uuid.equals(slot.item().uuid()))) {
                rows.add(new Row(null, details, CHANGED));
            }
        });
        for (var slot : checkedWithoutUuid) {
            if (slot.slot() < 0) rows.add(new Row(null, slot.item().details(), CHANGED));
        }
        return rows;
    }

    Result status(List<Row> rows) {
        if (recording()) {
            int count = checkedByUuid.size() + checkedWithoutUuid.size();
            int changed = (int) rows.stream().filter(row -> row.status() == CHANGED).count();
            return count == 0 ? null : new Result(count, 0, changed, 0, 0);
        }
        return comparing ? summarize(rows) : null;
    }

    static OfferedItem fromStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        var itemLore = stack.get(DataComponents.LORE);
        List<String> lore = itemLore == null ? List.of() : itemLore.lines().stream()
            .map(line -> clean(line.getString())).toList();
        if (lore.contains("Lump-sum amount")) {
            return null;
        }
        var components = new LinkedHashMap<DataComponentType<?>, Object>();
        for (var component : stack.getComponents()) {
            if (!component.type().equals(DataComponents.CUSTOM_DATA)) {
                components.put(component.type(), component.value());
            }
        }
        var data = stack.get(DataComponents.CUSTOM_DATA);
        UUID uuid = null;
        if (data != null) {
            CompoundTag tag = data.copyTag();
            var extra = tag.getCompound("ExtraAttributes");
            UUID rootUuid = parseUuid(tag.getStringOr("uuid", ""));
            UUID extraUuid = extra.map(value -> parseUuid(value.getStringOr("uuid", ""))).orElse(null);
            if (rootUuid == null || extraUuid == null || rootUuid.equals(extraUuid)) {
                uuid = rootUuid != null ? rootUuid : extraUuid;
                // Compare item details independently of where the server encodes its UUID.
                if (rootUuid != null) tag.remove("uuid");
                if (extraUuid != null) {
                    CompoundTag attributes = extra.orElseThrow();
                    attributes.remove("uuid");
                    if (attributes.isEmpty()) tag.remove("ExtraAttributes");
                }
            }
            if (!tag.isEmpty()) components.put(DataComponents.CUSTOM_DATA, tag);
        }
        var details = new Details(stack.getItem(), clean(stack.getHoverName().getString()), stack.getCount(),
            lore, components);
        return new OfferedItem(uuid, details);
    }

    static String clean(String text) {
        return stripFormatting(text).strip();
    }

    static String stripFormatting(String text) {
        return FORMATTING.matcher(text).replaceAll("");
    }

    private static UUID parseUuid(String value) {
        if (value.length() == 36) {
            try {
                UUID uuid = UUID.fromString(value);
                if (uuid.toString().equalsIgnoreCase(value)) return uuid;
            } catch (IllegalArgumentException ignored) {
                // Readable item details can still be compared.
            }
        }
        return null;
    }

    static Result compare(CheckedItems checked, List<OfferedItem> trade) {
        var slots = new ArrayList<Hover>();
        for (int i = 0; i < trade.size(); i++) slots.add(new Hover(i, trade.get(i)));
        return summarize(compareRows(checked, slots));
    }

    private static Result summarize(List<Row> rows) {
        int matches = 0;
        int changed = 0;
        int detailsMatches = 0;
        int unverified = 0;
        for (var row : rows) {
            switch (row.status()) {
                case MATCH -> matches++;
                case CHANGED -> changed++;
                case DETAILS_MATCH -> detailsMatches++;
                case UNVERIFIED -> unverified++;
                default -> {}
            }
        }
        return new Result(0, matches, changed, detailsMatches, unverified);
    }

    private static List<Row> compareRows(CheckedItems checked, List<Hover> trade) {
        var unmatched = new ArrayList<>(trade);
        var rows = new ArrayList<Row>();
        var missing = new ArrayList<Details>();
        checked.byUuid().forEach((uuid, details) -> {
            Hover slot = take(unmatched, item -> uuid.equals(item.uuid()) && details.equals(item.details()));
            if (slot != null) {
                rows.add(new Row(slot, details, MATCH));
            } else {
                slot = take(unmatched, item -> uuid.equals(item.uuid()));
                if (slot == null) missing.add(details);
                else rows.add(new Row(slot, slot.item().details(), CHANGED));
            }
        });
        for (var details : missing) {
            Hover slot = take(unmatched, item -> item.uuid() == null && details.equals(item.details()));
            rows.add(new Row(slot, details, slot == null ? CHANGED : UNVERIFIED));
        }
        for (var details : checked.withoutUuid()) {
            Hover slot = take(unmatched, item -> details.equals(item.details()));
            var state = slot == null ? CHANGED : DETAILS_MATCH;
            rows.add(new Row(slot, details, state));
        }
        for (var slot : unmatched) rows.add(new Row(slot, slot.item().details(), READY));
        return rows;
    }

    private static Hover take(List<Hover> items, Predicate<OfferedItem> predicate) {
        for (int i = 0; i < items.size(); i++) {
            if (predicate.test(items.get(i).item())) return items.remove(i);
        }
        return null;
    }
}
