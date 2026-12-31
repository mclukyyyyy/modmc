package dev.donuttracker;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MoneyMessageParser {
    private static final String AMOUNT = "\\$?([0-9][0-9,]*(?:\\.[0-9]+)?\\s*[KMBT]?)";
    private static final Pattern INCOMING_PAID = Pattern.compile(
            "^([A-Za-z0-9_]{1,16}) paid you " + AMOUNT + "$", Pattern.CASE_INSENSITIVE);
    private static final Pattern INCOMING_RECEIVED = Pattern.compile(
            "^You received " + AMOUNT + " from ([A-Za-z0-9_]{1,16})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OUTGOING_PAID = Pattern.compile(
            "^You paid ([A-Za-z0-9_]{1,16}) " + AMOUNT + "$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OUTGOING_SENT = Pattern.compile(
            "^You sent " + AMOUNT + " to ([A-Za-z0-9_]{1,16})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BALANCE = Pattern.compile(
            "^(?:Balance: |Your balance is )" + AMOUNT + "$", Pattern.CASE_INSENSITIVE);

    private MoneyMessageParser() {
    }

    public static Optional<Result> parse(String message) {
        String line = message.trim();
        Matcher matcher = BALANCE.matcher(line);
        if (matcher.matches()) return result("BALANCE", "", matcher.group(1));
        matcher = INCOMING_PAID.matcher(line);
        if (matcher.matches()) return result("IN", matcher.group(1), matcher.group(2));
        matcher = INCOMING_RECEIVED.matcher(line);
        if (matcher.matches()) return result("IN", matcher.group(2), matcher.group(1));
        matcher = OUTGOING_PAID.matcher(line);
        if (matcher.matches()) return result("OUT", matcher.group(1), matcher.group(2));
        matcher = OUTGOING_SENT.matcher(line);
        if (matcher.matches()) return result("OUT", matcher.group(2), matcher.group(1));
        return Optional.empty();
    }

    public static Optional<BigDecimal> parseAmount(String value) {
        String normalized = value.replace("$", "").replace(",", "").replaceAll("\\s+", "")
                .toUpperCase(Locale.ROOT);
        BigDecimal multiplier = BigDecimal.ONE;
        if (!normalized.isEmpty()) {
            char suffix = normalized.charAt(normalized.length() - 1);
            multiplier = switch (suffix) {
                case 'K' -> BigDecimal.valueOf(1_000L);
                case 'M' -> BigDecimal.valueOf(1_000_000L);
                case 'B' -> BigDecimal.valueOf(1_000_000_000L);
                case 'T' -> BigDecimal.valueOf(1_000_000_000_000L);
                default -> BigDecimal.ONE;
            };
            if (suffix == 'K' || suffix == 'M' || suffix == 'B' || suffix == 'T') {
                normalized = normalized.substring(0, normalized.length() - 1);
            }
        }
        try {
            BigDecimal amount = new BigDecimal(normalized).multiply(multiplier);
            return amount.signum() > 0 ? Optional.of(amount) : Optional.empty();
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    private static Optional<Result> result(String type, String player, String amount) {
        return parseAmount(amount).map(value -> new Result(type, player, value));
    }

    public record Result(String type, String player, BigDecimal amount) {
    }
}
