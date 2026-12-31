package dev.paytracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

final class TrackerConfig {
    private static final Logger LOGGER = Logger.getLogger("paytracker");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("paytracker.json");

    String channel = "";
    String prize = "";
    String incomingPattern = "(?i)([A-Za-z0-9_]{1,16}) paid you \\$([0-9,.]+)([KMB]?)";
    String outgoingPattern = "(?i)You paid ([A-Za-z0-9_]{1,16}) \\$([0-9,.]+)([KMB]?)";
    double minimumBet = 0.0;
    double maximumBet = 0.0;
    double payoutMultiplier = 2.0;
    int giveawayMinutes = 5;
    int giveawayWinnerCount = 1;
    boolean gambleEnabled;
    boolean hudVisible = true;

    static TrackerConfig load() {
        TrackerConfig config = new TrackerConfig();
        if (!Files.exists(PATH)) return config;

        try {
            JsonObject json = GSON.fromJson(Files.readString(PATH), JsonObject.class);
            if (json == null) return config;
            config.channel = stringValue(json, "channel", config.channel);
            config.prize = stringValue(json, "prize", config.prize);
            config.incomingPattern = stringValue(json, "incomingPattern", config.incomingPattern);
            config.outgoingPattern = stringValue(json, "outgoingPattern", config.outgoingPattern);
            config.minimumBet = numberValue(json, "minimumBet", config.minimumBet);
            config.maximumBet = numberValue(json, "maximumBet", config.maximumBet);
            config.payoutMultiplier = numberValue(json, "payoutMultiplier", config.payoutMultiplier);
            config.giveawayMinutes = intValue(json, "giveawayMinutes", config.giveawayMinutes);
            config.giveawayWinnerCount = intValue(json, "giveawayWinnerCount", config.giveawayWinnerCount);
            config.gambleEnabled = booleanValue(json, "gambleEnabled", config.gambleEnabled);
            config.hudVisible = booleanValue(json, "hudVisible", config.hudVisible);
            return config;
        } catch (IOException | RuntimeException exception) {
            LOGGER.log(Level.WARNING, "Could not load config at " + PATH, exception);
            return config;
        }
    }

    void save() {
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson(this));
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Could not save config at " + PATH, exception);
        }
    }

    private static String stringValue(JsonObject json, String key, String fallback) {
        return json.has(key) && json.get(key).isJsonPrimitive()
                ? json.get(key).getAsString() : fallback;
    }

    private static double numberValue(JsonObject json, String key, double fallback) {
        try {
            return json.has(key) ? json.get(key).getAsDouble() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static int intValue(JsonObject json, String key, int fallback) {
        try {
            return json.has(key) ? json.get(key).getAsInt() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static boolean booleanValue(JsonObject json, String key, boolean fallback) {
        try {
            return json.has(key) ? json.get(key).getAsBoolean() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }
}
