package com.discordconduit.discord;

import com.discordconduit.DiscordConduitPlugin;
import com.discordconduit.config.BridgeConfig;
import com.discordconduit.link.LinkManager;
import com.discordconduit.security.PermissionService;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.selections.StringSelectMenu;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Handles all Discord slash commands for server control, moderation, and linking.
 */
public class SlashCommandHandler extends ListenerAdapter {

    private final DiscordConduitPlugin plugin;
    private final DiscordBotManager bot;
    private final BridgeConfig config;
    private final PermissionService permissions;
    private final LinkManager linkManager;

    public SlashCommandHandler(
            DiscordConduitPlugin plugin,
            DiscordBotManager bot,
            BridgeConfig config,
            PermissionService permissions,
            LinkManager linkManager
    ) {
        this.plugin = plugin;
        this.bot = bot;
        this.config = config;
        this.permissions = permissions;
        this.linkManager = linkManager;
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        String name = event.getName();
        Member member = event.getMember();

        switch (name) {
            case "link" -> handleLink(event);
            case "unlink" -> handleUnlink(event);
            case "status" -> handleStatus(event, member);
            case "players" -> handlePlayers(event, member);
            case "console" -> handleConsole(event, member);
            case "whitelist" -> handleWhitelist(event, member);
            case "kick" -> handleKick(event, member);
            case "ban" -> handleBan(event, member);
            case "unban" -> handleUnban(event, member);
            case "say" -> handleSay(event, member);
            case "broadcast" -> handleBroadcast(event, member);
            case "plugins" -> handlePlugins(event, member);
            case "worlds" -> handleWorlds(event, member);
            case "playerinfo" -> handlePlayerInfo(event, member);
            case "setup-channels" -> handleSetupChannels(event, member);
            default -> event.reply("Unknown command.").setEphemeral(true).queue();
        }
    }

    private void handleLink(SlashCommandInteractionEvent event) {
        String code = event.getOption("code").getAsString();
        String playerName = linkManager.completeLink(code, event.getUser().getId());
        if (playerName == null) {
            event.reply("Invalid or expired link code. Run `/link` in-game to generate a new code.")
                    .setEphemeral(true).queue();
            return;
        }
        event.reply("Successfully linked your Discord account to Minecraft player **" + playerName + "**!")
                .setEphemeral(true).queue();
    }

    private void handleUnlink(SlashCommandInteractionEvent event) {
        if (linkManager.unlinkByDiscord(event.getUser().getId())) {
            event.reply("Your Minecraft account has been unlinked.").setEphemeral(true).queue();
        } else {
            event.reply("You do not have a linked Minecraft account.").setEphemeral(true).queue();
        }
    }

