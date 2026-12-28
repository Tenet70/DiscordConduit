package com.discordconduit.discord;

import com.discordconduit.config.BridgeConfig;
import com.discordconduit.security.PermissionService;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Log4j2 appender that captures server console output, redacts secrets/IPs,
 * and buffers lines for rate-limit-friendly batching to Discord.
 */
public class ConsoleAppender extends AbstractAppender {

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int MAX_QUEUE_SIZE = 500;

    private final BridgeConfig config;
    private final PermissionService permissions;
    private final Queue<String> queue = new ConcurrentLinkedQueue<>();

    public ConsoleAppender(BridgeConfig config, PermissionService permissions) {
        super("DiscordConduitConsole", null, null, true, Property.EMPTY_ARRAY);
        this.config = config;
        this.permissions = permissions;
    }

    @Override
    public void append(LogEvent event) {
        if (!config.isFeatureEnabled("console-enabled", true)) return;
        if (config.getChannelId("console").isEmpty()) return;

        Level minLevel = switch (config.getMinLogLevel()) {
            case "ERROR" -> Level.ERROR;
            case "WARN" -> Level.WARN;
            default -> Level.INFO;
        };
        if (!event.getLevel().isMoreSpecificThan(minLevel)) return;

        String raw = event.getMessage().getFormattedMessage();
        if (raw == null || raw.isBlank()) return;

        for (String pattern : config.getIgnoredPatterns()) {
            if (!pattern.isEmpty() && raw.contains(pattern)) {
                return;
            }
        }

        String sanitized = permissions.sanitizeLogLine(raw);
        String timestamp = TIME_FMT.format(Instant.ofEpochMilli(event.getTimeMillis()));
        String formatted = "[" + timestamp + " " + event.getLevel().name() + "]: " + sanitized;

        if (formatted.length() > 1800) {
            formatted = formatted.substring(0, 1797) + "...";
        }

        if (queue.size() >= MAX_QUEUE_SIZE) {
            queue.poll();
        }
        queue.offer(formatted);
    }

    /**
     * Drains queued log lines into Discord-sized message batches (<= 1900 chars).
     */
    public List<String> drainBatches() {
        List<String> batches = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        String line;
        while ((line = queue.poll()) != null) {
            if (current.length() + line.length() + 1 > 1880) {
                if (!current.isEmpty()) {
                    batches.add("```log\n" + current + "\n```");
                    current.setLength(0);
                }
            }
            if (!current.isEmpty()) {
                current.append('\n');
            }
            current.append(line);
        }

        if (!current.isEmpty()) {
            batches.add("```log\n" + current + "\n```");
        }
        return batches;
    }
}
