package dev.visitorping;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static dev.visitorping.Appearance.Color.*;
import static dev.visitorping.Appearance.Option.*;

public final class VisitorPing implements ClientModInitializer {
    private static final long DUPLICATE_WINDOW = TimeUnit.SECONDS.toNanos(5);
    private static final long SOUND_INTERVAL = TimeUnit.SECONDS.toNanos(2);
    private static final long PREVIEW_INTERVAL = TimeUnit.MILLISECONDS.toNanos(350);
    private static final List<String> PREVIEW_NAMES = List.of("ExampleVisitor", "SkyGuest", "IslandFriend");
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-OR]");
    private final LinkedHashMap<String, Long> recent = new LinkedHashMap<>();
    private final ArrayDeque<Visit> history = new ArrayDeque<>();
    private final ShownItemPreview shownItemPreview = ShownItemPreview.INSTANCE;
    private Settings settings;
    private Pattern matcher;
    private boolean onHypixel;
    private boolean openSettings;
    private Alert alert;
    private Long lastSound;
    private int nextPreview;
    private long previewAt;

    private record Visit(String name, long arrivedAt) {}

    private static final class Alert {
        private final HashSet<String> visitors = new HashSet<>();
        private final ArrayDeque<String> visibleNames = new ArrayDeque<>();
        private long expiresAt;
        private long updatedAt;
        private int hiddenNames;
        private String subtitle = "";
        private String multiplier = "";

        boolean add(String key, String name, long now, long duration) {
            if (!visitors.add(key)) {
                return false;
            }
            if (name != null) {
                visibleNames.addLast(name);
                if (visibleNames.size() > 3) {
                    visibleNames.removeFirst();
                    hiddenNames++;
                }
                subtitle = String.join(", ", visibleNames);
                if (hiddenNames > 0) {
                    subtitle += "  +" + hiddenNames + " more";
                }
            }
            multiplier = "\u00D7" + visitors.size();
            updatedAt = now;
            expiresAt = now + duration;
            return true;
        }
    }

    @Override
    public void onInitializeClient() {
        settings = Settings.load();
        matcher = Pattern.compile(settings.pattern(), Pattern.CASE_INSENSITIVE);
        shownItemPreview.setAppearance(settings.appearance().tooltip());
        TradeComparison.INSTANCE.setAppearance(settings.appearance());
        TradeComparison.INSTANCE.registerKeys();
        KeyMapping togglePinnedItem = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.visitorping.clear_shown_item", InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC
        ));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                TradeComparison.INSTANCE.noticeServerWarp(message);
            }
            receive(message);
        });
        ClientReceiveMessageEvents.GAME_CANCELED.register((message, overlay) -> {
            if (!overlay) {
                TradeComparison.INSTANCE.noticeServerWarp(message);
            }
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) -> receive(message));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            var server = client.getCurrentServer();
            if (server != null) {
                String host = ServerAddress.parseString(server.ip).getHost().toLowerCase(Locale.ROOT);
                host = host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
                onHypixel = host.equals("hypixel.net") || host.endsWith(".hypixel.net");
            }
            TradeComparison.INSTANCE.setOnHypixel(onHypixel);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            onHypixel = false;
            TradeComparison.INSTANCE.setOnHypixel(false);
            openSettings = false;
            clearAlerts();
            shownItemPreview.reset();
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var root = dispatcher.register(ClientCommands.literal("llu")
                .executes(context -> {
                    openSettings = true;
                    return 1;
                })
                .then(ClientCommands.literal("test").executes(context -> {
                    startPreview(false);
                    return 1;
                }).then(ClientCommands.literal("group").executes(context -> {
                    startPreview(true);
                    return 1;
                })).then(ClientCommands.literal("show").executes(context -> {
                    shownItemPreview.test();
                    return 1;
                })).then(ClientCommands.literal("head").executes(context -> {
                    shownItemPreview.testHead();
                    return 1;
                })))
                .then(ClientCommands.literal("recent").executes(context -> {
                    showHistory();
                    return 1;
                }))
                .then(ClientCommands.literal("unpin").executes(context -> {
                    shownItemPreview.clear();
                    return 1;
                }))
                .then(ClientCommands.literal("inspect").executes(context -> {
                    context.getSource().sendFeedback(shownItemPreview.inspect());
                    return 1;
                }))
                .then(ClientCommands.literal("trade").then(ClientCommands.literal("status").executes(context -> {
                    context.getSource().sendFeedback(TradeComparison.INSTANCE.diagnostic());
                    return 1;
                })).then(ClientCommands.literal("reset")
                    .then(ClientCommands.argument("player", StringArgumentType.word()).executes(context -> {
                        String player = StringArgumentType.getString(context, "player");
                        boolean forgotten = TradeComparison.INSTANCE.forget(player);
                        context.getSource().sendFeedback(Component.literal(forgotten
                            ? "LLU cleared the checked items for " + player + "."
                            : "LLU has no saved trade for " + player + "."));
                        return 1;
                    }))))
                .then(ClientCommands.literal("toggle").executes(context -> {
                    try {
                        update(settings.toggled());
                        context.getSource().sendFeedback(Component.literal(
                            "LLU visitor alerts " + (settings.enabled() ? "enabled." : "disabled.")
                        ));
                        return 1;
                    } catch (IOException e) {
                        context.getSource().sendError(Component.literal("LLU could not save settings."));
                        return 0;
                    }
                }))
            );
            dispatcher.register(ClientCommands.literal("visitorping").executes(root.getCommand()).redirect(root));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            TradeComparison.INSTANCE.tickSounds(client);
            while (togglePinnedItem.consumeClick()) {
                shownItemPreview.toggle();
            }
            tickPreview();
            if (openSettings) {
                openSettings = false;
                client.gui.setScreen(new SettingsScreen(this, settings));
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("visitorping", "alert"),
            (graphics, ticks) -> render(graphics));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("visitorping", "shown_item"),
            (graphics, ticks) -> shownItemPreview.render(graphics));
    }

    void update(Settings next) throws IOException {
        next.save();
        settings = next;
        shownItemPreview.setAppearance(next.appearance().tooltip());
        TradeComparison.INSTANCE.setAppearance(next.appearance());
        matcher = Pattern.compile(next.pattern(), Pattern.CASE_INSENSITIVE);
        if (!next.enabled()) {
            clearAlerts();
        }
        if (!next.shownItems()) {
            shownItemPreview.reset();
        }
    }

    private void clearAlerts() {
        alert = null;
        nextPreview = 0;
        previewAt = 0;
        lastSound = null;
        recent.clear();
    }

    private void receive(Component message) {
        if (!onHypixel || (!settings.enabled() && !settings.shownItems())) {
            return;
        }

        String raw = message.getString(513);
        if (raw.length() > 512) {
            return;
        }
        String plain = FORMATTING.matcher(raw).replaceAll("");
        if (settings.shownItems()) {
            shownItemPreview.receive(message, plain);
        }
        String text = plain.strip();
        if (!settings.enabled() || text.isEmpty()) {
            return;
        }

        String visitor;
        try {
            var match = matcher.matcher(new BoundedMessage(text));
            if (!match.matches()) {
                return;
            }
            visitor = match.namedGroups().containsKey("visitor") ? match.group("visitor") : null;
        } catch (MatchLimitExceeded | StackOverflowError e) {
            return;
        }
        if (visitor != null && !USERNAME.matcher(visitor).matches()) {
            visitor = null;
        }
        String key = (visitor == null ? text : visitor).toLowerCase(Locale.ROOT);
        long now = System.nanoTime();
        recent.values().removeIf(time -> now - time >= DUPLICATE_WINDOW);
        if (recent.containsKey(key)) {
            return;
        }
        if (recent.size() >= 64) {
            recent.pollFirstEntry();
        }
        recent.put(key, now);
        if (previewAt != 0) {
            alert = null;
            nextPreview = 0;
            previewAt = 0;
        }
        if (show(key, visitor, now)) {
            if (visitor != null) {
                String username = visitor;
                history.removeIf(visit -> username.equalsIgnoreCase(visit.name()));
            }
            history.addFirst(new Visit(visitor, now));
            if (history.size() > 10) {
                history.removeLast();
            }
        }
    }

    private void showHistory() {
        var chat = Minecraft.getInstance().gui.hud.getChat();
        if (history.isEmpty()) {
            chat.addClientSystemMessage(Component.literal("LLU: No visits recorded this session."));
            return;
        }

        Appearance appearance = settings.appearance();
        var message = Component.empty()
            .append(appearance.text("Recent visitors", HEADER, appearance.enabled(BOLD_HEADER)))
            .append(appearance.text("  •  " + history.size() + " shown", AGE, false));
        var actions = RecentAction.parse(settings.recentActions());
        long now = System.nanoTime();
        for (Visit visit : history) {
            long seconds = TimeUnit.NANOSECONDS.toSeconds(now - visit.arrivedAt());
            String age = seconds < 60 ? seconds + "s"
                : seconds < 3600 ? seconds / 60 + "m" : seconds / 3600 + "h";
            message.append(Component.literal("\n  •  ").withStyle(ChatFormatting.DARK_GRAY));
            message.append(visit.name() == null
                ? appearance.text("Unknown visitor", AGE, false).withStyle(ChatFormatting.ITALIC)
                : appearance.text(visit.name(), CHAT_NAME, appearance.enabled(BOLD_NAMES)));
            message.append(appearance.text("  ·  " + age + " ago", AGE, false));
            if (visit.name() != null && !actions.isEmpty()) {
                message.append(appearance.enabled(COMPACT) ? "  " : "\n       ");
                for (RecentAction action : actions) {
                    String command = action.forPlayer(visit.name());
                    message.append(appearance.text("[" + action.label() + "]", ACTION, false).withStyle(style -> style
                        .withClickEvent(new ClickEvent.RunCommand(command))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal(command + "\nClick to run")))));
                    message.append("  ");
                }
            }
        }
        chat.addClientSystemMessage(message);
    }

    // Bound the work of user-configured regexes on the client thread.
    private static final class BoundedMessage implements CharSequence {
        private final String text;
        private int remainingReads = 20_000;

        BoundedMessage(String text) {
            this.text = text;
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            if (--remainingReads < 0) {
                throw new MatchLimitExceeded();
            }
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return text.substring(start, end);
        }
    }

    private static final class MatchLimitExceeded extends RuntimeException {
        MatchLimitExceeded() {
            super(null, null, false, false);
        }
    }

    private void startPreview(boolean group) {
        long now = System.nanoTime();
        alert = null;
        nextPreview = group ? 1 : 0;
        previewAt = now + PREVIEW_INTERVAL;
        String name = PREVIEW_NAMES.getFirst();
        show(name, name, now);
    }

    private void tickPreview() {
        long now = System.nanoTime();
        if (nextPreview == 0 || now - previewAt < 0) {
            return;
        }
        String name = PREVIEW_NAMES.get(nextPreview);
        show(name, name, now);
        nextPreview = nextPreview + 1 == PREVIEW_NAMES.size() ? 0 : nextPreview + 1;
        previewAt = now + PREVIEW_INTERVAL;
    }

    private boolean show(String key, String visitor, long now) {
        boolean newGroup = alert == null || now - alert.expiresAt >= 0;
        if (newGroup) {
            alert = new Alert();
        }
        long duration = (long) (settings.duration() * TimeUnit.SECONDS.toNanos(1));
        if (!alert.add(key, visitor, now, duration)) {
            return false;
        }
        if (newGroup && settings.volume() > 0 && (lastSound == null || now - lastSound >= SOUND_INTERVAL)) {
            lastSound = now;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvents.NOTE_BLOCK_PLING.value(), settings.pitch(), settings.volume()
            ));
        }
        return true;
    }

    private void render(GuiGraphicsExtractor graphics) {
        if (alert == null) {
            return;
        }
        long now = System.nanoTime();
        if (now - alert.expiresAt >= 0) {
            alert = null;
            return;
        }

        float pulse = 1 + 0.22f * Math.max(0, 1 - (now - alert.updatedAt) / 220_000_000f);
        drawAlert(graphics, Minecraft.getInstance().font, settings.appearance(), alert.subtitle, alert.multiplier,
            graphics.guiWidth() / 2f, graphics.guiHeight() / 2f, graphics.guiWidth() - 12f, pulse);
    }

    static void drawAlert(GuiGraphicsExtractor graphics, Font font, Appearance appearance, String subtitle,
                          String multiplier, float centerX, float centerY, float usableWidth, float pulse) {
        Component title = appearance.text("ISLAND VISITOR!", TITLE, appearance.enabled(BOLD_TITLE));
        boolean showMultiplier = appearance.enabled(SHOW_MULTIPLIER);
        boolean shadow = appearance.enabled(SHADOW);
        int titleWidth = font.width(title);
        Component counter = appearance.text(multiplier, MULTIPLIER, true);
        int counterWidth = showMultiplier ? font.width(counter) : 0;
        int gap = showMultiplier ? 6 : 0;
        float scale = Math.min(appearance.scale(), usableWidth / (titleWidth + gap + counterWidth * 1.22f));
        float subtitleScale = subtitle.isEmpty() ? 1
            : Math.min(Math.max(1, scale / 2), usableWidth / (font.width(subtitle) + 6));
        var pose = graphics.pose();

        pose.pushMatrix();
        float left = centerX - scale * (titleWidth + gap + counterWidth) / 2;
        float top = centerY - font.lineHeight * scale / 2;
        pose.translate(left, top);
        pose.scale(scale, scale);
        graphics.text(font, title, 0, 0, appearance.argb(TITLE), shadow);
        pose.popMatrix();

        if (showMultiplier) {
            pose.pushMatrix();
            pose.translate(left + scale * (titleWidth + gap), top - (pulse - 1) * scale * font.lineHeight / 2);
            pose.scale(scale * pulse, scale * pulse);
            graphics.text(font, counter, 0, 0, appearance.argb(MULTIPLIER), shadow);
            pose.popMatrix();
        }

        if (!subtitle.isEmpty()) {
            pose.pushMatrix();
            pose.translate(centerX, centerY + font.lineHeight * scale / 2 + 4);
            pose.scale(subtitleScale, subtitleScale);
            int nameWidth = font.width(subtitle);
            graphics.fill(-nameWidth / 2 - 3, -1, (nameWidth + 1) / 2 + 3, font.lineHeight + 1, 0xBB101C29);
            graphics.text(font, subtitle, -nameWidth / 2, 0, appearance.argb(VISITOR), shadow);
            pose.popMatrix();
        }
    }
}
