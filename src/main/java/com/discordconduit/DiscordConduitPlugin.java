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
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main entrypoint for the standalone DiscordConduit plugin.
 */
public class DiscordConduitPlugin extends JavaPlugin {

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
        getLogger().info("DiscordConduit enabled!");
    }

    @Override
    public void onDisable() {
        if (botManager != null) {
            botManager.shutdown();
        }
        getLogger().info("DiscordConduit disabled.");
    }
}
