package dev.visitorping;

import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.regex.Pattern;

final class IslandVisit {
    enum Location { OWN_ISLAND, ELSEWHERE, UNKNOWN }

    private static final Pattern FORMATTING = Pattern.compile("(?i)\u00A7[0-9A-FK-OR]");
    private static final Pattern LOCATION_ROW = Pattern.compile("^[^\\p{L}\\p{N}]*?[\uE067\u23E3]\\h*(\\S.*)$");
    private Location location = Location.UNKNOWN;
    private int ticksUntilRead;

    Location location() {
        return location;
    }

    void pollSoon() {
        ticksUntilRead = 0;
    }

    void reset() {
        location = Location.UNKNOWN;
        pollSoon();
    }

    boolean tick(Minecraft client) {
        if (ticksUntilRead > 0) {
            ticksUntilRead--;
            return false;
        }
        ticksUntilRead = 4;
        return observe(readSidebar(client));
    }

    boolean observe(Location next) {
        if (next == Location.UNKNOWN || location == next) {
            return false;
        }
        // If we first gain a reliable reading on the island, early trade checks are already from this visit.
        boolean resetChecks = next == Location.ELSEWHERE || location == Location.ELSEWHERE;
        location = next;
        return resetChecks;
    }

    static Location classify(String row) {
        String text = FORMATTING.matcher(row).replaceAll("").strip();
        if (text.equalsIgnoreCase("Your Island")) {
            return Location.OWN_ISLAND;
        }
        var match = LOCATION_ROW.matcher(text);
        if (!match.matches()) {
            return Location.UNKNOWN;
        }
        String location = match.group(1).strip();
        if (location.equalsIgnoreCase("Your Island")) {
            return Location.OWN_ISLAND;
        }
        return location.equalsIgnoreCase("None") ? Location.UNKNOWN : Location.ELSEWHERE;
    }

    private static Location readSidebar(Minecraft client) {
        if (client.level == null) {
            return Location.UNKNOWN;
        }
        String player = client.player == null ? null : client.player.getScoreboardName();
        return readSidebar(client.level.getScoreboard(), player);
    }

    static Location readSidebar(Scoreboard scoreboard, String player) {
        var team = player == null ? null : scoreboard.getPlayersTeam(player);
        if (team != null && team.getColor().isPresent()) {
            var teamSidebar = scoreboard.getDisplayObjective(team.getColor().orElseThrow().displaySlot());
            Location location = readObjective(scoreboard, teamSidebar);
            if (location != Location.UNKNOWN) {
                return location;
            }
        }
        return readObjective(scoreboard, scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR));
    }

    private static Location readObjective(Scoreboard scoreboard, Objective objective) {
        if (objective == null) {
            return Location.UNKNOWN;
        }
        Location found = Location.UNKNOWN;
        for (var score : scoreboard.listPlayerScores(objective)) {
            if (!score.isHidden()) {
                var line = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(score.owner()), score.ownerName());
                Location location = classify(line.getString());
                if (location == Location.OWN_ISLAND) {
                    return location;
                }
                if (location == Location.ELSEWHERE) {
                    found = location;
                }
            }
        }
        return found;
    }
}
