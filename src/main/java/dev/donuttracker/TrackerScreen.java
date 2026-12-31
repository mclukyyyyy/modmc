package dev.donuttracker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

final class TrackerScreen extends Screen {
    private final Screen parent;
    private final Giveaway giveaway;
    private final TwitchChat twitch;
    private boolean giveawayTab;
    private EditBox channelField;
    private EditBox thresholdField;
    private EditBox[] colorFields = new EditBox[4];
    private int participantOffset;
    private boolean draggingPreview;
    private double previousMouseX;
    private double previousMouseY;

    TrackerScreen(Screen parent, Giveaway giveaway, TwitchChat twitch) {
        super(Component.literal("Donut Payments Tracker"));
        this.parent = parent;
        this.giveaway = giveaway;
        this.twitch = twitch;
    }

    @Override
    protected void init() {
        TrackerConfig config = TrackerStore.get().config();
        int center = width / 2;
        addRenderableWidget(Button.builder(Component.literal("HUD & Payments"),
                button -> setGiveawayTab(false)).bounds(center - 155, 28, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Twitch Giveaway"),
                button -> setGiveawayTab(true)).bounds(center + 5, 28, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> close())
                .bounds(center - 40, height - 30, 80, 20).build());
        if (giveawayTab) {
            initGiveaway(center, config);
        } else {
            initSettings(center, config);
        }
    }

