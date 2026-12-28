package com.discordconduit.gui;

import com.discordconduit.DiscordConduitPlugin;
import com.discordconduit.config.BridgeConfig;
import com.discordconduit.discord.DiscordBotManager;
import com.discordconduit.util.MsgUtil;
import net.dv8tion.jda.api.entities.Guild;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

/**
 * Handles clicks inside the DiscordConduit in-game setup GUIs.
 */
public class GuiListener implements Listener {

    private final DiscordConduitPlugin plugin;
    private final BridgeConfig config;
    private final DiscordBotManager bot;
    private final GuiManager gui;
    private final ChatPromptListener prompts;

    public GuiListener(
            DiscordConduitPlugin plugin,
            BridgeConfig config,
            DiscordBotManager bot,
            GuiManager gui,
            ChatPromptListener prompts
    ) {
        this.plugin = plugin;
        this.config = config;
        this.bot = bot;
        this.gui = gui;
        this.prompts = prompts;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof BridgeGuiHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir()) return;

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getInventory().getSize()) return;
        boolean right = event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT;

        switch (holder.getPage()) {
            case MAIN -> handleMain(player, slot, right);
            case CHANNELS -> handleChannels(player, slot, right);
            case FEATURES -> handleFeatures(player, slot);
            case ROLES -> handleRoles(player, slot, right);
            case CONSOLE_FILTERS -> handleFilters(player, slot, right);
            case TOOLS -> handleTools(player, slot);
        }
    }

    private void handleMain(Player player, int slot, boolean right) {
        switch (slot) {
            case 4 -> {
                if (right) {
                    bot.disconnect();
                    MsgUtil.send(player, ChatColor.YELLOW + "Discord bot disconnected.");
                } else {
                    MsgUtil.send(player, ChatColor.GREEN + "Reconnecting Discord bot...");
                    bot.connect();
                }
                gui.openMain(player);
            }
            case 10 -> prompts.ask(player, ChatPromptListener.PromptType.TOKEN, BridgeGuiHolder.Page.MAIN,
                    "Paste your Discord Bot Token in chat (hidden from public chat), or type 'cancel':");
            case 11 -> prompts.ask(player, ChatPromptListener.PromptType.GUILD_ID, BridgeGuiHolder.Page.MAIN,
                    "Paste your Discord Server (Guild) ID in chat, or type 'cancel':");
            case 12 -> gui.openChannels(player);
            case 14 -> gui.openFeatures(player);
            case 15 -> gui.openRoles(player);
            case 16 -> gui.openConsoleFilters(player);
            case 22 -> gui.openTools(player);
        }
    }

    private void handleChannels(Player player, int slot, boolean right) {
        switch (slot) {
            case 10 -> promptOrClearChannel(player, "console", right);
            case 11 -> promptOrClearChannel(player, "chat", right);
            case 12 -> promptOrClearChannel(player, "alerts", right);
            case 13 -> promptOrClearChannel(player, "status", right);
            case 16 -> {
                if (!bot.isConnected() || bot.getJda() == null) {
                    MsgUtil.send(player, ChatColor.RED + "Bot must be connected first!");
                    return;
                }
                Guild guild = null;
                String guildId = config.getGuildId();
                if (!guildId.isEmpty()) {
                    guild = bot.getJda().getGuildById(guildId);
                }
                if (guild == null && !bot.getJda().getGuilds().isEmpty()) {
                    guild = bot.getJda().getGuilds().get(0);
                }
                if (guild == null) {
                    MsgUtil.send(player, ChatColor.RED + "No Discord server found. Invite the bot or set Guild ID.");
                    return;
                }
                player.closeInventory();
                MsgUtil.send(player, ChatColor.AQUA + "Creating channels in Discord...");
                bot.autoCreateChannels(guild, msg -> Bukkit.getScheduler().runTask(plugin, () -> {
                    MsgUtil.send(player, ChatColor.GREEN + msg);
                    gui.openChannels(player);
                }));
            }
            case 22 -> gui.openMain(player);
        }
    }

    private void promptOrClearChannel(Player player, String key, boolean right) {
        if (right) {
            config.setChannelId(key, "");
            MsgUtil.send(player, ChatColor.YELLOW + "Cleared " + key + " channel.");
            gui.openChannels(player);
        } else {
            ChatPromptListener.PromptType type = switch (key) {
                case "console" -> ChatPromptListener.PromptType.CHANNEL_CONSOLE;
                case "chat" -> ChatPromptListener.PromptType.CHANNEL_CHAT;
                case "alerts" -> ChatPromptListener.PromptType.CHANNEL_ALERTS;
                default -> ChatPromptListener.PromptType.CHANNEL_STATUS;
            };
            prompts.ask(player, type, BridgeGuiHolder.Page.CHANNELS,
                    "Paste the Discord Channel ID for '" + key + "' in chat, or type 'cancel':");
        }
    }

    private void handleFeatures(Player player, int slot) {
        String key = switch (slot) {
            case 10 -> "console-enabled";
            case 11 -> "chat-enabled";
            case 12 -> "join-quit-embeds";
            case 13 -> "death-embeds";
            case 14 -> "advancement-embeds";
            case 15 -> "server-lifecycle-embeds";
            case 16 -> "live-status-embed";
            case 19 -> "redact-ips";
            case 20 -> "confirm-destructive";
            case 21 -> "require-role-for-console";
            default -> null;
        };
        if (slot == 22) {
            gui.openMain(player);
            return;
        }
        if (key != null) {
            config.toggleFeature(key, true);
            gui.openFeatures(player);
        }
    }

    private void handleRoles(Player player, int slot, boolean right) {
        String tier = switch (slot) {
            case 11 -> "admin";
            case 13 -> "mod";
            case 15 -> "helper";
            default -> null;
        };
        if (slot == 22) {
            gui.openMain(player);
            return;
        }
        if (tier == null) return;
        if (right) {
            config.removeLastRoleId(tier);
            gui.openRoles(player);
        } else {
            ChatPromptListener.PromptType type = switch (tier) {
                case "admin" -> ChatPromptListener.PromptType.ROLE_ADMIN;
                case "mod" -> ChatPromptListener.PromptType.ROLE_MOD;
                default -> ChatPromptListener.PromptType.ROLE_HELPER;
            };
            prompts.ask(player, type, BridgeGuiHolder.Page.ROLES,
                    "Paste a Discord Role ID to add to '" + tier + "' tier, or type 'cancel':");
        }
    }

    private void handleFilters(Player player, int slot, boolean right) {
        switch (slot) {
            case 11 -> {
                config.cycleMinLogLevel();
                gui.openConsoleFilters(player);
            }
            case 15 -> {
                if (right) {
                    config.removeLastIgnoredPattern();
                    gui.openConsoleFilters(player);
                } else {
                    prompts.ask(player, ChatPromptListener.PromptType.IGNORED_PATTERN, BridgeGuiHolder.Page.CONSOLE_FILTERS,
                            "Type a console text pattern to ignore, or type 'cancel':");
                }
            }
            case 22 -> gui.openMain(player);
        }
    }

    private void handleTools(Player player, int slot) {
        switch (slot) {
            case 10 -> {
                bot.sendChatMessage("Test message from **" + player.getName() + "** via DiscordConduit GUI!");
                MsgUtil.send(player, ChatColor.GREEN + "Sent test message to Discord chat channel.");
            }
            case 12 -> {
                bot.updateStatusEmbed();
                MsgUtil.send(player, ChatColor.GREEN + "Triggered live status embed refresh.");
            }
            case 14 -> {
                bot.registerSlashCommands();
                MsgUtil.send(player, ChatColor.GREEN + "Re-registered Discord slash commands.");
            }
            case 16 -> {
                config.reload();
                MsgUtil.send(player, ChatColor.GREEN + "Reloaded config.yml.");
            }
            case 22 -> gui.openMain(player);
        }
    }
}
