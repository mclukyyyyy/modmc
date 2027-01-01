package dev.paytracker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

final class TrackerScreen extends Screen {
    private EditBox channelField;
    private EditBox prizeField;
    private EditBox durationField;
    private EditBox winnerCountField;
    private EditBox minBetField;
    private EditBox maxBetField;
    private EditBox multiplierField;
    private String feedback = "";

    TrackerScreen() {
        super(Component.literal("Pay Tracker + Giveaways"));
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;
        int top = 28;
        channelField = field(left + 105, top + 22, 195, PayTrackerClient.config.channel);
        prizeField = field(left + 105, top + 60, 195, PayTrackerClient.config.prize);
        durationField = field(left + 105, top + 98, 65, Integer.toString(PayTrackerClient.config.giveawayMinutes));
        winnerCountField = field(left + 235, top + 98, 65, Integer.toString(PayTrackerClient.config.giveawayWinnerCount));
        minBetField = field(left + 105, top + 136, 65, Double.toString(PayTrackerClient.config.minimumBet));
        maxBetField = field(left + 235, top + 136, 65, Double.toString(PayTrackerClient.config.maximumBet));
        multiplierField = field(left + 105, top + 174, 65, Double.toString(PayTrackerClient.config.payoutMultiplier));

        addRenderableWidget(channelField);
        addRenderableWidget(prizeField);
        addRenderableWidget(durationField);
        addRenderableWidget(winnerCountField);
        addRenderableWidget(minBetField);
        addRenderableWidget(maxBetField);
        addRenderableWidget(multiplierField);

        addRenderableWidget(Button.builder(Component.literal("Connect"), button -> {
            if (!saveSettings()) return;
            PayTrackerClient.twitch.connect(PayTrackerClient.config.channel);
            feedback = PayTrackerClient.twitch.status();
        }).bounds(left, top + 210, 96, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Start giveaway"), button -> {
            if (!saveSettings()) return;
            if (!PayTrackerClient.twitch.isListeningTo(PayTrackerClient.config.channel)) {
                feedback = "Connect to the selected Twitch channel before starting.";
                return;
            }
            PayTrackerClient.state.startGiveaway(PayTrackerClient.config.giveawayMinutes);
            feedback = "Giveaway started; viewers type !join MinecraftName";
        }).bounds(left + 102, top + 210, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Draw"), button -> {
            List<TrackerState.Entry> winners = PayTrackerClient.drawWinners();
            feedback = winners.isEmpty() ? "No eligible entries to draw." : winners.stream()
                    .map(entry -> entry.twitchName() + " / " + entry.minecraftName())
                    .reduce((a, b) -> a + ", " + b).orElse("");
        }).bounds(left + 208, top + 210, 45, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save"), button -> {
            if (saveSettings()) feedback = "Settings saved.";
        }).bounds(left + 259, top + 210, 41, 20).build());
        addRenderableWidget(Button.builder(Component.literal(PayTrackerClient.config.gambleEnabled ? "Gamble: ON" : "Gamble: OFF"), button -> {
            PayTrackerClient.config.gambleEnabled = !PayTrackerClient.config.gambleEnabled;
            button.setMessage(Component.literal(PayTrackerClient.config.gambleEnabled ? "Gamble: ON" : "Gamble: OFF"));
            PayTrackerClient.config.save();
        }).bounds(left, top + 236, 95, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Confirm payout (K twice)"), button -> {
            PayTrackerClient.winNext(minecraft);
            feedback = "If a player was queued, press K again to send /pay.";
        }).bounds(left + 101, top + 236, 130, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), button -> onClose())
                .bounds(left + 237, top + 236, 63, 20).build());
    }

    private EditBox field(int x, int y, int width, String value) {
        EditBox field = new EditBox(font, x, y, width, 20, Component.empty());
        field.setMaxLength(120);
        field.setValue(value);
        return field;
    }

    private boolean saveSettings() {
        try {
            String channel = channelField.getValue().trim().replaceFirst("^#", "");
            String prize = prizeField.getValue().trim();
            int giveawayMinutes = Math.max(1, Integer.parseInt(durationField.getValue()));
            int giveawayWinnerCount = Math.max(1, Integer.parseInt(winnerCountField.getValue()));
            double minimumBet = Double.parseDouble(minBetField.getValue());
            double maximumBet = Double.parseDouble(maxBetField.getValue());
            double payoutMultiplier = Double.parseDouble(multiplierField.getValue());
            if (!Double.isFinite(minimumBet)
                    || !Double.isFinite(maximumBet)
                    || !Double.isFinite(payoutMultiplier)
                    || minimumBet < 0 || maximumBet < 0
                    || (maximumBet > 0 && maximumBet < minimumBet)
                    || payoutMultiplier <= 0) {
                throw new NumberFormatException("Bet limits and multiplier must be valid");
            }
            PayTrackerClient.config.channel = channel;
            PayTrackerClient.config.prize = prize;
            PayTrackerClient.config.giveawayMinutes = giveawayMinutes;
            PayTrackerClient.config.giveawayWinnerCount = giveawayWinnerCount;
            PayTrackerClient.config.minimumBet = minimumBet;
            PayTrackerClient.config.maximumBet = maximumBet;
            PayTrackerClient.config.payoutMultiplier = payoutMultiplier;
            PayTrackerClient.config.save();
            return true;
        } catch (NumberFormatException exception) {
            feedback = "Check giveaway and bet values; use positive numbers.";
            return false;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        int left = width / 2 - 150;
        int top = 28;
        context.fill(0, 0, width, height, 0xA9000000);
        context.fill(left - 10, top - 14, left + 310, top + 326, 0xE9101218);
        context.fill(left - 10, top - 14, left + 310, top - 12, 0xFF6D5DFB);
        context.centeredText(font, title, width / 2, top - 5, 0xFFEDEBFF);
        label(context, "Twitch channel", left, top + 28);
        label(context, "Giveaway prize", left, top + 66);
        label(context, "Minutes", left, top + 104);
        label(context, "Winners", left + 174, top + 104);
        label(context, "Min bet", left, top + 142);
        label(context, "Max bet", left + 174, top + 142);
        label(context, "Win multiplier", left, top + 180);
        context.text(font, "Queue: " + PayTrackerClient.state.betCount() + " — " + PayTrackerClient.state.nextBetLabel(),
                left, top + 202, 0xFFD5D7E0);
        context.text(font, PayTrackerClient.state.giveawayStatus(),
                left, top + 264, 0xFFBBBCEB);
        if (!PayTrackerClient.config.prize.isBlank()) {
            context.text(font, "Prize: " + PayTrackerClient.config.prize,
                    left, top + 280, 0xFFFFD580);
        }
        String twitchStatus = PayTrackerClient.twitch.status();
        context.text(font, twitchStatus, left, top + 296, 0xFFD5D7E0);
        if (!feedback.isBlank()) context.text(font, feedback, left, top + 312, 0xFFB5E4C3);
        super.extractRenderState(context, mouseX, mouseY, delta);
    }

    private void label(GuiGraphicsExtractor context, String text, int x, int y) {
        context.text(font, text, x, y, 0xFFB9BBC8);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