    private void initSettings(int center, TrackerConfig config) {
        addRenderableWidget(Button.builder(toggle("HUD", config.hudEnabled),
                button -> { config.hudEnabled = !config.hudEnabled; clearAndInit(); })
                .bounds(center - 145, 58, 140, 20).build());
        addRenderableWidget(Button.builder(toggle("Earned", config.showEarned),
                button -> { config.showEarned = !config.showEarned; clearAndInit(); })
                .bounds(center + 5, 58, 140, 20).build());
        addRenderableWidget(Button.builder(toggle("Spent", config.showSpent),
                button -> { config.showSpent = !config.showSpent; clearAndInit(); })
                .bounds(center - 145, 82, 140, 20).build());
        addRenderableWidget(Button.builder(toggle("Net", config.showNet),
                button -> { config.showNet = !config.showNet; clearAndInit(); })
                .bounds(center + 5, 82, 140, 20).build());
        addRenderableWidget(Button.builder(toggle("Balance", config.showBalance),
                button -> { config.showBalance = !config.showBalance; clearAndInit(); })
                .bounds(center - 145, 106, 140, 20).build());
        addRenderableWidget(Button.builder(toggle("History", config.showHistory),
                button -> { config.showHistory = !config.showHistory; clearAndInit(); })
                .bounds(center + 5, 106, 140, 20).build());

        String[] labels = {"Text", "Background", "Positive", "Negative"};
        int[] colors = {config.textColor, config.backgroundColor, config.positiveColor, config.negativeColor};

        for (int i = 0; i < colorFields.length; i++) {
            int index = i;
            int row = i / 2;
            int column = i % 2;
            int x = center - 145 + column * 150;
            int y = 138 + row * 34;
            EditBox field = new EditBox(font, x + 75, y, 65, 20,
                    Component.literal(labels[i] + " colour in ARGB"));
            field.setMaxLength(9);
            field.setText(String.format(Locale.ROOT, "#%08X", colors[i]));
            field.setChangedListener(value -> parseColor(value).ifPresent(color -> setColor(config, index, color)));
            colorFields[i] = field;
            addRenderableWidget(field);
        }

        addRenderableWidget(Button.builder(Component.literal("Opacity −"), button -> {
            config.opacity = clamp(config.opacity - 0.08f, 0.2f, 1.0f); clearAndInit();
        }).bounds(center - 145, 210, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Opacity +"), button -> {
            config.opacity = clamp(config.opacity + 0.08f, 0.2f, 1.0f); clearAndInit();
        }).bounds(center - 73, 210, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Scale −"), button -> {
            config.scale = clamp(config.scale - 0.1f, 0.65f, 1.8f); clearAndInit();
        }).bounds(center + 5, 210, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Scale +"), button -> {
            config.scale = clamp(config.scale + 0.1f, 0.65f, 1.8f); clearAndInit();
        }).bounds(center + 77, 210, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("←"), button -> move(-8, 0))
                .bounds(center - 145, 238, 32, 20).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> move(8, 0))
                .bounds(center - 109, 238, 32, 20).build());
        addRenderableWidget(Button.builder(Component.literal("↑"), button -> move(0, -8))
                .bounds(center - 73, 238, 32, 20).build());
        addRenderableWidget(Button.builder(Component.literal("↓"), button -> move(0, 8))
                .bounds(center - 37, 238, 32, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Rows −"), button -> {
            config.historyRows = Math.max(0, config.historyRows - 1); clearAndInit();
        }).bounds(center + 5, 238, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Rows +"), button -> {
            config.historyRows = Math.min(8, config.historyRows + 1); clearAndInit();
        }).bounds(center + 77, 238, 68, 20).build());

        thresholdField = new EditBox(font, center - 145, 272, 140, 20,
                Component.literal("Payment reminder threshold"));
        thresholdField.setMaxLength(32);
        thresholdField.setText(config.paymentThreshold);
        thresholdField.setChangedListener(value -> {
            if (TransactionDetector.parseAmount(value).isPresent()) config.paymentThreshold = value;
        });
        addRenderableWidget(thresholdField);
        addRenderableWidget(Button.builder(Component.literal("Reset day"), button -> {
            TrackerStore.get().resetPeriod();
        }).bounds(center + 5, 272, 140, 20).build());
    }

    private void initGiveaway(int center, TrackerConfig config) {
        channelField = new EditBox(font, center - 145, 62, 200, 20,
                Component.literal("Twitch channel name"));
        channelField.setMaxLength(25);
        channelField.setText(config.twitchChannel);
        channelField.setChangedListener(value -> config.twitchChannel = value.trim());
        addRenderableWidget(channelField);
        addRenderableWidget(Button.builder(Component.literal("Connect"), button ->
                twitch.connect(config.twitchChannel)).bounds(center + 61, 62, 84, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Disconnect"), button -> twitch.disconnect())
                .bounds(center - 145, 90, 92, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Start entries"), button -> giveaway.start())
                .bounds(center - 48, 90, 92, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Stop entries"), button -> giveaway.stop())
                .bounds(center + 49, 90, 96, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Draw winner"), button -> giveaway.draw())
                .bounds(center - 145, 118, 92, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset round"), button -> giveaway.reset())
                .bounds(center - 48, 118, 92, 20).build());
        List<Giveaway.Entry> entries = giveaway.entries();
        for (int row = 0; row < Math.min(entries.size() - participantOffset, 7); row++) {
            int entryIndex = participantOffset + row;
            addRenderableWidget(Button.builder(Component.literal("Remove"), button -> {
                giveaway.remove(entryIndex);
                clearAndInit();
            }).bounds(center + 93, 157 + row * 20, 52, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Previous"), button -> {
            participantOffset = Math.max(0, participantOffset - 7);
            clearAndInit();
        }).bounds(center - 145, 318, 72, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Next"), button -> {
            if (participantOffset + 7 < giveaway.entries().size()) participantOffset += 7;
            clearAndInit();
        }).bounds(center - 68, 318, 72, 18).build());
    }

    private void setGiveawayTab(boolean selected) {
        giveawayTab = selected;
        clearAndInit();
    }

    private void move(int dx, int dy) {
        TrackerConfig config = TrackerStore.get().config();
        config.hudX = Math.max(0, Math.min(width - 40, config.hudX + dx));
        config.hudY = Math.max(0, Math.min(height - 24, config.hudY + dy));
    }

    private static Component toggle(String label, boolean enabled) {
        return Component.literal(label + ": " + (enabled ? "ON" : "OFF"));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static java.util.Optional<Integer> parseColor(String value) {
        try {
            String hex = value.startsWith("#") ? value.substring(1) : value;
            if (hex.length() == 6) hex = "FF" + hex;
            if (hex.length() != 8) return java.util.Optional.empty();
            return java.util.Optional.of((int) Long.parseLong(hex, 16));
        } catch (NumberFormatException exception) {
            return java.util.Optional.empty();
        }
    }

    private static void setColor(TrackerConfig config, int index, int color) {
        switch (index) {
            case 0 -> config.textColor = color;
            case 1 -> config.backgroundColor = color;
            case 2 -> config.positiveColor = color;
            case 3 -> config.negativeColor = color;
            default -> throw new IllegalArgumentException("Invalid color index");
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.drawCenteredString(font, title, width / 2, 8, 0xFFFFFFFF);
        if (giveawayTab) {
            context.drawString(font,
                    Component.literal("Twitch: " + twitch.status() + "  |  Entries: " + giveaway.entries().size()
                            + (giveaway.accepting() ? "  |  ACCEPTING" : "  |  CLOSED")),
                    width / 2 - 145, 145, 0xFFB9C7D8);
            if (!giveaway.winner().isEmpty()) {
                context.drawString(font, Component.literal("Winner: " + giveaway.winner()),
                        width / 2 - 145, 132, 0xFF4ADE80);
            }
            List<Giveaway.Entry> entries = giveaway.entries();
            for (int row = 0; row < Math.min(entries.size() - participantOffset, 7); row++) {
                Giveaway.Entry entry = entries.get(participantOffset + row);
                context.drawString(font,
                        Component.literal((participantOffset + row + 1) + ". " + entry.minecraftName()
                                + "  (Twitch: " + entry.twitchName() + ")"),
                        width / 2 - 145, 160 + row * 20, 0xFFF1F5F9);
            }
            if (entries.size() > participantOffset + 7) {
                context.drawString(font,
                        Component.literal((entries.size() - participantOffset - 7) + " more entries"),
                        width / 2 - 145, 305, 0xFFB9C7D8);
            }
        } else {
            TrackerConfig config = TrackerStore.get().config();
            String[] labels = {"Text", "Background", "Positive", "Negative"};
            int[] colors = {config.textColor, config.backgroundColor, config.positiveColor, config.negativeColor};
            for (int i = 0; i < labels.length; i++) {
                int row = i / 2;
                int column = i % 2;
                int x = width / 2 - 145 + column * 150;
                int y = 144 + row * 34;
                context.drawString(font, Component.literal(labels[i]), x, y + 6, 0xFFE1E8F0);
                context.fill(x + 75, y, x + 140, y + 20, colors[i]);
            }
            context.drawString(font,
                    Component.literal(String.format(Locale.ROOT, "Opacity %.0f%%     Scale %.1fx     Position %d, %d",
                            config.opacity * 100, config.scale, config.hudX, config.hudY)),
                    width / 2 - 145, 196, 0xFFB9C7D8);
            context.drawString(font,
                    Component.literal("Payment reminder threshold (amount, e.g. 1000000000 or 1B)"),
                    width / 2 - 145, 261, 0xFFB9C7D8);
            TrackerHud.renderPreview(context, width / 2 + 15, height - 112);
            context.drawString(font, Component.literal("Drag preview to position the HUD"),
                    width / 2 + 15, height - 124, 0xFFB9C7D8);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int previewX = width / 2 + 15;
        int previewY = height - 112;
        float scale = Math.max(0.65f, Math.min(1.8f, TrackerStore.get().config().scale));
        int previewWidth = Math.round(190 * scale);
        int previewHeight = Math.round(65 * scale);
        if (!giveawayTab && button == 0 && mouseX >= previewX && mouseX <= previewX + previewWidth
                && mouseY >= previewY && mouseY <= previewY + previewHeight) {
            draggingPreview = true;
            previousMouseX = mouseX;
            previousMouseY = mouseY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingPreview) {
            TrackerConfig config = TrackerStore.get().config();
            config.hudX = Math.max(0, config.hudX + (int) Math.round(mouseX - previousMouseX));
            config.hudY = Math.max(0, config.hudY + (int) Math.round(mouseY - previousMouseY));
            previousMouseX = mouseX;
            previousMouseY = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingPreview) {
            draggingPreview = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        TrackerStore.get().save();
        Minecraft.getInstance().setScreen(parent);
    }
}
