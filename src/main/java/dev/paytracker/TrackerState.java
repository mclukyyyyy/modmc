package dev.paytracker;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

final class TrackerState {
    private final ArrayDeque<Bet> bets = new ArrayDeque<>();
    private final List<Entry> entries = new ArrayList<>();
    private final Set<String> twitchEntrants = new HashSet<>();
    private final Set<String> minecraftEntrants = new HashSet<>();
    private Instant giveawayEndsAt;
    private List<Entry> winners = List.of();
    private Bet pendingPayout;
    private boolean payoutArmed;
    private String latestPayment = "No payments detected yet";

    synchronized void recordPayment(String player, double amount, TrackerConfig config) {
        latestPayment = String.format(Locale.ROOT, "%s paid $%,.2f", player, amount);
        if (config.gambleEnabled && amount >= config.minimumBet
                && (config.maximumBet <= 0 || amount <= config.maximumBet)) {
            bets.addLast(new Bet(player, amount));
        }
    }

    synchronized void recordOutgoing(String player, double amount) {
        latestPayment = String.format(Locale.ROOT, "Paid %s $%,.2f", player, amount);
    }

    synchronized String latestPayment() {
        return latestPayment;
    }

    synchronized int betCount() {
        return bets.size();
    }

    synchronized Bet nextBet() {
        return bets.peekFirst();
    }

    synchronized String nextBetLabel() {
        Bet next = bets.peekFirst();
        return next == null ? "Queue is empty" : String.format(Locale.ROOT, "%s — $%,.2f", next.player(), next.amount());
    }

    synchronized Bet armOrConfirmWinner() {
        Bet next = bets.peekFirst();
        if (next == null) return null;
        if (!payoutArmed || pendingPayout != next) {
            pendingPayout = next;
            payoutArmed = true;
            return null;
        }
        bets.removeFirst();
        pendingPayout = null;
        payoutArmed = false;
        return next;
    }

    synchronized Bet loseNext() {
        payoutArmed = false;
        pendingPayout = null;
        return bets.pollFirst();
    }

    synchronized void startGiveaway(int minutes) {
        entries.clear();
        twitchEntrants.clear();
        minecraftEntrants.clear();
        winners = List.of();
        giveawayEndsAt = Instant.now().plus(Duration.ofMinutes(Math.max(1, minutes)));
    }

    synchronized boolean joinGiveaway(String twitchName, String minecraftName) {
        if (giveawayEndsAt == null || !Instant.now().isBefore(giveawayEndsAt)) return false;
        String twitchKey = twitchName.toLowerCase(Locale.ROOT);
        String minecraftKey = minecraftName.toLowerCase(Locale.ROOT);
        if (!twitchEntrants.add(twitchKey)) return false;
        if (!minecraftEntrants.add(minecraftKey)) {
            twitchEntrants.remove(twitchKey);
            return false;
        }
        entries.add(new Entry(twitchName, minecraftName));
        return true;
    }

    synchronized int entryCount() {
        return entries.size();
    }

    synchronized String giveawayStatus() {
        if (giveawayEndsAt == null) return "Giveaway is stopped";
        long seconds = Duration.between(Instant.now(), giveawayEndsAt).getSeconds();
        if (seconds <= 0) return "Giveaway ended — draw a winner";
        return "Giveaway open — " + entries.size() + " entries, " + (seconds / 60) + "m left";
    }

    synchronized List<Entry> drawWinners(int winnerCount) {
        ArrayList<Entry> pool = new ArrayList<>(entries);
        ArrayList<Entry> selected = new ArrayList<>();
        while (!pool.isEmpty() && selected.size() < Math.max(1, winnerCount)) {
            selected.add(pool.remove(ThreadLocalRandom.current().nextInt(pool.size())));
        }
        winners = List.copyOf(selected);
        giveawayEndsAt = null;
        return winners;
    }

    synchronized List<Entry> winners() {
        return winners;
    }

    record Bet(String player, double amount) {
    }

    record Entry(String twitchName, String minecraftName) {
    }
}
