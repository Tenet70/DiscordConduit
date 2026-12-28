package com.discordconduit.discord;

import com.discordconduit.DiscordConduitPlugin;
import com.discordconduit.config.BridgeConfig;
import com.discordconduit.link.LinkManager;
import com.discordconduit.security.PermissionService;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.scheduler.BukkitTask;

import java.awt.Color;
import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Owns the JDA lifecycle, console batching, two-way chat/console, and status board.
 */
public class DiscordBotManager extends ListenerAdapter {

    private final DiscordConduitPlugin plugin;
    private final BridgeConfig config;
    private final PermissionService permissions;
    private final LinkManager linkManager;
    private final ConsoleAppender consoleAppender;
    private final Map<String, String> pendingConfirmCommands = new ConcurrentHashMap<>();

    private volatile JDA jda;
    private volatile String lastError = "";
    private ScheduledExecutorService consoleExecutor;
    private BukkitTask statusTask;
    private boolean appenderAttached = false;

    public DiscordBotManager(
            DiscordConduitPlugin plugin,
            BridgeConfig config,
            PermissionService permissions,
            LinkManager linkManager
    ) {
        this.plugin = plugin;
        this.config = config;
        this.permissions = permissions;
        this.linkManager = linkManager;
        this.consoleAppender = new ConsoleAppender(config, permissions);
    }

    public synchronized void connect() {
        disconnect();

        String token = config.getToken();
        if (token.isEmpty()) {
            lastError = "Bot token is not configured.";
            plugin.getLogger().info("Discord bot token not set. Use /discordconduit in-game to configure.");
            return;
        }

        try {
            lastError = "";
            SlashCommandHandler slashHandler = new SlashCommandHandler(plugin, this, config, permissions, linkManager);
            DiscordInteractionListener interactionListener = new DiscordInteractionListener(plugin, this, permissions);

            jda = JDABuilder.createDefault(token)
                    .enableIntents(GatewayIntent.GUILD_MESSAGES, GatewayIntent.MESSAGE_CONTENT, GatewayIntent.GUILD_MEMBERS)
                    .setActivity(Activity.playing(config.getActivity()))
                    .addEventListeners(this, slashHandler, interactionListener)
                    .build();

            attachAppender();
            startConsoleFlusher();
            startStatusUpdater();
        } catch (Exception e) {
            lastError = e.getMessage();
            plugin.getLogger().severe("Failed to start Discord bot: " + e.getMessage());
        }
    }

    public synchronized void disconnect() {
        if (statusTask != null) {
            statusTask.cancel();
            statusTask = null;
        }
        if (consoleExecutor != null) {
            consoleExecutor.shutdownNow();
            consoleExecutor = null;
        }
        if (jda != null) {
            flushConsoleNow();
            try {
                jda.shutdownNow();
            } catch (Exception ignored) {
            }
            jda = null;
        }
    }

    public void shutdown() {
        if (isConnected() && config.isFeatureEnabled("server-lifecycle-embeds", true)) {
            sendChatOrAlertEmbed("Server Offline", "The Minecraft server is shutting down.", Color.RED);
        }
        detachAppender();
        disconnect();
    }

    @Override
    public void onReady(ReadyEvent event) {
        lastError = "";
        plugin.getLogger().info("Discord bot connected as " + event.getJDA().getSelfUser().getAsTag());
        registerSlashCommands();

        if (config.isFeatureEnabled("server-lifecycle-embeds", true)) {
            sendChatOrAlertEmbed("Server Online", "The Minecraft server is now online and ready!", Color.GREEN);
        }
        updateStatusEmbed();
    }

