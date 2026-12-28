package com.discordconduit.command;

import com.discordconduit.link.LinkManager;
import com.discordconduit.util.MsgUtil;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Generates a 6-digit verification code for linking Minecraft <-> Discord.
 */
public class LinkCommand implements CommandExecutor {

    private final LinkManager linkManager;

    public LinkCommand(LinkManager linkManager) {
        this.linkManager = linkManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            MsgUtil.send(sender, ChatColor.RED + "Only players can run /link.");
            return true;
        }
        String existing = linkManager.getDiscordId(player.getUniqueId());
        if (existing != null) {
            MsgUtil.send(player, ChatColor.GREEN + "Your account is already linked to Discord ID " + existing + ".");
            return true;
        }
        String code = linkManager.createLinkCode(player.getUniqueId(), player.getName());
        MsgUtil.send(player, ChatColor.AQUA + "Run " + ChatColor.YELLOW + "/link " + code
                + ChatColor.AQUA + " in Discord within 5 minutes to link your account!");
        return true;
    }
}
