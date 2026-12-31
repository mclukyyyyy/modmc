# Donut Payments Tracker

A client-side Fabric mod for Minecraft 26.3. It tracks only transactions that can be identified
from explicit server chat messages, shows a draggable HUD, and provides an optional Twitch chat
giveaway interface. It does not issue commands, send chat, or automate payments.

## Build and install

Use Java 25, Gradle 9.2.1, and Fabric Loader/Fabric API for Minecraft 26.3. Run `gradle build`; the
mod JAR is written to `build/libs/donut-payments-tracker-1.0.0.jar`. Install that JAR in the
Minecraft `mods` folder alongside Fabric API.

The Gradle wrapper JAR is normally included as `gradle/wrapper/gradle-wrapper.jar`. If it is not
present in your checkout, install Gradle 9.2+ and run `gradle build` from the project directory.

## Using the mod

Press **P** to open settings (the key is rebindable from Minecraft Controls). Drag the HUD to move
it. The settings screen includes live colour previews, visibility options, scale, opacity, and HUD
element toggles. Transaction history and settings are stored locally in
`.minecraft/config/donut-payments-tracker/`.

The tracker recognizes only explicit messages such as `Name paid you $1.5M`, `You paid Name $1.5M`,
`You received $1.5M from Name`, and `You sent $1.5M to Name`. It will not infer a transaction from
an unexplained balance change. Balance is displayed only when an explicit `Balance: $...` or
`Your balance is $...` message is received. Unsupported server wording means the relevant data
will remain unknown rather than being guessed. **Reset day** starts a new local tracking period.

## Twitch giveaways

Set `DONUT_TWITCH_OAUTH` and `DONUT_TWITCH_NICK` in the environment before launching Minecraft:
the first is a Twitch chat OAuth credential with chat read access, and the second is the Twitch
login name associated with it. Then enter your Twitch channel name in the giveaway tab and connect.
The token is never written to mod configuration or logs and is not displayed in the UI.
Use a dedicated least-privilege Twitch credential and revoke it when no longer needed. Twitch
connection uses TLS WebSocket IRC. Viewers enter with `!join MinecraftName`; duplicate Twitch
accounts and duplicate Minecraft names are rejected. The mod does not post to Twitch.

The participant list is in-memory and is cleared when the giveaway is reset or the game closes.
Drawing a winner only displays the result; it does not contact Twitch or send an in-game payment.

## Large-payment reminder

When the player submits a `/pay` command meeting the configured threshold, the mod cancels that
submission and displays its parsed amount/recipient for review. **Confirm** only dismisses the
reminder; it never resends the command. To proceed, the player must manually type and send the
command again. If a command cannot be parsed reliably, it is left untouched and no reminder is
shown. This relies on Fabric's outgoing-command event and cannot protect payment actions initiated
by other mods, macros, or interfaces that bypass that event.

## Troubleshooting

- **No transaction appears:** check the server's exact chat wording. Only the documented explicit
  formats are accepted; no money is fabricated. Restarting the game is not required after a reset.
- **Twitch won't connect:** verify the channel name, `DONUT_TWITCH_OAUTH`, credential scopes, and
  network access to `wss://irc-ws.chat.twitch.tv:443`. Restart Minecraft after changing the
  environment variable. The token is intentionally not editable in the GUI.
- **No payment reminder:** only a well-formed `/pay <player> <amount>` submitted through the normal
  client command flow can be checked. The mod cannot intercept actions from other mods or server
  interfaces.
