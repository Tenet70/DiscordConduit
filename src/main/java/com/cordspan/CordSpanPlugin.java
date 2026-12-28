package com.cordspan;

import com.cordspan.command.CordSpanCommand;
import com.cordspan.command.LinkCommand;
import com.cordspan.config.BridgeConfig;
import com.cordspan.discord.DiscordBotManager;
import com.cordspan.gui.ChatPromptListener;
import com.cordspan.gui.GuiListener;
import com.cordspan.gui.GuiManager;
import com.cordspan.link.LinkManager;
import com.cordspan.listener.MinecraftEventListener;
import com.cordspan.security.PermissionService;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main entrypoint for the standalone CordSpan plugin.
 */
public class CordSpanPlugin extends JavaPlugin {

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

        CordSpanCommand mainCmd = new CordSpanCommand(config, botManager, guiManager);
        if (getCommand("cordspan") != null) {
            getCommand("cordspan").setExecutor(mainCmd);
            getCommand("cordspan").setTabCompleter(mainCmd);
        }
        if (getCommand("link") != null) {
            getCommand("link").setExecutor(new LinkCommand(linkManager));
        }

        botManager.connect();
        getLogger().info("CordSpan enabled!");
    }

    @Override
    public void onDisable() {
        if (botManager != null) {
            botManager.shutdown();
        }
        getLogger().info("CordSpan disabled.");
    }
}
