package dev.donuttracker;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.math.BigDecimal;

final class PaymentConfirmScreen extends Screen {
    private final String command;
    private final String recipient;
    private final BigDecimal amount;

    PaymentConfirmScreen(String command, String recipient, BigDecimal amount) {
        super(Text.literal("Large payment reminder"));
        this.command = command;
        this.recipient = recipient;
        this.amount = amount;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int y = height / 2 + 50;
        addDrawableChild(ButtonWidget.builder(Text.literal("Confirm - retype manually"), button ->
                DonutPaymentsTracker.confirmPaymentByReentry(command))
                .dimensions(center - 150, y, 190, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), button -> close())
                .dimensions(center + 45, y, 80, 20).build());
    }

    @Override
    public void extractRenderState(DrawContext context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        int center = width / 2;
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("LARGE PAYMENT REMINDER"),
                center, height / 2 - 38, 0xFFFFD166);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Amount: " + TrackerHud.amount(amount)),
                center, height / 2 - 16, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Recipient: " + recipient),
                center, height / 2, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Confirm only returns this command to chat; it will not send it."),
                center, height / 2 + 18, 0xFFB8C4D6);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("You must manually press Enter to submit it."),
                center, height / 2 + 28, 0xFFB8C4D6);
    }
}
