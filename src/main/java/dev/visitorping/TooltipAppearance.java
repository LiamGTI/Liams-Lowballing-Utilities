package dev.visitorping;

import java.util.Properties;

record TooltipAppearance(Corner corner, int scalePercent, int border, boolean icon, int autoHideSeconds,
                         boolean showInAuctionHouse) {
    enum Corner {
        TOP_RIGHT("Top right", true, false), TOP_LEFT("Top left", false, false),
        BOTTOM_RIGHT("Bottom right", true, true), BOTTOM_LEFT("Bottom left", false, true);

        final String label;
        final boolean right;
        final boolean bottom;

        Corner(String label, boolean right, boolean bottom) {
            this.label = label;
            this.right = right;
            this.bottom = bottom;
        }
    }

    static final TooltipAppearance DEFAULT = new TooltipAppearance(Corner.TOP_RIGHT, 100, -1, true, 0, true);

    static TooltipAppearance load(Properties config) {
        try {
            return new TooltipAppearance(
                Corner.valueOf(config.getProperty("appearance.tooltip.corner", DEFAULT.corner.name())),
                Math.clamp(Integer.parseInt(config.getProperty("appearance.tooltip.scale", "100")), 50, 150),
                Integer.parseInt(config.getProperty("appearance.tooltip.border", "-1")),
                Boolean.parseBoolean(config.getProperty("appearance.tooltip.icon", "true")),
                Math.clamp(Integer.parseInt(config.getProperty("appearance.tooltip.autoHide", "0")), 0, 60),
                Boolean.parseBoolean(config.getProperty("appearance.tooltip.showInAuctionHouse", "true"))
            );
        } catch (IllegalArgumentException e) {
            return DEFAULT;
        }
    }

    void save(Properties config) {
        config.setProperty("appearance.tooltip.corner", corner.name());
        config.setProperty("appearance.tooltip.scale", Integer.toString(scalePercent));
        config.setProperty("appearance.tooltip.border", Integer.toString(border));
        config.setProperty("appearance.tooltip.icon", Boolean.toString(icon));
        config.setProperty("appearance.tooltip.autoHide", Integer.toString(autoHideSeconds));
        config.setProperty("appearance.tooltip.showInAuctionHouse", Boolean.toString(showInAuctionHouse));
    }
}
