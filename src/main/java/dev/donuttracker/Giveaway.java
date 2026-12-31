package dev.donuttracker;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Giveaway {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final List<Entry> entries = new ArrayList<>();
    private final Set<String> twitchNames = new HashSet<>();
    private final Set<String> minecraftNames = new HashSet<>();
    private boolean accepting;
    private String winner = "";

    public synchronized void start() {
        winner = "";
        accepting = true;
    }

    public synchronized void stop() {
        accepting = false;
    }

    public synchronized void reset() {
        accepting = false;
        winner = "";
        entries.clear();
        twitchNames.clear();
        minecraftNames.clear();
    }

    public synchronized boolean add(String twitchName, String minecraftName) {
        if (!accepting || !minecraftName.matches("[A-Za-z0-9_]{1,16}")) return false;
        String twitchKey = twitchName.toLowerCase(Locale.ROOT);
        String minecraftKey = minecraftName.toLowerCase(Locale.ROOT);
        if (!twitchNames.add(twitchKey)) return false;
        if (!minecraftNames.add(minecraftKey)) {
            twitchNames.remove(twitchKey);
            return false;
        }
        entries.add(new Entry(twitchName, minecraftName));
        return true;
    }

    public synchronized boolean remove(int index) {
        if (index < 0 || index >= entries.size()) return false;
        Entry removed = entries.remove(index);
        twitchNames.remove(removed.twitchName.toLowerCase(Locale.ROOT));
        minecraftNames.remove(removed.minecraftName.toLowerCase(Locale.ROOT));
        return true;
    }

    public synchronized String draw() {
        accepting = false;
        if (entries.isEmpty()) {
            winner = "";
        } else {
            winner = entries.get(RANDOM.nextInt(entries.size())).minecraftName;
        }
        return winner;
    }

    public synchronized List<Entry> entries() {
        return List.copyOf(entries);
    }

    public synchronized boolean accepting() {
        return accepting;
    }

    public synchronized String winner() {
        return winner;
    }

    public record Entry(String twitchName, String minecraftName) {
    }
}
