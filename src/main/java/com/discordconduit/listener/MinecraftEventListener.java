package com.discordconduit.listener;

import com.discordconduit.config.BridgeConfig;
import com.discordconduit.discord.DiscordBotManager;
import com.discordconduit.gui.ChatPromptListener;
import net.dv8tion.jda.api.EmbedBuilder;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.awt.Color;

/**
 * Forwards Minecraft chat, join/quit, deaths, and advancements to Discord.
 */
public class MinecraftEventListener implements Listener {

    private final BridgeConfig config;
    private final DiscordBotManager bot;
    private final ChatPromptListener prompts;

    public MinecraftEventListener(BridgeConfig config, DiscordBotManager bot, ChatPromptListener prompts) {
        this.config = config;
        this.bot = bot;
        this.prompts = prompts;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!bot.isConnected() || !config.isFeatureEnabled("chat-enabled", true)) return;
        if (prompts.hasSession(event.getPlayer().getUniqueId())) return;

        String clean = ChatColor.stripColor(event.getMessage());
        if (clean == null || clean.isBlank()) return;
        clean = clean.replace("@everyone", "@\u200Beveryone").replace("@here", "@\u200Bhere");
        bot.sendChatMessage("**" + event.getPlayer().getName() + "**: " + clean);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!bot.isConnected() || !config.isFeatureEnabled("join-quit-embeds", true)) return;
        Player p = event.getPlayer();
        bot.sendChatEmbed(new EmbedBuilder()
                .setAuthor(p.getName() + " joined the server", null,
                        "https://mc-heads.net/avatar/" + p.getUniqueId() + "/64")
                .setColor(new Color(46, 204, 113))
                .build());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (!bot.isConnected() || !config.isFeatureEnabled("join-quit-embeds", true)) return;
        Player p = event.getPlayer();
        bot.sendChatEmbed(new EmbedBuilder()
                .setAuthor(p.getName() + " left the server", null,
                        "https://mc-heads.net/avatar/" + p.getUniqueId() + "/64")
                .setColor(new Color(231, 76, 60))
                .build());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (!bot.isConnected() || !config.isFeatureEnabled("death-embeds", true)) return;
        String msg = event.getDeathMessage();
        if (msg == null || msg.isBlank()) return;
        Player p = event.getEntity();
        bot.sendChatEmbed(new EmbedBuilder()
                .setAuthor(ChatColor.stripColor(msg), null,
                        "https://mc-heads.net/avatar/" + p.getUniqueId() + "/64")
                .setColor(new Color(192, 57, 43))
                .build());
    }

    @EventHandler
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (!bot.isConnected() || !config.isFeatureEnabled("advancement-embeds", true)) return;
        if (event.getAdvancement().getDisplay() == null) return;
        if (!event.getAdvancement().getDisplay().doesAnnounceToChat()) return;

        Player p = event.getPlayer();
        String title = event.getAdvancement().getKey().getKey().replace('/', ' ').replace('_', ' ');
        bot.sendChatEmbed(new EmbedBuilder()
                .setAuthor(p.getName() + " completed an advancement: " + title, null,
                        "https://mc-heads.net/avatar/" + p.getUniqueId() + "/64")
                .setColor(new Color(241, 196, 15))
                .build());
    }
}
