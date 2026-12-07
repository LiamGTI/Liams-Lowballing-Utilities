package dev.visitorping;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

record RecentAction(String label, String template) {
    private static final String PLAYER = "{player}";
    private static final Pattern COMMAND = Pattern.compile("/[A-Za-z0-9_:-]+(?: +[^\\p{Cntrl}]*)?");

    static List<RecentAction> parse(String text) {
        if (text.isBlank()) {
            return List.of();
        }
        var actions = new ArrayList<RecentAction>();
        for (String entry : text.split("\\|", -1)) {
            String template = entry.strip();
            String label = null;
            if (!template.startsWith("/") && template.contains("=")) {
                int separator = template.indexOf('=');
                label = template.substring(0, separator).strip();
                template = template.substring(separator + 1).strip();
            }
            if (!COMMAND.matcher(template).matches() || !template.contains(PLAYER)) {
                throw new IllegalArgumentException("Use a command with {player}, such as /pv {player}.");
            }
            if (template.replace(PLAYER, "X".repeat(16)).length() > 256) {
                throw new IllegalArgumentException("A command must fit in 256 characters.");
            }
            if (label == null) {
                label = template.split(" ", 2)[0];
            }
            if (label.isBlank() || label.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Enter a name before =, or leave out the label.");
            }
            actions.add(new RecentAction(label, template));
        }
        return List.copyOf(actions);
    }

    String forPlayer(String username) {
        return template.replace(PLAYER, username);
    }
}
