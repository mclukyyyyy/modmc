package dev.donuttracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public final class TrackerStore {
    private static final Logger LOGGER = LoggerFactory.getLogger("DonutPaymentsTracker");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIRECTORY = FabricLoader.getInstance().getConfigDir()
            .resolve("donut-payments-tracker");
    private static final Path FILE = DIRECTORY.resolve("data.json");
    private static final TrackerStore INSTANCE = load();

    private TrackerConfig config = new TrackerConfig();
    private List<Transaction> transactions = new ArrayList<>();
    private long periodStart = System.currentTimeMillis();
    private String balance;
    private long balanceTimestamp;

    private TrackerStore() {
    }

    public static TrackerStore get() {
        return INSTANCE;
    }

    public synchronized TrackerConfig config() {
        return config;
    }

    public synchronized List<Transaction> transactions() {
        return List.copyOf(transactions);
    }

    public synchronized String balance() {
        return balance;
    }

    public synchronized void setBalance(String amount) {
        balance = amount;
        balanceTimestamp = System.currentTimeMillis();
        save();
    }

    public synchronized long balanceTimestamp() {
        return balanceTimestamp;
    }

    public synchronized void addTransaction(String direction, String player, String amount) {
        transactions.add(0, new Transaction(System.currentTimeMillis(), direction, player, amount));
        save();
    }

    public synchronized BigDecimal earnedToday() {
        return totalFor("IN");
    }

    public synchronized BigDecimal spentToday() {
        return totalFor("OUT");
    }

    private BigDecimal totalFor(String direction) {
        long start = Math.max(periodStart, LocalDate.now().atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli());
        BigDecimal sum = BigDecimal.ZERO;
        for (Transaction transaction : transactions) {
            if (transaction.timestamp >= start && direction.equals(transaction.direction)) {
                try {
                    sum = sum.add(new BigDecimal(transaction.amount));
                } catch (NumberFormatException ignored) {
                    LOGGER.warn("Ignoring invalid stored transaction amount");
                }
            }
        }
        return sum;
    }

    public synchronized void resetPeriod() {
        periodStart = System.currentTimeMillis();
        save();
    }

    public synchronized void save() {
        try {
            Files.createDirectories(DIRECTORY);
            Path temp = DIRECTORY.resolve("data.json.tmp");
            Files.writeString(temp, GSON.toJson(this));
            try {
                Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicMoveFailure) {
                Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            LOGGER.error("Could not save local tracker data", exception);
        }
    }

    private static TrackerStore load() {
        TrackerStore store = new TrackerStore();
        if (!Files.isRegularFile(FILE)) {
            return store;
        }
        try {
            TrackerStore saved = GSON.fromJson(Files.readString(FILE), TrackerStore.class);
            if (saved != null) {
                if (saved.config != null) store.config = saved.config;
                if (saved.transactions != null) store.transactions = saved.transactions;
                store.periodStart = Math.max(0, saved.periodStart);
                store.balance = saved.balance;
                store.balanceTimestamp = saved.balanceTimestamp;
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not load local tracker data; using defaults", exception);
        }
        return store;
    }
}
