package com.discordconduit;

import com.discordconduit.command.DiscordConduitCommand;
import com.discordconduit.command.LinkCommand;
import com.discordconduit.config.BridgeConfig;
import com.discordconduit.discord.DiscordBotManager;
import com.discordconduit.gui.ChatPromptListener;
import com.discordconduit.gui.GuiListener;
import com.discordconduit.gui.GuiManager;
import com.discordconduit.link.LinkManager;
import com.discordconduit.listener.MinecraftEventListener;
import com.discordconduit.security.PermissionService;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main entrypoint for the standalone DiscordConduit plugin.
 */
public class DiscordConduitPlugin extends JavaPlugin {

    // Replace 0 with your numeric bStats plugin ID from https://bstats.org/ (or set bstats.plugin-id in config.yml)
    private static final int DEFAULT_BSTATS_PLUGIN_ID = 0;

    private DiscordBotManager botManager;

    @Override
    public void onEnable() {
        BridgeConfig config = new BridgeConfig(this);
        PermissionService permissions = new PermissionService(config);
        LinkManager linkManager = new LinkManager(this);

        this.botManager = new DiscordBotManager(this, config, permissions, linkManager);
        GuiManager guiManager = new GuiManager(config, botManager);
        ChatPromptListener promptListener = new ChatPromptListener(this, config, botManager, guiManager);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(promptListener, this);
        pm.registerEvents(new GuiListener(this, config, botManager, guiManager, promptListener), this);
        pm.registerEvents(new MinecraftEventListener(config, botManager, promptListener), this);

        DiscordConduitCommand mainCmd = new DiscordConduitCommand(config, botManager, guiManager);
        if (getCommand("discordconduit") != null) {
            getCommand("discordconduit").setExecutor(mainCmd);
            getCommand("discordconduit").setTabCompleter(mainCmd);
        }
        if (getCommand("link") != null) {
            getCommand("link").setExecutor(new LinkCommand(linkManager));
        }

        botManager.connect();
        setupMetrics(config);
        getLogger().info("DiscordConduit enabled!");
    }

    private void setupMetrics(BridgeConfig config) {
        if (!config.isBstatsEnabled()) return;
        int pluginId = config.getBstatsPluginId() > 0 ? config.getBstatsPluginId() : DEFAULT_BSTATS_PLUGIN_ID;
        if (pluginId <= 0) return;

        Metrics metrics = new Metrics(this, pluginId);
        metrics.addCustomChart(new SimplePie("bot_connected", () ->
                botManager != null && botManager.isConnected() ? "Connected" : "Disconnected"));
        metrics.addCustomChart(new SimplePie("console_enabled", () ->
                config.isFeatureEnabled("console-enabled", true) ? "Enabled" : "Disabled"));
        metrics.addCustomChart(new SimplePie("chat_enabled", () ->
                config.isFeatureEnabled("chat-enabled", true) ? "Enabled" : "Disabled"));
    }

    @Override
    public void onDisable() {
        if (botManager != null) {
            botManager.shutdown();
        }
        getLogger().info("DiscordConduit disabled.");
    }
}
