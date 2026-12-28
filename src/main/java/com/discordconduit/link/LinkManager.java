package com.discordconduit.link;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages Minecraft <-> Discord account linking via 6-digit verification codes.
 */
public class LinkManager {

    private record PendingCode(UUID uuid, String playerName, long expiresAt) {}

    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingCode> pendingCodes = new ConcurrentHashMap<>();

    public LinkManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "links.yml");
        if (!file.exists()) {
            try {
                plugin.getDataFolder().mkdirs();
                file.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Could not create links.yml: " + e.getMessage());
            }
        }
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public String createLinkCode(UUID uuid, String playerName) {
        pendingCodes.entrySet().removeIf(e -> e.getValue().expiresAt() < System.currentTimeMillis());
        String code = String.format("%06d", random.nextInt(1_000_000));
        pendingCodes.put(code, new PendingCode(uuid, playerName, System.currentTimeMillis() + 5 * 60_000L));
        return code;
    }

    public String completeLink(String code, String discordUserId) {
        PendingCode pending = pendingCodes.remove(code.trim());
        if (pending == null || pending.expiresAt() < System.currentTimeMillis()) {
            return null;
        }
        data.set("mc-to-discord." + pending.uuid(), discordUserId);
        data.set("discord-to-mc." + discordUserId, pending.uuid().toString());
        save();
        return pending.playerName();
    }

    public boolean unlinkByDiscord(String discordUserId) {
        String uuidStr = data.getString("discord-to-mc." + discordUserId);
        if (uuidStr == null) return false;
        data.set("discord-to-mc." + discordUserId, null);
        data.set("mc-to-discord." + uuidStr, null);
        save();
        return true;
    }

    public String getDiscordId(UUID uuid) {
        return data.getString("mc-to-discord." + uuid);
    }

    public UUID getMinecraftUuid(String discordUserId) {
        String raw = data.getString("discord-to-mc." + discordUserId);
        if (raw == null) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save links.yml: " + e.getMessage());
        }
    }
}
