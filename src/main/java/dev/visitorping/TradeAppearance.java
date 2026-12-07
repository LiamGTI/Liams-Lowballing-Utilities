package dev.visitorping;

import java.util.Properties;

record TradeAppearance(Position position, int scalePercent, int soundPercent) {
    enum Position {
        OFFER("Above their offer"), TOP_LEFT("Top left"), TOP_RIGHT("Top right");

        final String label;

        Position(String label) {
            this.label = label;
        }
    }

    static final TradeAppearance DEFAULT = new TradeAppearance(Position.OFFER, 100, 75);

    static TradeAppearance load(Properties config) {
        try {
            return new TradeAppearance(
                Position.valueOf(config.getProperty("appearance.trade.position", DEFAULT.position.name())),
                Math.clamp(Integer.parseInt(config.getProperty("appearance.trade.scale", "100")), 75, 150),
                Math.clamp(Integer.parseInt(config.getProperty("appearance.trade.sound", "75")), 0, 100)
            );
        } catch (IllegalArgumentException e) {
            return DEFAULT;
        }
    }

    void save(Properties config) {
        config.setProperty("appearance.trade.position", position.name());
        config.setProperty("appearance.trade.scale", Integer.toString(scalePercent));
        config.setProperty("appearance.trade.sound", Integer.toString(soundPercent));
    }
}
