package dev.donuttracker;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

final class TrackerHud {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm")
            .withZone(ZoneId.systemDefault());

    private TrackerHud() {
    }

    static void render(DrawContext context) {
        TrackerConfig config = TrackerStore.get().config();
        MinecraftClient client = MinecraftClient.getInstance();
        if (!config.hudEnabled) return;
        float scale = Math.max(0.65f, Math.min(1.8f, config.scale));
        int x = config.hudX;
        int y = config.hudY;
        int width = Math.round(190 * scale);
        int lineHeight = Math.round(12 * scale);
        List<Transaction> history = TrackerStore.get().transactions();
        int rows = config.showHistory ? Math.min(Math.max(0, config.historyRows), history.size()) : 0;
        int contentLines = 1 + (config.showEarned ? 1 : 0) + (config.showSpent ? 1 : 0)
                + (config.showNet ? 1 : 0) + (config.showBalance ? 1 : 0) + (rows > 0 ? rows + 1 : 0);
        int height = Math.round(8 * scale) + contentLines * lineHeight;
        int colorAlpha = (config.backgroundColor >>> 24) & 0xFF;
        int alpha = Math.max(0, Math.min(255,
                Math.round(config.opacity * 255 * (colorAlpha / 255.0f))));
        context.fill(x, y, x + width, y + height, (alpha << 24) | (config.backgroundColor & 0x00FFFFFF));
        int left = x + Math.round(7 * scale);
        int yy = y + Math.round(4 * scale);
        context.drawTextWithShadow(client.textRenderer, Text.literal("DONUT PAYMENTS TRACKER"),
                left, yy, config.textColor);
        yy += lineHeight;
        BigDecimal earned = TrackerStore.get().earnedToday();
        BigDecimal spent = TrackerStore.get().spentToday();
        if (config.showEarned) {
            drawLine(context, "Earned: +" + amount(earned), left, yy, config.positiveColor);
            yy += lineHeight;
        }
        if (config.showSpent) {
            drawLine(context, "Spent: -" + amount(spent), left, yy, config.negativeColor);
            yy += lineHeight;
        }
        if (config.showNet) {
            BigDecimal net = earned.subtract(spent);
            drawLine(context, "Net: " + (net.signum() >= 0 ? "+" : "-") + amount(net.abs()), left, yy,
                    net.signum() >= 0 ? config.positiveColor : config.negativeColor);
            yy += lineHeight;
        }
        if (config.showBalance) {
            String balance = TrackerStore.get().balance();
            String value = "Balance (last seen): unknown";
            if (balance != null) {
                try {
                    value = "Balance (last seen): " + amount(new BigDecimal(balance));
                } catch (NumberFormatException ignored) {
                    value = "Balance (last seen): unknown";
                }
            }
            drawLine(context, value, left, yy, config.textColor);
            yy += lineHeight;
        }
        if (rows > 0) {
            drawLine(context, "RECENT TRANSACTIONS", left, yy, config.textColor);
            yy += lineHeight;
            for (int i = 0; i < rows; i++) {
                Transaction transaction = history.get(i);
                boolean incoming = "IN".equals(transaction.direction);
                String sign = incoming ? "+" : "-";
                String transactionAmount;
                try {
                    transactionAmount = amount(new BigDecimal(transaction.amount));
                } catch (NumberFormatException ignored) {
                    continue;
                }
                String line = TIME.format(Instant.ofEpochMilli(transaction.timestamp)) + " " + sign
                        + transactionAmount + " " + transaction.player;
                drawLine(context, line, left, yy, incoming ? config.positiveColor : config.negativeColor);
                yy += lineHeight;
            }
        }
    }

    private static void drawLine(DrawContext context, String line, int x, int y, int color) {
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, Text.literal(line), x, y, color);
    }

    static void renderPreview(DrawContext context, int x, int y) {
        TrackerConfig config = TrackerStore.get().config();
        float scale = Math.max(0.65f, Math.min(1.8f, config.scale));
        int panelWidth = Math.round(190 * scale);
        int panelHeight = Math.round(65 * scale);
        int colorAlpha = (config.backgroundColor >>> 24) & 0xFF;
        int alpha = Math.round(config.opacity * colorAlpha);
        context.fill(x, y, x + panelWidth, y + panelHeight,
                (alpha << 24) | (config.backgroundColor & 0x00FFFFFF));
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                Text.literal("DONUT PAYMENTS TRACKER"), x + Math.round(7 * scale), y + Math.round(4 * scale),
                config.textColor);
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                Text.literal("Earned: +" + amount(TrackerStore.get().earnedToday())), x + Math.round(7 * scale),
                y + Math.round(17 * scale), config.positiveColor);
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                Text.literal("Spent: -" + amount(TrackerStore.get().spentToday())), x + Math.round(7 * scale),
                y + Math.round(30 * scale), config.negativeColor);
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                Text.literal("Net: " + amount(TrackerStore.get().earnedToday()
                        .subtract(TrackerStore.get().spentToday()))), x + Math.round(7 * scale),
                y + Math.round(43 * scale), config.textColor);
    }

    static String amount(BigDecimal value) {
        BigDecimal abs = value.abs();
        BigDecimal divisor = BigDecimal.ONE;
        String suffix = "";
        if (abs.compareTo(new BigDecimal("1000000000000")) >= 0) {
            divisor = new BigDecimal("1000000000000");
            suffix = "T";
        } else if (abs.compareTo(new BigDecimal("1000000000")) >= 0) {
            divisor = new BigDecimal("1000000000");
            suffix = "B";
        } else if (abs.compareTo(new BigDecimal("1000000")) >= 0) {
            divisor = new BigDecimal("1000000");
            suffix = "M";
        } else if (abs.compareTo(new BigDecimal("1000")) >= 0) {
            divisor = new BigDecimal("1000");
            suffix = "K";
        }
        return value.divide(divisor, 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + suffix;
    }
}
