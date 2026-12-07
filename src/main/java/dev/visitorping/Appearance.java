package dev.visitorping;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

record Appearance(float scale, Map<Color, Integer> colors, Map<Option, Boolean> options,
                  TooltipAppearance tooltip, TradeAppearance trade) {
    enum Color {
        TITLE("Title", 0xA7F27A), VISITOR("Visitor name", 0xFFFFFF), MULTIPLIER("Multiplier", 0xFFCF73),
        HEADER("Heading", 0xA7F27A), CHAT_NAME("Visitor name", 0xFFFFFF),
        AGE("Timestamp", 0xB3C0D2), ACTION("Action links", 0x76E8DF),
        TRADE_CHECKED("Checked", 0x76E8DF), TRADE_MATCH("Match", 0xA7F27A), TRADE_CHANGED("Changed", 0xFF7486),
        TRADE_UNVERIFIED("Unverified", 0xB3C0D2);

        final String label;
        final int initial;

        Color(String label, int initial) {
            this.label = label;
            this.initial = initial;
        }
    }

    enum Option {
        BOLD_TITLE("Bold title", true), SHADOW("Text shadow", true), SHOW_MULTIPLIER("Show multiplier", true),
        BOLD_HEADER("Bold heading", true), BOLD_NAMES("Bold visitor names", true),
        COMPACT("Actions on same line", false),
        TRADE_ENABLED("Trade comparison", true), TRADE_BOLD("Bold status", true),
        TRADE_BACKGROUND("Status background", true), TRADE_ITEM_LIST("Trade item list", true),
        TRADE_SLOT_BADGES("Slot badges", true),
        TRADE_AUTO_CHECK("Auto-check new offers", true),
        TRADE_VERIFICATION_DETAILS("Show verification details", false);

        final String label;
        final boolean initial;

        Option(String label, boolean initial) {
            this.label = label;
            this.initial = initial;
        }
    }

    static final Appearance DEFAULT = new Appearance(4, Map.of(), Map.of(), TooltipAppearance.DEFAULT,
        TradeAppearance.DEFAULT);

    Appearance {
        if (!Float.isFinite(scale) || scale < 1 || scale > 6) {
            throw new IllegalArgumentException("Title scale must be between 1 and 6.");
        }
        colors = Map.copyOf(colors);
        options = Map.copyOf(options);
    }

    int color(Color role) {
        return colors.getOrDefault(role, role.initial);
    }

    int argb(Color role) {
        return 0xFF000000 | color(role);
    }

    boolean enabled(Option option) {
        return options.getOrDefault(option, option.initial);
    }

    MutableComponent text(String text, Color role, boolean bold) {
        return Component.literal(text).withStyle(style -> style.withColor(color(role)).withBold(bold));
    }

    static Appearance load(Properties config) {
        var colors = new EnumMap<Color, Integer>(Color.class);
        for (Color role : Color.values()) {
            String value = config.getProperty("appearance.color." + role.name());
            if (role == Color.TITLE && value == null) {
                value = config.getProperty("color");
            }
            if (value != null && value.matches("#[A-Fa-f0-9]{6}")) {
                colors.put(role, Integer.parseInt(value.substring(1), 16));
            }
        }
        var options = new EnumMap<Option, Boolean>(Option.class);
        for (Option option : Option.values()) {
            String value = config.getProperty("appearance.option." + option.name());
            if (value != null) {
                options.put(option, Boolean.parseBoolean(value));
            }
        }
        return new Appearance(Float.parseFloat(config.getProperty("scale", "4")), colors, options,
            TooltipAppearance.load(config), TradeAppearance.load(config));
    }

    void save(Properties config) {
        config.setProperty("scale", Float.toString(scale));
        config.setProperty("color", "#%06X".formatted(color(Color.TITLE)));
        colors.forEach((role, rgb) -> config.setProperty("appearance.color." + role.name(), "#%06X".formatted(rgb)));
        options.forEach((option, enabled) -> config.setProperty("appearance.option." + option.name(), enabled.toString()));
        tooltip.save(config);
        trade.save(config);
    }
}
