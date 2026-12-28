package com.discordconduit.gui;

import com.discordconduit.config.BridgeConfig;
import com.discordconduit.discord.DiscordBotManager;
import com.discordconduit.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds and opens all in-game Chest GUI setup menus.
 */
public class GuiManager {

    private final BridgeConfig config;
    private final DiscordBotManager bot;

    public GuiManager(BridgeConfig config, DiscordBotManager bot) {
        this.config = config;
        this.bot = bot;
    }

    public void openPage(Player player, BridgeGuiHolder.Page page) {
        switch (page) {
            case MAIN -> openMain(player);
            case CHANNELS -> openChannels(player);
            case FEATURES -> openFeatures(player);
            case ROLES -> openRoles(player);
            case CONSOLE_FILTERS -> openConsoleFilters(player);
            case TOOLS -> openTools(player);
        }
    }

    public void openMain(Player player) {
        BridgeGuiHolder holder = new BridgeGuiHolder(BridgeGuiHolder.Page.MAIN);
        Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_AQUA + "DiscordConduit Setup");
        holder.setInventory(inv);
        fillGlass(inv);

        boolean connected = bot.isConnected();
        inv.setItem(4, new ItemBuilder(connected ? Material.EMERALD_BLOCK : Material.REDSTONE_BLOCK)
                .name((connected ? ChatColor.GREEN + "Bot Connected" : ChatColor.RED + "Bot Disconnected"))
                .lore(
                        ChatColor.GRAY + "Status: " + ChatColor.WHITE + bot.getStatusText(),
                        ChatColor.GRAY + "Bot Tag: " + ChatColor.WHITE + bot.getBotTag(),
                        ChatColor.GRAY + "Ping: " + ChatColor.WHITE + (bot.getGatewayPing() >= 0 ? bot.getGatewayPing() + "ms" : "N/A"),
                        "",
                        ChatColor.YELLOW + "Left-Click: Reconnect",
                        ChatColor.RED + "Right-Click: Disconnect"
                ).build());

        inv.setItem(10, new ItemBuilder(Material.NAME_TAG)
                .name(ChatColor.AQUA + "Bot Token")
                .lore(
                        ChatColor.GRAY + "Current: " + ChatColor.WHITE + config.getMaskedToken(),
                        "",
                        ChatColor.YELLOW + "Click to set token (private chat)"
                ).build());

        inv.setItem(11, new ItemBuilder(Material.COMPASS)
                .name(ChatColor.AQUA + "Discord Guild ID")
                .lore(
                        ChatColor.GRAY + "Current: " + ChatColor.WHITE + orUnset(config.getGuildId()),
                        ChatColor.GRAY + "Enables instant guild slash commands.",
                        "",
                        ChatColor.YELLOW + "Click to set Guild ID"
                ).build());

        inv.setItem(12, new ItemBuilder(Material.BOOKSHELF)
                .name(ChatColor.GOLD + "Channel Bindings")
                .lore(ChatColor.GRAY + "Configure Console, Chat, Alerts, Status", ChatColor.YELLOW + "Click to open")
                .build());

        inv.setItem(14, new ItemBuilder(Material.LEVER)
                .name(ChatColor.GREEN + "Feature Toggles")
                .lore(ChatColor.GRAY + "Enable/disable console, chat, embeds", ChatColor.YELLOW + "Click to open")
                .build());

        inv.setItem(15, new ItemBuilder(Material.SHIELD)
                .name(ChatColor.LIGHT_PURPLE + "Discord Role Permissions")
                .lore(ChatColor.GRAY + "Manage Admin, Mod, and Helper roles", ChatColor.YELLOW + "Click to open")
                .build());

        inv.setItem(16, new ItemBuilder(Material.HOPPER)
                .name(ChatColor.YELLOW + "Console Filters")
                .lore(ChatColor.GRAY + "Log level & ignored patterns", ChatColor.YELLOW + "Click to open")
                .build());

        inv.setItem(22, new ItemBuilder(Material.COMMAND_BLOCK)
                .name(ChatColor.AQUA + "Test & Tools")
                .lore(ChatColor.GRAY + "Send test messages, sync commands, reload", ChatColor.YELLOW + "Click to open")
                .build());

