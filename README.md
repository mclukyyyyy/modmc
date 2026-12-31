# Pay Tracker + Giveaways (Fabric, Minecraft 26.3)

A client-side mod written from scratch. It is not Ehxy's mod and the look is not copied from the stream.

## Get the .jar
1. Make a new repository on github.com.
2. Upload everything in this folder, including the hidden `.github` folder. If it does not upload,
   use "Add file > Create new file", name it `.github/workflows/build.yml` and paste that file in.
3. Open the Actions tab and wait for "build". Download `paytracker-jar` from the finished run.
4. Put `paytracker-1.0.0.jar` (not a `-sources` jar) in your `mods` folder, with Fabric Loader and
   Fabric API for 26.3. To build on your own PC instead, use Java 25 and run `gradlew build`.

## Keys and commands
| Key | Action |
| --- | --- |
| J | Menu (Twitch channel, giveaway, gamble, HUD editor) |
| H | Show or hide the HUD |
| K | Gamble: player wins. Press twice to send the /pay |
| N | Gamble: player loses |

Commands: `/pt`, `/pt gamble`, `/pt hud`, `/pt test`, `/pt reset`.

## Giveaways
Press J, type your channel and press Connect. Set prize, minutes and winners, then Start.
Viewers type `!join TheirMinecraftName`: one entry per Twitch account and per Minecraft name.
Press Draw, then Pay (two clicks).

## Gamble tracker
Press J > Gamble, switch it on and set the bet limits and multiplier. Each payment inside the limits
joins a queue. Payments outside them are not queued and are not refunded automatically.

## If payments are not detected
The mod expects `Name paid you $1.5M` and `You paid Name $1.5M`. If your server words it differently,
change `incomingPattern` and `outgoingPattern` in `config/paytracker.json`.
