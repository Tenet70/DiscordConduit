package com.cordspan.util;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

/**
 * Messaging helpers for in-game feedback.
 */
public final class MsgUtil {

    public static final String PREFIX = ChatColor.DARK_AQUA + "[CordSpan] " + ChatColor.RESET;

    private MsgUtil() {}

    public static void send(CommandSender sender, String message) {
        sender.sendMessage(PREFIX + message);
    }
}
