package dev.donuttracker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.math.BigDecimal;

final class PaymentConfirmScreen extends Screen {
    private final String command;
    private final String recipient;
    private final BigDecimal amount;

    PaymentConfirmScreen(String command, String recipient, BigDecimal amount) {
        super(Component.literal("Large payment reminder"));
        this.command = command;
        this.recipient = recipient;
        this.amount = amount;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int y = height / 2 + 50;
        addRenderableWidget(Button.builder(Component.literal("Confirm - retype manually"), button ->
                DonutPaymentsTracker.confirmPaymentByReentry(command))
                .bounds(center - 150, y, 190, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
                .bounds(center + 45, y, 80, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        int center = width / 2;
        context.drawCenteredString(font, Component.literal("LARGE PAYMENT REMINDER"),
                center, height / 2 - 38, 0xFFFFD166, false);
        context.drawCenteredString(font, Component.literal("Amount: " + TrackerHud.amount(amount)),
                center, height / 2 - 16, 0xFFFFFFFF, false);
        context.drawCenteredString(font, Component.literal("Recipient: " + recipient),
                center, height / 2, 0xFFFFFFFF, false);
        context.drawCenteredString(font,
                Component.literal("Confirm only returns this command to chat; it will not send it."),
                center, height / 2 + 18, 0xFFB8C4D6, false);
        context.drawCenteredString(font,
                Component.literal("You must manually press Enter to submit it."),
                center, height / 2 + 28, 0xFFB8C4D6, false);
    }
}
