package com.discordconduit.command;

import com.discordconduit.config.BridgeConfig;
import com.discordconduit.discord.DiscordBotManager;
import com.discordconduit.gui.GuiManager;
import com.discordconduit.util.MsgUtil;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Handles /discordconduit (GUI opener and admin subcommands).
 */
public class DiscordConduitCommand implements CommandExecutor, TabCompleter {

    private final BridgeConfig config;
    private final DiscordBotManager bot;
    private final GuiManager gui;

    public DiscordConduitCommand(BridgeConfig config, DiscordBotManager bot, GuiManager gui) {
        this.config = config;
        this.bot = bot;
        this.gui = gui;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                MsgUtil.send(sender, "Status: " + bot.getStatusText() + " | Use /db reload|reconnect|status");
                return true;
            }
            gui.openMain(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                config.reload();
                MsgUtil.send(sender, ChatColor.GREEN + "Reloaded config.yml.");
            }
            case "reconnect" -> {
                MsgUtil.send(sender, ChatColor.AQUA + "Reconnecting Discord bot...");
                bot.connect();
            }
            case "status" -> {
                MsgUtil.send(sender, ChatColor.AQUA + "Bot: " + ChatColor.WHITE + bot.getBotTag()
                        + ChatColor.GRAY + " | Status: " + ChatColor.WHITE + bot.getStatusText()
                        + ChatColor.GRAY + " | Ping: " + ChatColor.WHITE + bot.getGatewayPing() + "ms");
            }
            default -> MsgUtil.send(sender, ChatColor.YELLOW + "Usage: /discordconduit [reload|reconnect|status]");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("reload", "reconnect", "status");
        }
        return List.of();
    }
}
