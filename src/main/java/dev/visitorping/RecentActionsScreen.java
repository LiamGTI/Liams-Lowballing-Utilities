package dev.visitorping;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

final class RecentActionsScreen extends Screen {
    private static final int PAGE_SIZE = 3;
    private final AppearanceScreen parent;
    private final List<Draft> drafts = new ArrayList<>();
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private String error = "";

    private static final class Draft {
        String label;
        String command;

        Draft(String label, String command) {
            this.label = label;
            this.command = command;
        }
    }

    RecentActionsScreen(AppearanceScreen parent, String actions) {
        super(Component.literal("LLU Recent Visitor Commands"));
        this.parent = parent;
        for (RecentAction action : RecentAction.parse(actions)) {
            String label = action.label().equals(action.template().split(" ", 2)[0]) ? "" : action.label();
            drafts.add(new Draft(label, action.template()));
        }
    }

    @Override
    protected void init() {
        panelWidth = Math.min(372, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 165) / 2);
        int labelWidth = panelWidth / 4;
        int commandX = left + labelWidth + 5;
        for (int index = page * PAGE_SIZE; index < Math.min(drafts.size(), (page + 1) * PAGE_SIZE); index++) {
            Draft draft = drafts.get(index);
            int y = top + 37 + (index % PAGE_SIZE) * 23;
            field("Label (optional)", left, y, labelWidth, draft.label).setResponder(value -> draft.label = value);
            field("Command", commandX, y, panelWidth - labelWidth - 62, draft.command)
                .setResponder(value -> draft.command = value);
            addRenderableWidget(Button.builder(Component.literal("Remove"), button -> {
                drafts.remove(draft);
                page = Math.min(page, lastPage());
                rebuildWidgets();
            }).bounds(left + panelWidth - 52, y, 52, 18).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Add command"), button -> {
            drafts.add(new Draft("", ""));
            page = lastPage();
            rebuildWidgets();
        }).bounds(left, top + 109, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("<"), button -> changePage(-1))
            .bounds(left + panelWidth - 90, top + 109, 20, 20).build()).active = page > 0;
        addRenderableWidget(Button.builder(Component.literal(">"), button -> changePage(1))
            .bounds(left + panelWidth - 20, top + 109, 20, 20).build()).active = page < lastPage();

        int buttonWidth = (panelWidth - 5) / 2;
        addRenderableWidget(Button.builder(LluStyle.label("Done", LluStyle.MINT), button -> accept())
            .bounds(left, top + 134, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
            .bounds(left + panelWidth - buttonWidth, top + 134, buttonWidth, 20).build());
    }

    private EditBox field(String label, int x, int y, int fieldWidth, String value) {
        Component name = Component.literal(label);
        EditBox box = new EditBox(font, x, y, fieldWidth, 18, name);
        box.setMaxLength(Settings.ACTIONS_LIMIT);
        box.setHint(name);
        box.setValue(value);
        return addRenderableWidget(box);
    }

    private int lastPage() {
        return Math.max(0, (drafts.size() - 1) / PAGE_SIZE);
    }

    private void changePage(int direction) {
        page += direction;
        rebuildWidgets();
    }

    private void accept() {
        var entries = new ArrayList<String>();
        for (int index = 0; index < drafts.size(); index++) {
            Draft draft = drafts.get(index);
            String label = draft.label.strip();
            String command = draft.command.strip();
            if (label.isEmpty() && command.isEmpty()) {
                continue;
            }
            String entry = label.isEmpty() ? command : label + "=" + command;
            try {
                if (label.startsWith("/") || label.contains("=") || entry.contains("|")) {
                    throw new IllegalArgumentException("Use a plain label and one command per row.");
                }
                RecentAction.parse(entry);
            } catch (IllegalArgumentException e) {
                error = "Row " + (index + 1) + " — " + e.getMessage();
                page = index / PAGE_SIZE;
                rebuildWidgets();
                return;
            }
            entries.add(entry);
        }
        String encoded = String.join(" | ", entries);
        if (encoded.length() > Settings.ACTIONS_LIMIT) {
            error = "Keep all commands and labels within " + Settings.ACTIONS_LIMIT + " characters.";
            return;
        }
        parent.setRecentActions(encoded);
        onClose();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        LluStyle.menu(graphics, left, top, panelWidth, 169);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.text(font, title, (width - font.width(title)) / 2, top, LluStyle.AQUA, true);
        graphics.text(font, "Use {player} for the visitor's name.", left, top + 16, LluStyle.MUTED, true);
        if (drafts.isEmpty()) {
            graphics.text(font, "No commands added", left, top + 45, 0xFFBBBBBB, true);
        } else {
            graphics.text(font, "Label", left, top + 26, LluStyle.MUTED, true);
            graphics.text(font, "Command", left + panelWidth / 4 + 5, top + 26, LluStyle.MUTED, true);
        }
        String pageLabel = (page + 1) + " / " + (lastPage() + 1);
        int pageCenter = left + panelWidth - 45;
        graphics.text(font, pageLabel, pageCenter - font.width(pageLabel) / 2, top + 115, 0xFFFFFFFF, true);
        graphics.text(font, font.plainSubstrByWidth(error, panelWidth), left, top + 158, 0xFFFF7777, true);
    }
}
