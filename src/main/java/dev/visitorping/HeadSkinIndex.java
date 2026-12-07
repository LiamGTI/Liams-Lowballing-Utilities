package dev.visitorping;

import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class HeadSkinIndex {
    private static final Pattern NAME_SEPARATOR = Pattern.compile("[^a-z0-9]+");
    private static final Pattern HASH = Pattern.compile("[a-f0-9]{32,64}");
    private static final Map<String, String> SKINS = load();

    private HeadSkinIndex() {}

    static String find(String displayName) {
        String name = normalize(displayName);
        String skin = SKINS.get(name);
        if (skin == null && name.startsWith("lvl_")) {
            skin = SKINS.get(name.replaceFirst("^lvl_[0-9]+_", ""));
        }
        return skin;
    }

    static String normalize(String displayName) {
        return NAME_SEPARATOR.matcher(displayName.toLowerCase(Locale.ROOT)).replaceAll("_")
            .replaceAll("^_|_$", "");
    }

    private static Map<String, String> load() {
        var skins = new LinkedHashMap<String, String>();
        try (var stream = HeadSkinIndex.class.getResourceAsStream("/assets/visitorping/head-skins.tsv")) {
            if (stream == null) {
                throw new IOException("Missing bundled head-skin index");
            }
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("#")) {
                        continue;
                    }
                    int tab = line.indexOf('\t');
                    if (tab > 0 && HASH.matcher(line.substring(tab + 1)).matches()) {
                        skins.put(line.substring(0, tab), line.substring(tab + 1));
                    }
                }
            }
        } catch (IOException e) {
            LoggerFactory.getLogger("VisitorPing").warn("Could not load the head-skin index", e);
        }
        return skins;
    }
}
