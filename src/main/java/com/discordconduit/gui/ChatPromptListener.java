package com.discordconduit.gui;

import com.discordconduit.DiscordConduitPlugin;
import com.discordconduit.config.BridgeConfig;
import com.discordconduit.discord.DiscordBotManager;
import com.discordconduit.util.MsgUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Captures private chat input for GUI setup fields (token, IDs, patterns)
 * without leaking sensitive values to public chat.
 */
public class ChatPromptListener implements Listener {

    public enum PromptType {
        TOKEN,
        GUILD_ID,
        CHANNEL_CONSOLE,
        CHANNEL_CHAT,
        CHANNEL_ALERTS,
        CHANNEL_STATUS,
        ROLE_ADMIN,
        ROLE_MOD,
        ROLE_HELPER,
        IGNORED_PATTERN
    }

    private record PromptSession(PromptType type, BridgeGuiHolder.Page returnPage) {}

    private final DiscordConduitPlugin plugin;
    private final BridgeConfig config;
    private final DiscordBotManager bot;
    private final GuiManager gui;
    private final Map<UUID, PromptSession> sessions = new ConcurrentHashMap<>();

    public ChatPromptListener(
            DiscordConduitPlugin plugin,
            BridgeConfig config,
            DiscordBotManager bot,
            GuiManager gui
    ) {
        this.plugin = plugin;
        this.config = config;
        this.bot = bot;
        this.gui = gui;
    }

    public void ask(Player player, PromptType type, BridgeGuiHolder.Page returnPage, String prompt) {
        sessions.put(player.getUniqueId(), new PromptSession(type, returnPage));
        player.closeInventory();
        MsgUtil.send(player, ChatColor.YELLOW + prompt);
    }

    public boolean hasSession(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        PromptSession session = sessions.remove(player.getUniqueId());
        if (session == null) return;

        event.setCancelled(true);
        String input = event.getMessage().trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (input.equalsIgnoreCase("cancel")) {
                MsgUtil.send(player, ChatColor.GRAY + "Cancelled.");
                gui.openPage(player, session.returnPage());
                return;
            }

            switch (session.type()) {
                case TOKEN -> {
                    config.setToken(input);
                    MsgUtil.send(player, ChatColor.GREEN + "Bot token saved! Reconnecting...");
                    bot.connect();
                }
                case GUILD_ID -> {
                    config.setGuildId(input);
                    bot.registerSlashCommands();
                    MsgUtil.send(player, ChatColor.GREEN + "Guild ID saved & slash commands synced.");
                }
                case CHANNEL_CONSOLE -> config.setChannelId("console", input);
                case CHANNEL_CHAT -> config.setChannelId("chat", input);
                case CHANNEL_ALERTS -> config.setChannelId("alerts", input);
                case CHANNEL_STATUS -> config.setChannelId("status", input);
                case ROLE_ADMIN -> config.addRoleId("admin", input);
                case ROLE_MOD -> config.addRoleId("mod", input);
                case ROLE_HELPER -> config.addRoleId("helper", input);
                case IGNORED_PATTERN -> config.addIgnoredPattern(input);
            }

            if (session.type() != PromptType.TOKEN && session.type() != PromptType.GUILD_ID) {
                MsgUtil.send(player, ChatColor.GREEN + "Updated setting!");
            }
            gui.openPage(player, session.returnPage());
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }
}