    public void registerSlashCommands() {
        JDA current = this.jda;
        if (current == null) return;

        List<SlashCommandData> cmds = List.of(
                Commands.slash("status", "Show live server TPS, RAM, and player count"),
                Commands.slash("players", "Interactive online player management panel"),
                Commands.slash("console", "Execute a server console command")
                        .addOption(OptionType.STRING, "command", "The command to execute", true),
                Commands.slash("whitelist", "Manage the server whitelist")
                        .addOption(OptionType.STRING, "action", "add, remove, list, on, off", true)
                        .addOption(OptionType.STRING, "player", "Player name (for add/remove)", false),
                Commands.slash("kick", "Kick an online player")
                        .addOption(OptionType.STRING, "player", "Player name", true)
                        .addOption(OptionType.STRING, "reason", "Kick reason", false),
                Commands.slash("ban", "Ban a player")
                        .addOption(OptionType.STRING, "player", "Player name", true)
                        .addOption(OptionType.STRING, "reason", "Ban reason", false),
                Commands.slash("unban", "Unban a player")
                        .addOption(OptionType.STRING, "player", "Player name", true),
                Commands.slash("say", "Send a chat broadcast to the server")
                        .addOption(OptionType.STRING, "message", "Message to broadcast", true),
                Commands.slash("broadcast", "Send a screen title announcement to all players")
                        .addOption(OptionType.STRING, "title", "Main title", true)
                        .addOption(OptionType.STRING, "subtitle", "Subtitle", false),
                Commands.slash("plugins", "List installed server plugins"),
                Commands.slash("worlds", "Inspect and control server worlds"),
                Commands.slash("playerinfo", "Inspect an online player's stats and inventory")
                        .addOption(OptionType.STRING, "player", "Online player name", true),
                Commands.slash("link", "Link your Minecraft account using a 6-digit code")
                        .addOption(OptionType.STRING, "code", "Code from /link in-game", true),
                Commands.slash("unlink", "Unlink your Minecraft account from Discord"),
                Commands.slash("setup-channels", "Auto-create Minecraft Bridge channels in this server")
        );

        String guildId = config.getGuildId();
        if (!guildId.isEmpty()) {
            Guild guild = current.getGuildById(guildId);
            if (guild != null) {
                guild.updateCommands().addCommands(cmds).queue();
                return;
            }
        }
        current.updateCommands().addCommands(cmds).queue();
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || !event.isFromGuild()) return;

        String channelId = event.getChannel().getId();
        String raw = event.getMessage().getContentDisplay().trim();
        if (raw.isEmpty()) return;

        if (channelId.equals(config.getChannelId("console"))) {
            handleConsoleChannelInput(event, raw);
            return;
        }

