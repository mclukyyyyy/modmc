# Pay Tracker + Giveaways (Fabric, Minecraft 26.3)

A client-side mod written from scratch. It is not Ehxy's mod and the look is not copied from the stream.

## Get the .jar
Build the project with Java 25 and Gradle by running `gradle build`. The resulting mod jar is in
`build/libs/`. Install it with Fabric Loader and Fabric API for Minecraft 26.3. The GitHub Actions
workflow also builds the jar on each push and provides it as the `paytracker-jar` artifact.

## Keys
| Key | Action |
| --- | --- |
| J | Menu (Twitch channel, giveaway, gamble, HUD editor) |
| H | Show or hide the HUD |
| K | Gamble: player wins. Press twice to send the /pay |
| N | Gamble: player loses |

## Giveaways
Press J, enter your Twitch channel, and press Connect. Set the prize description, duration, and
winner count, then wait for the screen to say it is listening to the selected channel before
pressing Start giveaway. Viewers type `!join TheirMinecraftName` in that channel. A recent valid
entry appears in a green HUD popup for eight seconds. The connection is read-only and anonymous; it
does not send messages to Twitch. Each Twitch account and Minecraft username can enter once per
giveaway. Press Draw to select winners. The prize is a description for the streamer; award it
manually in-game. Twitch connection or IRC notice errors are shown in the menu.

## Gamble tracker
Press J, switch Gamble on, and set the payment limits and payout multiplier. Matching incoming
payments inside those limits join a FIFO queue. A max bet of `0` means no upper limit. Press K once
to arm a win and again to send the server command `/pay <player> <amount>`. Press N to remove the
next queued payment as a loss. Payments outside the configured limits are tracked but are not queued
or refunded automatically.

## If payments are not detected
The mod looks for `Name paid you $1.5M` and `You paid Name $1.5M` in game chat. If the server uses
different wording, update `incomingPattern` and `outgoingPattern` in `config/paytracker.json`.
The configured regular expressions must capture player name in group 1, amount in group 2, and
optionally a K/M/B suffix in group 3. Giveaways and payments require the Twitch connection and
Minecraft server chat to be reachable, respectively.
