package dev.donuttracker;

public final class Transaction {
    public long timestamp;
    public String direction;
    public String player;
    public String amount;

    public Transaction() {
    }

    public Transaction(long timestamp, String direction, String player, String amount) {
        this.timestamp = timestamp;
        this.direction = direction;
        this.player = player;
        this.amount = amount;
    }
}
