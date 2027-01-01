package dev.paytracker;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

final class TwitchChatClient implements WebSocket.Listener {
    private static final Logger LOGGER = Logger.getLogger("paytracker");
    private static final URI IRC_URI = URI.create("wss://irc-ws.chat.twitch.tv:443");
    private final BiConsumer<String, String> joinHandler;
    private volatile WebSocket socket;
    private volatile String channel = "";
    private volatile String nickname = "";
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
        status = "Connecting to Twitch chat #" + normalized + "…";
        HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(IRC_URI, this)
                .exceptionally(error -> {
                    if (channel.equals(normalized)) {
                        status = "Twitch connection failed: " + rootMessage(error);
                    }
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

    boolean isListeningTo(String requestedChannel) {
        String normalized = requestedChannel.trim().replaceFirst("^#", "").toLowerCase(Locale.ROOT);
        return channel.equals(normalized) && status.equals("Listening to Twitch chat #" + channel);
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        socket = webSocket;
        webSocket.request(1);
        String joiningChannel = channel;
        nickname = "justinfan" + (int) (Math.random() * 1_000_000);
        status = "Connected; joining Twitch chat #" + joiningChannel + "…";
        send(webSocket, "CAP REQ :twitch.tv/tags twitch.tv/commands");
        send(webSocket, "PASS SCHMOOPIIE");
        send(webSocket, "NICK " + nickname);
        send(webSocket, "JOIN #" + joiningChannel);
        WebSocket.Listener.super.onOpen(webSocket);
    }

    @Override
    public synchronized CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        fragments.append(data);
        if (last) {
            String message = fragments.toString();
            fragments.setLength(0);
            for (String line : message.split("\\r?\\n")) {
                if (!line.isBlank()) {
                    try {
                        handleLine(webSocket, line);
                    } catch (RuntimeException exception) {
                        status = "Could not read Twitch chat message: " + rootMessage(exception);
                        LOGGER.warning(status);
                    }
                }
            }
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        if (socket == webSocket) {
            socket = null;
            status = "Disconnected from Twitch chat (" + statusCode + ")";
        }
        return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        if (socket == webSocket) {
            status = "Twitch chat error: " + rootMessage(error);
            LOGGER.warning(status);
        }
    }

    private void handleLine(WebSocket webSocket, String line) {
        String tags = "";
        if (line.startsWith("@")) {
            int tagsEnd = line.indexOf(' ');
            if (tagsEnd < 0) {
                status = "Received an invalid Twitch chat message";
                return;
            }
            tags = line.substring(1, tagsEnd);
            line = line.substring(tagsEnd + 1);
        }

        IrcMessage message = IrcMessage.parse(line);
        if (message == null) return;
        if (message.command().equals("PING")) {
            String pingToken = message.trailing().isEmpty()
                    ? message.params().getFirst() : message.trailing();
            send(webSocket, "PONG :" + pingToken);
            return;
        }

        switch (message.command()) {
            case "JOIN" -> {
                String joinedChannel = message.params().stream()
                        .filter(target -> target.startsWith("#"))
                        .findFirst().orElse("");
                String nickname = message.prefix().split("!", 2)[0];
                if (joinedChannel.equalsIgnoreCase("#" + channel)
                        && nickname.equalsIgnoreCase(this.nickname)) {
                    status = "Listening to Twitch chat #" + channel;
                }
            }
            case "NOTICE" -> {
                status = "Twitch notice: " + message.trailing();
                LOGGER.warning(status);
            }
            case "001" -> status = "Twitch authenticated read-only connection; joining #" + channel;
            case "RECONNECT" -> {
                status = "Twitch requested a reconnect; press Connect again";
                webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Twitch requested reconnect");
            }
            case "PRIVMSG" -> handleChatMessage(message, tags);
            default -> {
            }
        }
    }

    private void handleChatMessage(IrcMessage message, String tags) {
        if (message.params().size() < 2
                || !message.params().getFirst().equalsIgnoreCase("#" + channel)
                || message.prefix().isBlank()) {
            return;
        }
        String twitchName = message.prefix().split("!", 2)[0];
        String body = message.trailing().trim();
        String[] words = body.split("\\s+", 2);
        if (words.length != 2 || !words[0].equalsIgnoreCase("!join")) return;
        String minecraftName = words[1].trim().split("\\s+", 2)[0];
        if (minecraftName.matches("[A-Za-z0-9_]{1,16}")) {
            LOGGER.info(() -> "Received !join in #" + channel + " from "
                    + twitchName + " (" + minecraftName + "); tags=" + tags);
            joinHandler.accept(twitchName, minecraftName);
        } else {
            LOGGER.info(() -> "Ignored invalid Minecraft username in !join from " + twitchName);
        }
    }

    private void send(WebSocket webSocket, String command) {
        webSocket.sendText(command, true).whenComplete((ignored, error) -> {
            if (error != null && socket == webSocket) {
                status = "Could not send Twitch chat command: " + rootMessage(error);
                LOGGER.warning(status);
            }
        });
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null
                ? error.getCause() : error;
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private record IrcMessage(String prefix, String command, List<String> params, String trailing) {
        private static IrcMessage parse(String line) {
            String remaining = line;
            String prefix = "";
            if (remaining.startsWith(":")) {
                int prefixEnd = remaining.indexOf(' ');
                if (prefixEnd < 0) return null;
                prefix = remaining.substring(1, prefixEnd);
                remaining = remaining.substring(prefixEnd + 1);
            }

            int trailingStart = remaining.indexOf(" :");
            String trailing = "";
            if (trailingStart >= 0) {
                trailing = remaining.substring(trailingStart + 2);
                remaining = remaining.substring(0, trailingStart);
            }
            String trimmed = remaining.trim();
            if (trimmed.isEmpty()) return null;
            String[] parts = trimmed.split("\\s+");
            List<String> params = new ArrayList<>();
            for (int i = 1; i < parts.length; i++) params.add(parts[i]);
            if (trailingStart >= 0) params.add(trailing);
            return new IrcMessage(prefix, parts[0].toUpperCase(Locale.ROOT), params, trailing);
        }
    }
}
