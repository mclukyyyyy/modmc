package dev.paytracker;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.logging.Logger;

public final class PayTrackerClient implements ClientModInitializer {
    static final Logger LOGGER = Logger.getLogger("paytracker");
    static TrackerConfig config;
    static final TrackerState state = new TrackerState();
    static TwitchChatClient twitch;
    private static KeyMapping menuKey;
    private static KeyMapping hudKey;
    private static KeyMapping winKey;
    private static KeyMapping loseKey;
    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("paytracker", "keys"));

    @Override
    public void onInitializeClient() {
        config = TrackerConfig.load();
        twitch = new TwitchChatClient((twitchName, minecraftName) ->
                Minecraft.getInstance().execute(() -> {
                    TrackerState.JoinResult result = state.joinGiveaway(twitchName, minecraftName);
                    switch (result) {
                        case JOINED -> LOGGER.info(() -> twitchName + " joined the giveaway as " + minecraftName);
                        case CLOSED -> LOGGER.info(() -> "Ignored !join from " + twitchName + ": no giveaway is open");
                        case DUPLICATE_TWITCH -> LOGGER.info(() -> "Ignored duplicate giveaway entry from " + twitchName);
                        case DUPLICATE_MINECRAFT -> LOGGER.info(() -> "Ignored duplicate Minecraft name " + minecraftName);
                    }
                }));

        menuKey = key("key.paytracker.menu", InputConstants.KEY_J);
        hudKey = key("key.paytracker.hud", InputConstants.KEY_H);
        winKey = key("key.paytracker.win", InputConstants.KEY_K);
        loseKey = key("key.paytracker.lose", InputConstants.KEY_N);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) client.gui.setScreen(new TrackerScreen());
            while (hudKey.consumeClick()) {
                config.hudVisible = !config.hudVisible;
                config.save();
            }
            while (winKey.consumeClick()) winNext(client);
            while (loseKey.consumeClick()) loseNext(client);
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> onPaymentMessage(message.getString()));
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("paytracker", "hud"),
                PayTrackerClient::renderHud);
    }

    private static KeyMapping key(String translationKey, int keyCode) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
                translationKey, InputConstants.Type.KEYBOARD, keyCode, KEY_CATEGORY));
    }

    static void winNext(Minecraft client) {
        if (client.player == null) return;
        TrackerState.Bet queued = state.nextBet();
        if (queued == null) {
            client.player.sendSystemMessage(Component.literal("The gamble queue is empty."));
            return;
        }
        double payout = queued.amount() * config.payoutMultiplier;
        if (!Double.isFinite(config.payoutMultiplier) || config.payoutMultiplier <= 0
                || !Double.isFinite(payout) || payout <= 0) {
            client.player.sendSystemMessage(Component.literal("Invalid payout amount; check gamble settings."));
            return;
        }
        TrackerState.Bet bet = state.armOrConfirmWinner();
        if (bet == null) {
            client.player.sendSystemMessage(Component.literal("Press K again to pay the queued player."));
            return;
        }
        client.player.connection.sendCommand("pay " + bet.player() + " " + formatAmount(payout));
    }

    static void loseNext(Minecraft client) {
        TrackerState.Bet bet = state.loseNext();
        if (client.player != null) {
            String message = bet == null
                    ? "The gamble queue is empty."
                    : bet.player() + " marked as a loss.";
            client.player.sendSystemMessage(Component.literal(message));
        }
    }

    private static void onPaymentMessage(String text) {
        try {
            Matcher incoming = Pattern.compile(config.incomingPattern).matcher(text);
            if (incoming.find() && incoming.groupCount() >= 2) {
                double amount = parseAmount(incoming.group(2), incoming.groupCount() >= 3 ? incoming.group(3) : "");
                if (Double.isFinite(amount) && amount > 0) {
                    state.recordPayment(incoming.group(1), amount, config);
                }
                return;
            }

            Matcher outgoing = Pattern.compile(config.outgoingPattern).matcher(text);
            if (outgoing.find() && outgoing.groupCount() >= 2) {
                double amount = parseAmount(outgoing.group(2), outgoing.groupCount() >= 3 ? outgoing.group(3) : "");
                if (Double.isFinite(amount) && amount > 0) {
                    state.recordOutgoing(outgoing.group(1), amount);
                }
            }
        } catch (PatternSyntaxException | IllegalStateException exception) {
            LOGGER.warning("Invalid incoming payment pattern: " + exception.getMessage());
        } catch (NumberFormatException exception) {
            LOGGER.warning("Could not parse an incoming payment amount: " + exception.getMessage());
        }
    }

    private static double parseAmount(String number, String suffix) {
        double amount = Double.parseDouble(number.replace(",", ""));
        return amount * switch (suffix.toUpperCase(Locale.ROOT)) {
            case "K" -> 1_000;
            case "M" -> 1_000_000;
            case "B" -> 1_000_000_000;
            default -> 1;
        };
    }

    private static String formatAmount(double amount) {
        return BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString();
    }

    private static void renderHud(GuiGraphicsExtractor context, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (!config.hudVisible || client.player == null) return;
        int left = 8;
        int top = 8;
        context.fill(left, top, left + 206, top + 112, 0xC9101218);
        context.fill(left, top, left + 206, top + 2, 0xFF6D5DFB);
        context.text(client.font, "PAY TRACKER", left + 10, top + 8, 0xFFEDEBFF);
        context.text(client.font, "Payments: " + truncate(state.latestPayment(), 29), left + 10, top + 25, 0xFFD5D7E0);
        context.text(client.font, "Gamble queue: " + state.betCount() + "  " + truncate(state.nextBetLabel(), 24), left + 10, top + 41, 0xFFD5D7E0);
        context.text(client.font, "Giveaway: " + state.entryCount() + " joined", left + 10, top + 57, 0xFFD5D7E0);
        TrackerState.JoinNotice joinNotice = state.latestJoinNotice();
        if (joinNotice != null) {
            context.fill(left + 7, top + 70, left + 199, top + 94, 0xFF253C35);
            context.fill(left + 7, top + 70, left + 9, top + 94, 0xFF56D98A);
            context.text(client.font,
                    "JOINED: " + truncate(joinNotice.twitchName(), 12) + " → " + truncate(joinNotice.minecraftName(), 12),
                    left + 14, top + 78, 0xFFB9FFD2);
            context.text(client.font, "Twitch chat giveaway entry", left + 14, top + 88, 0xFFB6C9BE);
        }
        context.text(client.font, "J menu  •  H hide  •  K win  •  N lose", left + 10, top + 99, 0xFFAAAFC0);
    }

    static List<TrackerState.Entry> drawWinners() {
        return state.drawWinners(config.giveawayWinnerCount);
    }

    private static String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength - 1) + "…";
    }
}
