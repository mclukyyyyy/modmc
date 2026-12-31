package dev.donuttracker;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.InputUtil;

import java.util.regex.Pattern;

public final class DonutPaymentsTracker implements ClientModInitializer {
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Giveaway GIVEAWAY = new Giveaway();
    private static final TwitchChat TWITCH = new TwitchChat(GIVEAWAY);
    private static final KeyBinding.Category KEY_CATEGORY =
            KeyBinding.Category.register(Identifier.of("donut_payments_tracker", "general"));
    private static KeyBinding openSettings;
    private static String approvedCommand;

    @Override
    public void onInitializeClient() {
        openSettings = KeyMappingHelper.registerKeyMapping(new KeyBinding(
                "key.donut_payments_tracker.open_config",
                InputUtil.Type.KEYBOARD,
                InputUtil.KEY_P,
                KEY_CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (approvedCommand != null && !(client.currentScreen instanceof ChatScreen)) {
                approvedCommand = null;
            }
            while (openSettings.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new TrackerScreen(null, GIVEAWAY, TWITCH));
                }
            }
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> TransactionDetector.accept(message));
        ClientSendMessageEvents.ALLOW_COMMAND.register(DonutPaymentsTracker::allowCommand);
        HudElementRegistry.addLast(Identifier.of("donut_payments_tracker", "payments_hud"),
                (context, tickCounter) -> TrackerHud.render(context));
        Runtime.getRuntime().addShutdownHook(new Thread(TWITCH::disconnect, "donut-tracker-twitch-close"));
    }

    private static boolean allowCommand(String command) {
        String normalized = command.trim().replaceFirst("^/", "");
        if (approvedCommand != null && approvedCommand.equals(normalized)) {
            approvedCommand = null;
            return true;
        }
        approvedCommand = null;
        String[] parts = normalized.split("\\s+");
        if (parts.length != 3 || !parts[0].equalsIgnoreCase("pay") ||
                !PLAYER_NAME.matcher(parts[1]).matches()) {
            return true;
        }
        var amount = TransactionDetector.parseAmount(parts[2]);
        var threshold = TransactionDetector.parseAmount(TrackerStore.get().config().paymentThreshold);
        if (amount.isEmpty() || threshold.isEmpty() || amount.get().compareTo(threshold.get()) < 0) {
            return true;
        }
        MinecraftClient.getInstance().setScreen(new PaymentConfirmScreen(normalized, parts[1], amount.get()));
        return false;
    }

    static void confirmPaymentByReentry(String command) {
        approvedCommand = command;
        MinecraftClient.getInstance().setScreen(new ChatScreen("/" + command));
    }

    static Giveaway giveaway() {
        return GIVEAWAY;
    }

    static TwitchChat twitch() {
        return TWITCH;
    }

    static Text literal(String text) {
        return Text.literal(text);
    }
}
