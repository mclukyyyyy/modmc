package dev.paytracker;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.Locale;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.function.BiConsumer;

final class TwitchChatClient implements WebSocket.Listener {
    private static final URI IRC_URI = URI.create("wss://irc-ws.chat.twitch.tv:443");
    private final BiConsumer<String, String> joinHandler;
    private volatile WebSocket socket;
    private volatile String channel = "";
    private volatile String status = "Not connected";
    private final StringBuilder fragments = new StringBuilder();

    TwitchChatClient(BiConsumer<String, String> joinHandler) {
        this.joinHandler = joinHandler;
    }

    synchronized void connect(String requestedChannel) {
        String normalized = requestedChannel.trim().replaceFirst("^#", "").toLowerCase(Locale.ROOT);
        if (!normalized.matches("[a-z0-9_]{1,25}")) {
            status = "Enter a valid Twitch channel name";
            return;
        }
        disconnect();
        channel = normalized;
        status = "Connecting…";
        HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(IRC_URI, this)
                .exceptionally(error -> {
                    status = "Connection failed: " + rootMessage(error);
                    return null;
                });
    }

    synchronized void disconnect() {
        WebSocket oldSocket = socket;
        socket = null;
        if (oldSocket != null && !oldSocket.isOutputClosed()) {
            oldSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Reconnecting");
        }
        status = "Not connected";
    }

    String status() {
        return status;
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        socket = webSocket;
        webSocket.request(1);
        webSocket.sendText("PASS SCHMOOPIIE\r\n", true);
        webSocket.sendText("NICK justinfan" + (int) (Math.random() * 1_000_000) + "\r\n", true);
        webSocket.sendText("CAP REQ :twitch.tv/tags twitch.tv/commands\r\n", true);
        webSocket.sendText("JOIN #" + channel + "\r\n", true);
        status = "Listening in #" + channel + " (read-only)";
        WebSocket.Listener.super.onOpen(webSocket);
    }

    @Override
    public synchronized CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        fragments.append(data);
        if (last) {
            String message = fragments.toString();
            fragments.setLength(0);
            for (String line : message.split("\\r?\\n")) handleLine(webSocket, line);
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        if (socket == webSocket) {
            socket = null;
            status = "Disconnected from Twitch chat";
        }
        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        status = "Twitch chat error: " + rootMessage(error);
    }

    private void handleLine(WebSocket webSocket, String line) {
        if (line.startsWith("@")) {
            int tagsEnd = line.indexOf(' ');
            if (tagsEnd < 0) return;
            line = line.substring(tagsEnd + 1);
        }
        if (line.startsWith("PING ")) {
            webSocket.sendText("PONG " + line.substring(5) + "\r\n", true);
            return;
        }
        int prefixEnd = line.indexOf(' ');
        if (!line.startsWith(":") || prefixEnd < 2) return;
        String twitchName = line.substring(1, prefixEnd).split("!", 2)[0];
        int marker = line.indexOf(" PRIVMSG #");
        if (marker < 0) return;
        int bodyMarker = line.indexOf(" :", marker);
        if (bodyMarker < 0) return;
        String body = line.substring(bodyMarker + 2).trim();
        String[] words = body.split("\\s+", 2);
        if (words.length < 2 || !words[0].equalsIgnoreCase("!join")) return;
        if (words.length != 2 || words[1].isBlank()) return;
        String minecraftName = words[1].trim().split("\\s+", 2)[0];
        if (minecraftName.matches("[A-Za-z0-9_]{1,16}")) {
            joinHandler.accept(twitchName, minecraftName);
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null
                ? error.getCause() : error;
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