        player.openInventory(inv);
    }

    public void openChannels(Player player) {
        BridgeGuiHolder holder = new BridgeGuiHolder(BridgeGuiHolder.Page.CHANNELS);
        Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_AQUA + "Channel Bindings");
        holder.setInventory(inv);
        fillGlass(inv);

        inv.setItem(10, channelItem("Console Channel", "console", Material.OBSERVER));
        inv.setItem(11, channelItem("Chat Channel", "chat", Material.WRITABLE_BOOK));
        inv.setItem(12, channelItem("Alerts Channel", "alerts", Material.BELL));
        inv.setItem(13, channelItem("Status Board Channel", "status", Material.OAK_SIGN));

        inv.setItem(16, new ItemBuilder(Material.BEACON)
                .name(ChatColor.GREEN + "Auto-Create Channels in Discord")
                .lore(
                        ChatColor.GRAY + "Creates 'Minecraft Bridge' category",
                        ChatColor.GRAY + "with #mc-console, #mc-chat, #mc-alerts,",
                        ChatColor.GRAY + "and #mc-status in your Guild.",
                        "",
                        ChatColor.YELLOW + "Click to auto-create & bind"
                ).build());

        inv.setItem(22, backItem());
        player.openInventory(inv);
    }

    public void openFeatures(Player player) {
        BridgeGuiHolder holder = new BridgeGuiHolder(BridgeGuiHolder.Page.FEATURES);
        Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_AQUA + "Feature Toggles");
        holder.setInventory(inv);
        fillGlass(inv);

        inv.setItem(10, toggleItem("Live Console", "console-enabled", true));
        inv.setItem(11, toggleItem("Two-Way Chat", "chat-enabled", true));
        inv.setItem(12, toggleItem("Join/Quit Embeds", "join-quit-embeds", true));
        inv.setItem(13, toggleItem("Death Embeds", "death-embeds", true));
        inv.setItem(14, toggleItem("Advancement Embeds", "advancement-embeds", true));
        inv.setItem(15, toggleItem("Server Start/Stop", "server-lifecycle-embeds", true));
        inv.setItem(16, toggleItem("Live Status Board", "live-status-embed", true));
        inv.setItem(19, toggleItem("Redact Player IPs", "redact-ips", true));
        inv.setItem(20, toggleItem("Confirm Destructive Cmds", "confirm-destructive", true));
        inv.setItem(21, toggleItem("Require Role For Console", "require-role-for-console", true));

        inv.setItem(22, backItem());
        player.openInventory(inv);
    }

    public void openRoles(Player player) {
        BridgeGuiHolder holder = new BridgeGuiHolder(BridgeGuiHolder.Page.ROLES);
        Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_AQUA + "Discord Role Permissions");
        holder.setInventory(inv);
        fillGlass(inv);

        inv.setItem(11, roleItem("Admin Roles (Full Console)", "admin", Material.NETHERITE_HELMET));
        inv.setItem(13, roleItem("Mod Roles (Kick/Ban/Players)", "mod", Material.DIAMOND_HELMET));
        inv.setItem(15, roleItem("Helper Roles (View Status/Info)", "helper", Material.IRON_HELMET));
        inv.setItem(22, backItem());

        player.openInventory(inv);
    }

    public void openConsoleFilters(Player player) {
        BridgeGuiHolder holder = new BridgeGuiHolder(BridgeGuiHolder.Page.CONSOLE_FILTERS);
        Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_AQUA + "Console Filters");
        holder.setInventory(inv);
        fillGlass(inv);

        inv.setItem(11, new ItemBuilder(Material.COMPARATOR)
                .name(ChatColor.AQUA + "Minimum Log Level")
                .lore(
                        ChatColor.GRAY + "Current: " + ChatColor.WHITE + config.getMinLogLevel(),
                        "",
                        ChatColor.YELLOW + "Click to cycle (INFO -> WARN -> ERROR)"
                ).build());

        List<String> patterns = config.getIgnoredPatterns();
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Ignored substrings (" + patterns.size() + "):");
        for (int i = 0; i < Math.min(patterns.size(), 6); i++) {
            lore.add(ChatColor.DARK_GRAY + " • " + ChatColor.WHITE + patterns.get(i));
        }
        lore.add("");
        lore.add(ChatColor.YELLOW + "Left-Click: Add ignored pattern");
        lore.add(ChatColor.RED + "Right-Click: Remove last pattern");

        inv.setItem(15, new ItemBuilder(Material.PAPER)
                .name(ChatColor.GOLD + "Ignored Log Patterns")
                .lore(lore)
                .build());

        inv.setItem(22, backItem());
        player.openInventory(inv);
    }

    public void openTools(Player player) {
        BridgeGuiHolder holder = new BridgeGuiHolder(BridgeGuiHolder.Page.TOOLS);
        Inventory inv = Bukkit.createInventory(holder, 27, ChatColor.DARK_AQUA + "Test & Tools");
        holder.setInventory(inv);
        fillGlass(inv);

        inv.setItem(10, new ItemBuilder(Material.FIREWORK_ROCKET)
                .name(ChatColor.GREEN + "Send Test Chat Message")
                .lore(ChatColor.GRAY + "Posts a test message to #chat", ChatColor.YELLOW + "Click to test")
                .build());

        inv.setItem(12, new ItemBuilder(Material.CLOCK)
                .name(ChatColor.AQUA + "Refresh Status Embed")
                .lore(ChatColor.GRAY + "Forces an update of #status", ChatColor.YELLOW + "Click to update")
                .build());

        inv.setItem(14, new ItemBuilder(Material.ENCHANTED_BOOK)
                .name(ChatColor.LIGHT_PURPLE + "Sync Slash Commands")
                .lore(ChatColor.GRAY + "Re-registers all Discord slash commands", ChatColor.YELLOW + "Click to sync")
                .build());

        inv.setItem(16, new ItemBuilder(Material.REPEATER)
                .name(ChatColor.GOLD + "Reload Config")
                .lore(ChatColor.GRAY + "Reloads config.yml from disk", ChatColor.YELLOW + "Click to reload")
                .build());

        inv.setItem(22, backItem());
        player.openInventory(inv);
    }

    private ItemStack channelItem(String label, String key, Material mat) {
        return new ItemBuilder(mat)
                .name(ChatColor.AQUA + label)
                .lore(
                        ChatColor.GRAY + "Channel ID: " + ChatColor.WHITE + orUnset(config.getChannelId(key)),
                        "",
                        ChatColor.YELLOW + "Left-Click: Set Channel ID",
                        ChatColor.RED + "Right-Click: Clear"
                ).build();
    }

    private ItemStack toggleItem(String label, String key, boolean def) {
        boolean on = config.isFeatureEnabled(key, def);
        return new ItemBuilder(on ? Material.LIME_DYE : Material.GRAY_DYE)
                .name((on ? ChatColor.GREEN : ChatColor.RED) + label)
                .lore(
                        ChatColor.GRAY + "State: " + (on ? ChatColor.GREEN + "ENABLED" : ChatColor.RED + "DISABLED"),
                        "",
                        ChatColor.YELLOW + "Click to toggle"
                ).build();
    }

    private ItemStack roleItem(String label, String tier, Material mat) {
        List<String> roles = config.getRoleIds(tier);
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Configured Role IDs (" + roles.size() + "):");
        if (roles.isEmpty()) {
            lore.add(ChatColor.DARK_GRAY + " • <none>");
        } else {
            for (String id : roles) {
                lore.add(ChatColor.DARK_GRAY + " • " + ChatColor.WHITE + id);
            }
        }
        lore.add("");
        lore.add(ChatColor.YELLOW + "Left-Click: Add Role ID");
        lore.add(ChatColor.RED + "Right-Click: Remove last Role ID");
        return new ItemBuilder(mat).name(ChatColor.GOLD + label).lore(lore).hideFlags().build();
    }

    private ItemStack backItem() {
        return new ItemBuilder(Material.ARROW)
                .name(ChatColor.RED + "Back")
                .lore(ChatColor.GRAY + "Return to Main Menu")
                .build();
    }

    private void fillGlass(Inventory inv) {
        ItemStack pane = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
    }

    private String orUnset(String val) {
        return (val == null || val.isEmpty()) ? "<not set>" : val;
    }
}
