package dev.visitorping;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

public final class TradeCaptureRegression {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        String seller = "Afraid_Of_Female";
        String padding = "You" + " ".repeat(87);
        Component fullTitle = Component.literal(padding + seller);
        require("Afraid_Of_".equals(TradeComparison.tradePartner(fullTitle.getString(100), 5)), "old reader truncates");
        require(seller.equals(TradeComparison.tradePartner(fullTitle, 5)), "full 16-character username survives");
        require(seller.equals(TradeComparison.tradePartner(Component.literal("You      [MVP+] " + seller), 5)),
            "ranked title preserves username");
        Component shortTitle = Component.literal(padding + "Afraid_Of_");
        String shortName = TradeComparison.tradePartner(shortTitle, 5);
        require("Afraid_Of_".equals(shortName), "a bare prefix stays unresolved to a full name");
        require(seller.equals(TradeComparison.tradePartner(Component.literal(padding)
            .append(entityName("Afraid_Of_", seller)), 5)), "player metadata attached to the name resolves truncation");
        require(TradeComparison.tradePartner(Component.literal(padding)
            .append(entityName("Afraid", seller)).append(entityName("_Of_", "Afraid_Of_Fish")), 5) == null,
            "conflicting player metadata is rejected");

        var text = new HoverEvent.ShowText(Component.literal("Gem\nVisible lore"));
        var textLink = link(seller, text);
        require(textLink.hover() == text && textLink.name().equals("Gem"), "text-only link stays pinnable");
        var rawItem = new HoverEvent.ShowItem(new ItemStackTemplate(Items.PAPER));
        require(link(seller, rawItem).hover() == rawItem, "raw item link stays pinnable");

        UUID id = UUID.randomUUID();
        var original = offer(id, 1);
        var changed = offer(id, 2);
        var initial = new TradeOffer(null);
        var slot = new TradeOffer.Hover(5, original);
        require(initial.autoMark(slot), "normal auto-check records an offered item");
        require(initial.status(initial.rows(List.of(slot))).status() == TradeComparison.Status.CHECKED,
            "first offer is recorded");
        var missing = initial.status(initial.rows(List.of()));
        require(missing.status() == TradeComparison.Status.CHANGED, "missing first-trade item warns");
        require(TradeOffer.compare(initial.checked(), List.of(original)).status() == TradeComparison.Status.MATCH,
            "same UUID and data match");
        require(TradeOffer.compare(initial.checked(), List.of(changed)).status() == TradeComparison.Status.CHANGED,
            "same UUID with different data warns");
        initial.toggle(slot);
        require(!initial.autoMark(new TradeOffer.Hover(6, original)), "deselection follows an item UUID");

        var noUuid = new TradeOffer(null);
        var unknown = offer(null, 1);
        noUuid.autoMark(new TradeOffer.Hover(5, unknown));
        var moved = new TradeOffer.Hover(6, unknown);
        noUuid.reconcile(List.of(moved));
        require(!noUuid.autoMark(moved) && noUuid.checked().withoutUuid().size() == 1,
            "moving a UUID-less item does not duplicate it");
        require(TradeOffer.compare(noUuid.checked(), List.of(unknown)).status() == TradeComparison.Status.DETAILS_MATCH,
            "UUID-less verification stays details only");
        var sound = new TradeSoundCue();
        sound.observe(missing.status(), 0);
        require(sound.poll(350_000_000) == TradeSoundCue.Note.BASS_FIRST, "first-trade change plays warning");
        System.out.println("Trade title, /show link, and trade verification regressions passed.");
    }

    private static TradeOffer.OfferedItem offer(UUID uuid, int damage) {
        return new TradeOffer.OfferedItem(uuid,
            new TradeOffer.Details(Items.PAPER, "Gem", 1, List.of("Visible lore"),
                java.util.Map.of(DataComponents.DAMAGE, damage)));
    }

    private static Component entityName(String visible, String full) {
        return Component.literal(visible).withStyle(style -> style.withHoverEvent(new HoverEvent.ShowEntity(
            new HoverEvent.EntityTooltipInfo(EntityTypes.PLAYER, UUID.randomUUID(), Component.literal(full)))));
    }

    private static ShownItemPreview.Link link(String seller, HoverEvent hover) {
        var message = Component.literal(seller + " is holding [")
            .append(Component.literal("Gem").withStyle(style -> style.withHoverEvent(hover))).append("]");
        return ShownItemPreview.findLink(message, message.getString()).orElseThrow();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
