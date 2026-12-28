package com.discordconduit.security;

import com.discordconduit.config.BridgeConfig;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Evaluates Discord member permissions and sanitizes sensitive output.
 */
public class PermissionService {

    public enum AccessTier {
        NONE,
        HELPER,
        MOD,
        ADMIN
    }

    private static final Pattern IPV4_PATTERN = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d{1,5})?\\b");
    private static final Pattern ANSI_PATTERN = Pattern.compile("\u001B\\[[;\\d]*m");

    private final BridgeConfig config;

    public PermissionService(BridgeConfig config) {
        this.config = config;
    }

    public AccessTier getAccessTier(Member member) {
        if (member == null) return AccessTier.NONE;

        List<String> adminRoles = config.getRoleIds("admin");
        List<String> modRoles = config.getRoleIds("mod");
        List<String> helperRoles = config.getRoleIds("helper");

        if (hasAnyRole(member, adminRoles)) return AccessTier.ADMIN;
        if (adminRoles.isEmpty() && member.hasPermission(Permission.ADMINISTRATOR)) return AccessTier.ADMIN;

        if (hasAnyRole(member, modRoles)) return AccessTier.MOD;
        if (hasAnyRole(member, helperRoles)) return AccessTier.HELPER;

        if (!config.isFeatureEnabled("require-role-for-console", true)
                && member.hasPermission(Permission.MANAGE_SERVER)) {
            return AccessTier.ADMIN;
        }
        return AccessTier.NONE;
    }

    public boolean canRunConsole(Member member) {
        return getAccessTier(member) == AccessTier.ADMIN;
    }

    public boolean canModerate(Member member) {
        AccessTier tier = getAccessTier(member);
        return tier == AccessTier.ADMIN || tier == AccessTier.MOD;
    }

    public boolean canViewInfo(Member member) {
        return getAccessTier(member) != AccessTier.NONE;
    }

    public boolean isDestructiveCommand(String rawCommand) {
        if (!config.isFeatureEnabled("confirm-destructive", true)) return false;
        String normalized = rawCommand.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        for (String prefix : config.getDestructiveCommands()) {
            String p = prefix.trim().toLowerCase(Locale.ROOT);
            if (p.isEmpty()) continue;
            if (normalized.equals(p) || normalized.startsWith(p + " ")) {
                return true;
            }
        }
        return false;
    }

    public String sanitizeLogLine(String line) {
        if (line == null) return "";
        String cleaned = ANSI_PATTERN.matcher(line).replaceAll("");
        String token = config.getToken();
        if (!token.isEmpty()) {
            cleaned = cleaned.replace(token, "[REDACTED_TOKEN]");
        }
        if (config.isFeatureEnabled("redact-ips", true)) {
            cleaned = IPV4_PATTERN.matcher(cleaned).replaceAll("[REDACTED_IP]");
        }
        return cleaned;
    }

    private boolean hasAnyRole(Member member, List<String> roleIds) {
        if (roleIds.isEmpty()) return false;
        for (Role role : member.getRoles()) {
            if (roleIds.contains(role.getId())) {
                return true;
            }
        }
        return false;
    }
}
