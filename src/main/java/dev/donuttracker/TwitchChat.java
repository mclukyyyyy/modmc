package dev.donuttracker;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.Locale;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TwitchChat {
    private static final URI IRC_URI = URI.create("wss://irc-ws.chat.twitch.tv:443");
    private static final Pattern JOIN_MESSAGE = Pattern.compile(
            "^:([^! ]+)!.* PRIVMSG #([A-Za-z0-9_]+) :!join\\s+([A-Za-z0-9_]{1,16})\\s*$",
            Pattern.CASE_INSENSITIVE);
    private final Giveaway giveaway;
    private final AtomicReference<String> status = new AtomicReference<>("Disconnected");
    private WebSocket socket;
    private volatile long generation;

    public TwitchChat(Giveaway giveaway) {
        this.giveaway = giveaway;
    }

    public synchronized boolean connect(String requestedChannel) {
        String cleanChannel = requestedChannel.trim().replaceFirst("^#", "");
        if (!cleanChannel.matches("[A-Za-z0-9_]{1,25}")) {
            status.set("Enter a valid Twitch channel name");
            return false;
        }
        String token = System.getenv("DONUT_TWITCH_OAUTH");
        if (token == null || token.isBlank()) {
            status.set("Set DONUT_TWITCH_OAUTH, then restart Minecraft");
            return false;
        }
        token = token.trim();
        if (token.regionMatches(true, 0, "oauth:", 0, 6)) {
            token = token.substring(6);
        }
        if (token.isBlank() || token.chars().anyMatch(Character::isWhitespace)) {
            status.set("The Twitch credential is invalid");
            return false;
        }
        String login = System.getenv("DONUT_TWITCH_NICK");
        if (login == null || !login.matches("[A-Za-z0-9_]{1,25}")) {
            status.set("Set DONUT_TWITCH_NICK to the credential's Twitch login");
            return false;
        }
        disconnect();
        String targetChannel = cleanChannel.toLowerCase(Locale.ROOT);
        long connectionId = ++generation;
        status.set("Connecting…");
        String authToken = token;
        String authLogin = login.toLowerCase(Locale.ROOT);
        HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(IRC_URI, new WebSocket.Listener() {
            private final StringBuilder pending = new StringBuilder();

            @Override
            public void onOpen(WebSocket webSocket) {
                synchronized (TwitchChat.this) {
                    if (connectionId != generation) {
                        webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Superseded");
                        return;
                    }
                    socket = webSocket;
                }
                send(webSocket, "CAP REQ :twitch.tv/tags twitch.tv/commands");
                send(webSocket, "PASS oauth:" + authToken);
                send(webSocket, "NICK " + authLogin);
                send(webSocket, "JOIN #" + targetChannel);
                status.set("Authenticating with Twitch");
                webSocket.request(1);
            }

            @Override
            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                pending.append(data);
                if (last) {
                    String[] lines = pending.toString().split("\\r?\\n");
                    pending.setLength(0);
                    if (connectionId == generation) {
                        for (String line : lines) handleLine(webSocket, targetChannel, line);
                    }
                }
                webSocket.request(1);
                return CompletableFuture.completedFuture(null);
            }

            @Override
            public CompletionStage<?> onClose(WebSocket webSocket, int code, String reason) {
                if (connectionId == generation) status.set("Disconnected from Twitch");
                return CompletableFuture.completedFuture(null);
            }

            @Override
            public void onError(WebSocket webSocket, Throwable error) {
                if (connectionId == generation) status.set("Twitch connection error");
            }
        }).exceptionally(error -> {
            if (connectionId == generation) status.set("Could not connect to Twitch");
            return null;
        });
        return true;
    }

    private void handleLine(WebSocket webSocket, String targetChannel, String line) {
        if (line.startsWith("PING ")) {
            send(webSocket, "PONG " + line.substring(5));
            return;
        }
        if (line.contains(" 001 ")) {
            status.set("Connected to #" + targetChannel);
            return;
        }
        String lowerLine = line.toLowerCase(Locale.ROOT);
        if (lowerLine.contains(" notice ") && lowerLine.contains("login authentication failed")) {
            status.set("Twitch rejected the credential");
            return;
        }
        Matcher matcher = JOIN_MESSAGE.matcher(line);
        if (matcher.matches() && matcher.group(2).equalsIgnoreCase(targetChannel)) {
            giveaway.add(matcher.group(1), matcher.group(3));
        }
    }

    private static void send(WebSocket webSocket, String line) {
        webSocket.sendText(line + "\r\n", true);
    }

    public synchronized void disconnect() {
        generation++;
        WebSocket oldSocket = socket;
        socket = null;
        if (oldSocket != null) {
            oldSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Disconnected");
        }
        status.set("Disconnected");
    }

    public String status() {
        return status.get();
    }
}