    private void handleStatus(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canViewInfo(member)) {
            deny(event);
            return;
        }
        event.deferReply().queue();
        Bukkit.getScheduler().runTask(plugin, () ->
                event.getHook().sendMessageEmbeds(bot.buildStatusEmbed())
                        .addActionRow(Button.primary("refresh_status", "Refresh"))
                        .queue()
        );
    }

    private void handlePlayers(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canViewInfo(member)) {
            deny(event);
            return;
        }
        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Collection<? extends Player> online = Bukkit.getOnlinePlayers();
            if (online.isEmpty()) {
                event.getHook().sendMessage("There are currently no players online.").queue();
                return;
            }
            StringSelectMenu.Builder menu = StringSelectMenu.create("player_select")
                    .setPlaceholder("Select a player to inspect or manage");
            StringBuilder list = new StringBuilder();
            int count = 0;
            for (Player p : online) {
                list.append("• **").append(p.getName()).append("** (")
                        .append(p.getWorld().getName()).append(", ")
                        .append(p.getPing()).append("ms)\n");
                if (count < 25) {
                    menu.addOption(p.getName(), p.getUniqueId().toString(),
                            p.getGameMode().name() + " • " + p.getWorld().getName());
                    count++;
                }
            }
            EmbedBuilder eb = new EmbedBuilder()
                    .setTitle("Online Players (" + online.size() + "/" + Bukkit.getMaxPlayers() + ")")
                    .setDescription(list.toString())
                    .setColor(new Color(52, 152, 219));

            event.getHook().sendMessageEmbeds(eb.build())
                    .addActionRow(menu.build())
                    .queue();
        });
    }

    private void handleConsole(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canRunConsole(member)) {
            deny(event);
            return;
        }
        String cmd = event.getOption("command").getAsString().trim();
        if (permissions.isDestructiveCommand(cmd)) {
            String confirmId = bot.registerPendingCommand(cmd);
            event.reply("Confirm destructive command: `" + cmd + "`")
                    .addActionRow(
                            Button.danger("confirm_cmd:" + confirmId, "Confirm & Run"),
                            Button.secondary("cancel_cmd:" + confirmId, "Cancel")
                    )
                    .setEphemeral(true)
                    .queue();
            return;
        }
        bot.executeConsoleCommand(cmd);
        event.reply("Executed console command: `" + cmd + "`").setEphemeral(true).queue();
    }

    private void handleWhitelist(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canModerate(member)) {
            deny(event);
            return;
        }
        String action = event.getOption("action").getAsString().toLowerCase(Locale.ROOT);
        String target = event.getOption("player") != null ? event.getOption("player").getAsString() : null;

        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            switch (action) {
                case "on" -> {
                    Bukkit.setWhitelist(true);
                    event.getHook().sendMessage("Whitelist enabled.").queue();
                }
                case "off" -> {
                    Bukkit.setWhitelist(false);
                    event.getHook().sendMessage("Whitelist disabled.").queue();
                }
                case "list" -> {
                    List<String> names = new ArrayList<>();
                    for (OfflinePlayer op : Bukkit.getWhitelistedPlayers()) {
                        names.add(op.getName() != null ? op.getName() : op.getUniqueId().toString());
                    }
                    event.getHook().sendMessage("Whitelisted (" + names.size() + "): "
                            + (names.isEmpty() ? "_none_" : String.join(", ", names))).queue();
                }
                case "add", "remove" -> {
                    if (target == null || target.isBlank()) {
                        event.getHook().sendMessage("Please provide a player name.").queue();
                        return;
                    }
                    OfflinePlayer op = Bukkit.getOfflinePlayer(target);
                    op.setWhitelisted(action.equals("add"));
                    event.getHook().sendMessage((action.equals("add") ? "Added **" : "Removed **")
                            + target + "** " + (action.equals("add") ? "to" : "from") + " the whitelist.").queue();
                }
                default -> event.getHook().sendMessage("Valid actions: `add`, `remove`, `list`, `on`, `off`.").queue();
            }
        });
    }

    private void handleKick(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canModerate(member)) {
            deny(event);
            return;
        }
        String playerName = event.getOption("player").getAsString();
        String reason = event.getOption("reason") != null
                ? event.getOption("reason").getAsString()
                : "Kicked from Discord by " + member.getEffectiveName();

        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player target = Bukkit.getPlayerExact(playerName);
            if (target == null) {
                event.getHook().sendMessage("Player `" + playerName + "` is not online.").queue();
                return;
            }
            target.kickPlayer(ChatColor.RED + reason);
            event.getHook().sendMessage("Kicked **" + target.getName() + "** (" + reason + ").").queue();
        });
    }

    private void handleBan(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canModerate(member)) {
            deny(event);
            return;
        }
        String playerName = event.getOption("player").getAsString();
        String reason = event.getOption("reason") != null
                ? event.getOption("reason").getAsString()
                : "Banned from Discord by " + member.getEffectiveName();

        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Bukkit.getBanList(BanList.Type.NAME).addBan(playerName, reason, null, member.getEffectiveName());
            Player online = Bukkit.getPlayerExact(playerName);
            if (online != null) {
                online.kickPlayer(ChatColor.RED + "Banned: " + reason);
            }
            event.getHook().sendMessage("Banned **" + playerName + "** (" + reason + ").").queue();
        });
    }

    private void handleUnban(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canModerate(member)) {
            deny(event);
            return;
        }
        String playerName = event.getOption("player").getAsString();
        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Bukkit.getBanList(BanList.Type.NAME).pardon(playerName);
            event.getHook().sendMessage("Unbanned **" + playerName + "**.").queue();
        });
    }

    private void handleSay(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canModerate(member)) {
            deny(event);
            return;
        }
        String msg = event.getOption("message").getAsString();
        Bukkit.getScheduler().runTask(plugin, () ->
                Bukkit.broadcastMessage(ChatColor.GOLD + "[Broadcast] " + ChatColor.WHITE + msg)
        );
        event.reply("Broadcast sent: `" + msg + "`").setEphemeral(true).queue();
    }

    private void handleBroadcast(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canModerate(member)) {
            deny(event);
            return;
        }
        String title = event.getOption("title").getAsString();
        String subtitle = event.getOption("subtitle") != null ? event.getOption("subtitle").getAsString() : "";
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendTitle(ChatColor.GOLD + title, ChatColor.YELLOW + subtitle, 10, 70, 20);
            }
        });
        event.reply("Title broadcast sent to all online players.").setEphemeral(true).queue();
    }

    private void handlePlugins(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canViewInfo(member)) {
            deny(event);
            return;
        }
        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Plugin[] plugins = Bukkit.getPluginManager().getPlugins();
            StringBuilder sb = new StringBuilder();
            for (Plugin p : plugins) {
                sb.append(p.isEnabled() ? "🟢 " : "🔴 ")
                        .append("**").append(p.getName()).append("** `v")
                        .append(p.getDescription().getVersion()).append("`\n");
            }
            String text = sb.toString();
            if (text.length() > 3800) {
                text = text.substring(0, 3800) + "\n...";
            }
            EmbedBuilder eb = new EmbedBuilder()
                    .setTitle("Installed Plugins (" + plugins.length + ")")
                    .setDescription(text)
                    .setColor(new Color(155, 89, 182));
            event.getHook().sendMessageEmbeds(eb.build()).queue();
        });
    }

    private void handleWorlds(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canViewInfo(member)) {
            deny(event);
            return;
        }
        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            List<World> worlds = Bukkit.getWorlds();
            EmbedBuilder eb = new EmbedBuilder()
                    .setTitle("Server Worlds (" + worlds.size() + ")")
                    .setColor(new Color(26, 188, 156));
            for (World w : worlds) {
                String weather = w.hasStorm() ? (w.isThundering() ? "Thunder" : "Rain") : "Clear";
                eb.addField(w.getName(),
                        "Players: " + w.getPlayers().size()
                                + " | Chunks: " + w.getLoadedChunks().length
                                + " | Entities: " + w.getEntityCount()
                                + "\nTime: " + w.getTime() + " | Weather: " + weather,
                        false);
            }
            if (!worlds.isEmpty() && permissions.canModerate(member)) {
                String first = worlds.get(0).getName();
                event.getHook().sendMessageEmbeds(eb.build())
                        .addActionRow(
                                Button.primary("world_day:" + first, "Set Day (" + first + ")"),
                                Button.secondary("world_night:" + first, "Set Night"),
                                Button.success("world_clear:" + first, "Clear Weather")
                        ).queue();
            } else {
                event.getHook().sendMessageEmbeds(eb.build()).queue();
            }
        });
    }

    private void handlePlayerInfo(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canViewInfo(member)) {
            deny(event);
            return;
        }
        String playerName = event.getOption("player").getAsString();
        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player p = Bukkit.getPlayerExact(playerName);
            if (p == null) {
                event.getHook().sendMessage("Player `" + playerName + "` is not online.").queue();
                return;
            }
            event.getHook().sendMessageEmbeds(buildPlayerEmbed(p).build()).queue();
        });
    }

    public static EmbedBuilder buildPlayerEmbed(Player p) {
        int nonEmpty = 0;
        for (ItemStack item : p.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) nonEmpty++;
        }
        return new EmbedBuilder()
                .setTitle("Player: " + p.getName())
                .setThumbnail("https://mc-heads.net/avatar/" + p.getUniqueId() + "/64")
                .setColor(new Color(52, 152, 219))
                .addField("Health", String.format("%.1f / 20.0", p.getHealth()), true)
                .addField("Food", p.getFoodLevel() + " / 20", true)
                .addField("Gamemode", p.getGameMode().name(), true)
                .addField("World", p.getWorld().getName(), true)
                .addField("Coords", String.format("%d, %d, %d",
                        p.getLocation().getBlockX(), p.getLocation().getBlockY(), p.getLocation().getBlockZ()), true)
                .addField("Ping / Level", p.getPing() + "ms / Lv." + p.getLevel(), true)
                .addField("Inventory", nonEmpty + " occupied slots", false);
    }

    private void handleSetupChannels(SlashCommandInteractionEvent event, Member member) {
        if (!permissions.canRunConsole(member) && !member.hasPermission(net.dv8tion.jda.api.Permission.MANAGE_CHANNEL)) {
            deny(event);
            return;
        }
        if (event.getGuild() == null) return;
        event.deferReply(true).queue();
        bot.autoCreateChannels(event.getGuild(), msg -> event.getHook().sendMessage(msg).queue());
    }

    private void deny(SlashCommandInteractionEvent event) {
        event.reply("You do not have permission to use this command.").setEphemeral(true).queue();
    }
}
