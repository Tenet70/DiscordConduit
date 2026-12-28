package com.discordconduit.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Typed configuration manager for DiscordConduit.
 */
public class BridgeConfig {

    private final JavaPlugin plugin;
    private FileConfiguration cfg;

    public BridgeConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
        this.cfg = plugin.getConfig();
    }

    public void reload() {
        plugin.reloadConfig();
        this.cfg = plugin.getConfig();
    }

    public void save() {
        plugin.saveConfig();
    }

    public String getToken() {
        return cfg.getString("bot.token", "").trim();
    }

    public void setToken(String token) {
        cfg.set("bot.token", token == null ? "" : token.trim());
        save();
    }

    public String getMaskedToken() {
        String token = getToken();
        if (token.isEmpty()) return "<not set>";
        if (token.length() <= 10) return "••••••••••";
        return token.substring(0, 6) + "••••••" + token.substring(token.length() - 4);
    }

    public String getGuildId() {
        return cfg.getString("bot.guild-id", "").trim();
    }

    public void setGuildId(String guildId) {
        cfg.set("bot.guild-id", guildId == null ? "" : guildId.trim());
        save();
    }

    public String getActivity() {
        return cfg.getString("bot.activity", "Minecraft Server");
    }

    public String getChannelId(String key) {
        return cfg.getString("channels." + key, "").trim();
    }

    public void setChannelId(String key, String channelId) {
        cfg.set("channels." + key, channelId == null ? "" : channelId.trim());
        save();
    }

    public boolean isFeatureEnabled(String key, boolean def) {
        return cfg.getBoolean("features." + key, def);
    }

    public void setFeatureEnabled(String key, boolean value) {
        cfg.set("features." + key, value);
        save();
    }

    public boolean toggleFeature(String key, boolean def) {
        boolean next = !isFeatureEnabled(key, def);
        setFeatureEnabled(key, next);
        return next;
    }

    public long getBatchIntervalMs() {
        return Math.max(500L, cfg.getLong("console.batch-interval-ms", 1500L));
    }

    public String getMinLogLevel() {
        return cfg.getString("console.min-level", "INFO").toUpperCase();
    }

    public void cycleMinLogLevel() {
        String next = switch (getMinLogLevel()) {
            case "INFO" -> "WARN";
            case "WARN" -> "ERROR";
            default -> "INFO";
        };
        cfg.set("console.min-level", next);
        save();
    }

    public List<String> getIgnoredPatterns() {
        return new ArrayList<>(cfg.getStringList("console.ignored-patterns"));
    }

    public void addIgnoredPattern(String pattern) {
        List<String> list = getIgnoredPatterns();
        if (!list.contains(pattern)) {
            list.add(pattern);
            cfg.set("console.ignored-patterns", list);
            save();
        }
    }

    public void removeLastIgnoredPattern() {
        List<String> list = getIgnoredPatterns();
        if (!list.isEmpty()) {
            list.remove(list.size() - 1);
            cfg.set("console.ignored-patterns", list);
            save();
        }
    }

    public List<String> getRoleIds(String tier) {
        return new ArrayList<>(cfg.getStringList("permissions." + tier + "-role-ids"));
    }

    public void addRoleId(String tier, String roleId) {
        List<String> list = getRoleIds(tier);
        String clean = roleId.trim();
        if (!clean.isEmpty() && !list.contains(clean)) {
            list.add(clean);
            cfg.set("permissions." + tier + "-role-ids", list);
            save();
        }
    }

    public void removeLastRoleId(String tier) {
        List<String> list = getRoleIds(tier);
        if (!list.isEmpty()) {
            list.remove(list.size() - 1);
            cfg.set("permissions." + tier + "-role-ids", list);
            save();
        }
    }

    public List<String> getDestructiveCommands() {
        return cfg.getStringList("permissions.destructive-commands");
    }

    public boolean isBstatsEnabled() {
        return cfg.getBoolean("bstats.enabled", true);
    }

    public int getBstatsPluginId() {
        return cfg.getInt("bstats.plugin-id", 0);
    }
}
