# DiscordConduit

A standalone Spigot/Paper 1.21+ Discord bridge with a live console, full Discord slash commands, interactive buttons/menus/modals, account linking, and an in-game Chest GUI setup menu.

## Features
- **Live Discord Console**: Streams server logs via Log4j2 in rate-limit-safe batches with ANSI stripping, IP/token redaction, log-level filtering, and ignored-pattern rules. Type commands directly in the console channel to execute them.
- **In-Game GUI Setup (`/discordconduit` / `/dc` / `/db`)**: Configure your bot token (via private chat prompt), Guild ID, channel bindings, feature toggles, role permissions, and console filters without editing YAML.
- **Auto-Create Channels**: One-click button in the GUI (or `/setup-channels` in Discord) creates `#mc-console`, `#mc-chat`, `#mc-alerts`, and `#mc-status` under a `Minecraft Bridge` category.
- **Two-Way Chat & Event Embeds**: Server chat, join/quit, deaths, advancements, server start/stop, and an auto-updating live status board.
- **Full Discord Control**:
  - `/status` (TPS, MSPT, RAM, uptime, online count + Refresh button)
  - `/players` (dropdown player selector with Heal, Feed, Toggle Creative, Inventory, Kick, Ban)
  - `/console <command>` (with confirmation buttons for destructive commands like `stop`, `op`, `ban-ip`, `lp`)
  - `/whitelist <add|remove|list|on|off>`, `/kick`, `/ban`, `/unban`
  - `/say`, `/broadcast`, `/plugins`, `/worlds` (with Day/Night/Clear Weather buttons), `/playerinfo`
  - `/link <code>` & `/unlink` (6-digit code via `/link` in-game)

## Build
```bash
./gradlew build
```
The shaded jar is output to `build/libs/DiscordConduit-1.0.0.jar`.

## Setup
1. Drop `DiscordConduit-1.0.0.jar` into your Paper/Spigot `plugins/` folder and start the server.
2. Enable **Message Content Intent** and **Server Members Intent** in the Discord Developer Portal for your bot.
3. Run `/discordconduit` in-game to paste your bot token and bind/auto-create channels.
