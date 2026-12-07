package dev.visitorping;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.regex.Pattern;

record Settings(boolean enabled, float duration, float volume, float pitch, String pattern,
                String recentActions, Appearance appearance, boolean shownItems) {
    private static final String DEFAULT_PATTERN =
        "^(?:\\[SkyBlock\\]\\h*)?(?:\\[[^\\]\\r\\n]{1,32}\\]\\h*)*(?<visitor>[A-Za-z0-9_]{1,16})\\h+is visiting your island[!.]?$";
    static final Settings DEFAULT = new Settings(true, 5, 1, 1.25f, DEFAULT_PATTERN, "", Appearance.DEFAULT, true);
    static final int PATTERN_LIMIT = 256;
    static final int ACTIONS_LIMIT = 512;
    private static final Logger LOGGER = LoggerFactory.getLogger("VisitorPing");

    Settings {
        range("Duration", duration, 0.5f, 30);
        range("Volume", volume, 0, 1);
        range("Pitch", pitch, 0.5f, 2);
        if (pattern.isBlank() || pattern.length() > PATTERN_LIMIT) {
            throw new IllegalArgumentException("Enter a regex of 1 to 256 characters.");
        }
        Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
        if (recentActions.length() > ACTIONS_LIMIT) {
            throw new IllegalArgumentException("Keep recent commands within 512 characters.");
        }
        RecentAction.parse(recentActions);
    }

    private static void range(String label, float value, float min, float max) {
        if (!Float.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(label + " must be between " + min + " and " + max + ".");
        }
    }

    Settings toggled() {
        return new Settings(!enabled, duration, volume, pitch, pattern, recentActions, appearance, shownItems);
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("visitorping.properties");
    }

    static Settings load() {
        Path path = path();
        if (Files.notExists(path)) {
            return DEFAULT;
        }
        try (var reader = Files.newBufferedReader(path)) {
            Properties config = new Properties();
            config.load(reader);
            return new Settings(
                Boolean.parseBoolean(config.getProperty("enabled", "true")),
                Float.parseFloat(config.getProperty("duration", Float.toString(DEFAULT.duration))),
                Float.parseFloat(config.getProperty("volume", Float.toString(DEFAULT.volume))),
                Float.parseFloat(config.getProperty("pitch", Float.toString(DEFAULT.pitch))),
                config.getProperty("pattern", DEFAULT.pattern),
                config.getProperty("recentActions", DEFAULT.recentActions),
                Appearance.load(config),
                Boolean.parseBoolean(config.getProperty("shownItems", "true"))
            );
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Could not read VisitorPing settings. Using defaults.", e);
            return DEFAULT;
        }
    }

    void save() throws IOException {
        Properties config = new Properties();
        config.setProperty("enabled", Boolean.toString(enabled));
        config.setProperty("duration", Float.toString(duration));
        config.setProperty("volume", Float.toString(volume));
        config.setProperty("pitch", Float.toString(pitch));
        config.setProperty("pattern", pattern);
        config.setProperty("recentActions", recentActions);
        appearance.save(config);
        config.setProperty("shownItems", Boolean.toString(shownItems));
        Path target = path();
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), "visitorping-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temp)) {
                config.store(writer, "Liam's Lowballing Utilities settings");
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
