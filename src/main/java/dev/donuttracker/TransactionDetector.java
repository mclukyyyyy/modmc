package dev.donuttracker;

import net.minecraft.network.chat.Component;

import java.math.BigDecimal;
import java.util.Optional;

final class TransactionDetector {
    private TransactionDetector() {
    }

    static void accept(Component message) {
        Optional<MoneyMessageParser.Result> parsed = MoneyMessageParser.parse(message.getString());
        parsed.ifPresent(result -> {
            if ("BALANCE".equals(result.type())) {
                TrackerStore.get().setBalance(result.amount().toPlainString());
            } else {
                TrackerStore.get().addTransaction(result.type(), result.player(), result.amount().toPlainString());
            }
        });
    }

    static Optional<BigDecimal> parseAmount(String value) {
        return MoneyMessageParser.parseAmount(value);
    }
}