        if (channelId.equals(config.getChannelId("chat")) && config.isFeatureEnabled("chat-enabled", true)) {
            Member member = event.getMember();
            String name = member != null ? member.getEffectiveName() : event.getAuthor().getName();
            String msg = ChatColor.BLUE + "[Discord] " + ChatColor.WHITE + name + ChatColor.GRAY + ": " + ChatColor.WHITE + raw;
            Bukkit.getScheduler().runTask(plugin, () -> Bukkit.broadcastMessage(msg));
        }
    }

    private void handleConsoleChannelInput(MessageReceivedEvent event, String command) {
        if (!config.isFeatureEnabled("console-enabled", true)) return;
        if (!permissions.canRunConsole(event.getMember())) {
            event.getMessage().reply("You do not have permission to run console commands.").queue();
            return;
        }

        if (permissions.isDestructiveCommand(command)) {
            String confirmId = UUID.randomUUID().toString().substring(0, 8);
            pendingConfirmCommands.put(confirmId, command);
            event.getMessage().reply("Confirm destructive command: `" + command + "`")
                    .addActionRow(
                            Button.danger("confirm_cmd:" + confirmId, "Confirm & Run"),
                            Button.secondary("cancel_cmd:" + confirmId, "Cancel")
                    ).queue();
            return;
        }

        executeConsoleCommand(command);
        event.getMessage().addReaction(net.dv8tion.jda.api.entities.emoji.Emoji.fromUnicode("✅")).queue();
    }

    public void executeConsoleCommand(String rawCommand) {
        String cmd = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;
        Bukkit.getScheduler().runTask(plugin, () ->
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd)
        );
    }

    public String popPendingCommand(String confirmId) {
        return pendingConfirmCommands.remove(confirmId);
    }

    public String registerPendingCommand(String command) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        pendingConfirmCommands.put(id, command);
        return id;
    }

    public void sendChatMessage(String text) {
        TextChannel ch = getTextChannel("chat");
        if (ch != null) {
            ch.sendMessage(text).queue();
        }
    }

    public void sendChatEmbed(MessageEmbed embed) {
        TextChannel ch = getTextChannel("chat");
        if (ch != null) {
            ch.sendMessageEmbeds(embed).queue();
        }
    }

    public void sendAlertEmbed(MessageEmbed embed) {
        TextChannel ch = getTextChannel("alerts");
        if (ch == null) ch = getTextChannel("chat");
        if (ch != null) {
            ch.sendMessageEmbeds(embed).queue();
        }
    }

    public void sendChatOrAlertEmbed(String title, String description, Color color) {
        MessageEmbed embed = new EmbedBuilder()
                .setTitle(title)
                .setDescription(description)
                .setColor(color)
                .setTimestamp(Instant.now())
                .build();
        TextChannel ch = getTextChannel("chat");
        if (ch != null) {
            ch.sendMessageEmbeds(embed).queue();
        }
    }

    public MessageEmbed buildStatusEmbed() {
        double[] tps = Bukkit.getTPS();
        double mspt = Bukkit.getAverageTickTime();
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);
        long uptimeSec = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;

        return new EmbedBuilder()
                .setTitle("Minecraft Server Status")
                .setColor(new Color(46, 204, 113))
                .addField("Players", Bukkit.getOnlinePlayers().size() + " / " + Bukkit.getMaxPlayers(), true)
                .addField("TPS (1m / 5m / 15m)", String.format("%.2f / %.2f / %.2f",
                        Math.min(20.0, tps[0]), Math.min(20.0, tps[1]), Math.min(20.0, tps[2])), true)
                .addField("MSPT", String.format("%.2f ms", mspt), true)
                .addField("Memory", usedMb + " MB / " + maxMb + " MB", true)
                .addField("Worlds", String.valueOf(Bukkit.getWorlds().size()), true)
                .addField("Uptime", formatDuration(uptimeSec), true)
                .setFooter("DiscordConduit • " + Bukkit.getVersion())
                .setTimestamp(Instant.now())
                .build();
    }

    public void updateStatusEmbed() {
        if (!isConnected() || !config.isFeatureEnabled("live-status-embed", true)) return;
        TextChannel ch = getTextChannel("status");
        if (ch == null) return;

        MessageEmbed embed = buildStatusEmbed();
        String msgId = config.getChannelId("status-message-id");
        if (!msgId.isEmpty()) {
            ch.editMessageById(msgId, "").setEmbeds(embed)
                    .setActionRow(Button.primary("refresh_status", "Refresh"))
                    .queue(ok -> {}, err -> postNewStatusEmbed(ch, embed));
        } else {
            postNewStatusEmbed(ch, embed);
        }
    }

    private void postNewStatusEmbed(TextChannel ch, MessageEmbed embed) {
        ch.sendMessageEmbeds(embed)
                .setActionRow(Button.primary("refresh_status", "Refresh"))
                .queue(msg -> config.setChannelId("status-message-id", msg.getId()));
    }

    public void autoCreateChannels(Guild guild, java.util.function.Consumer<String> callback) {
        guild.createCategory("Minecraft Bridge").queue(category -> {
            createAndBind(category, "mc-console", "console");
            createAndBind(category, "mc-chat", "chat");
            createAndBind(category, "mc-alerts", "alerts");
            createAndBind(category, "mc-status", "status");
            config.setGuildId(guild.getId());
            callback.accept("Created `Minecraft Bridge` category with `#mc-console`, `#mc-chat`, `#mc-alerts`, and `#mc-status` and bound them automatically.");
        }, err -> callback.accept("Failed to create channels: " + err.getMessage()));
    }

    private void createAndBind(Category category, String name, String configKey) {
        category.createTextChannel(name).queue(ch -> config.setChannelId(configKey, ch.getId()));
    }

    public TextChannel getTextChannel(String key) {
        JDA current = this.jda;
        if (current == null || !isConnected()) return null;
        String id = config.getChannelId(key);
        if (id.isEmpty()) return null;
        return current.getTextChannelById(id);
    }

    public boolean isConnected() {
        return jda != null && jda.getStatus() == JDA.Status.CONNECTED;
    }

    public String getStatusText() {
        if (jda == null) {
            return lastError.isEmpty() ? "Disconnected" : "Error: " + lastError;
        }
        return jda.getStatus().name();
    }

    public String getBotTag() {
        return isConnected() ? jda.getSelfUser().getAsTag() : "N/A";
    }

    public long getGatewayPing() {
        return isConnected() ? jda.getGatewayPing() : -1L;
    }

    public JDA getJda() {
        return jda;
    }

    private void attachAppender() {
        if (appenderAttached) return;
        Logger root = (Logger) LogManager.getRootLogger();
        consoleAppender.start();
        root.addAppender(consoleAppender);
        appenderAttached = true;
    }

    private void detachAppender() {
        if (!appenderAttached) return;
        Logger root = (Logger) LogManager.getRootLogger();
        root.removeAppender(consoleAppender);
        consoleAppender.stop();
        appenderAttached = false;
    }

    private void startConsoleFlusher() {
        consoleExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "DiscordConduit-ConsoleFlush");
            t.setDaemon(true);
            return t;
        });
        long interval = config.getBatchIntervalMs();
        consoleExecutor.scheduleAtFixedRate(this::flushConsoleNow, interval, interval, TimeUnit.MILLISECONDS);
    }

    private void flushConsoleNow() {
        if (!isConnected() || !config.isFeatureEnabled("console-enabled", true)) return;
        TextChannel consoleCh = getTextChannel("console");
        if (consoleCh == null) return;

        for (String batch : consoleAppender.drainBatches()) {
            consoleCh.sendMessage(batch).queue();
        }
    }

    private void startStatusUpdater() {
        statusTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::updateStatusEmbed, 200L, 600L);
    }

    private String formatDuration(long totalSeconds) {
        long h = totalSeconds / 3600;
        long m = (totalSeconds % 3600) / 60;
        long s = totalSeconds % 60;
        return h + "h " + m + "m " + s + "s";
    }
}
