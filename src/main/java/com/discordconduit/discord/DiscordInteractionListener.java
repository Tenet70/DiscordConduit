package com.discordconduit.discord;

import com.discordconduit.DiscordConduitPlugin;
import com.discordconduit.security.PermissionService;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.StringSelectInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.awt.Color;
import java.util.UUID;

/**
 * Handles Discord buttons, select menus, and modals for interactive server control.
 */
public class DiscordInteractionListener extends ListenerAdapter {

    private final DiscordConduitPlugin plugin;
    private final DiscordBotManager bot;
    private final PermissionService permissions;

    public DiscordInteractionListener(
            DiscordConduitPlugin plugin,
            DiscordBotManager bot,
            PermissionService permissions
    ) {
        this.plugin = plugin;
        this.bot = bot;
        this.permissions = permissions;
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String id = event.getComponentId();
        Member member = event.getMember();

        if (id.equals("refresh_status")) {
            if (!permissions.canViewInfo(member)) {
                event.reply("No permission.").setEphemeral(true).queue();
                return;
            }
            event.deferEdit().queue();
            Bukkit.getScheduler().runTask(plugin, () ->
                    event.getHook().editOriginalEmbeds(bot.buildStatusEmbed()).queue()
            );
            return;
        }

        if (id.startsWith("confirm_cmd:")) {
            if (!permissions.canRunConsole(member)) {
                event.reply("No permission.").setEphemeral(true).queue();
                return;
            }
            String cmd = bot.popPendingCommand(id.substring("confirm_cmd:".length()));
            if (cmd == null) {
                event.reply("This confirmation has expired.").setEphemeral(true).queue();
                return;
            }
            bot.executeConsoleCommand(cmd);
            event.editMessage("Executed: `" + cmd + "`").setComponents().queue();
            return;
        }

        if (id.startsWith("cancel_cmd:")) {
            bot.popPendingCommand(id.substring("cancel_cmd:".length()));
            event.editMessage("Command cancelled.").setComponents().queue();
            return;
        }

        if (id.startsWith("world_")) {
            handleWorldButton(event, member, id);
            return;
        }

        if (id.startsWith("p_")) {
            handlePlayerActionButton(event, member, id);
        }
    }

    private void handleWorldButton(ButtonInteractionEvent event, Member member, String id) {
        if (!permissions.canModerate(member)) {
            event.reply("No permission.").setEphemeral(true).queue();
            return;
        }
        String[] parts = id.split(":", 2);
        if (parts.length < 2) return;
        String action = parts[0];
        String worldName = parts[1];

        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            World w = Bukkit.getWorld(worldName);
            if (w == null) {
                event.getHook().sendMessage("World not found: " + worldName).queue();
                return;
            }
            switch (action) {
                case "world_day" -> {
                    w.setTime(1000L);
                    event.getHook().sendMessage("Set **" + worldName + "** time to Day.").queue();
                }
                case "world_night" -> {
                    w.setTime(13000L);
                    event.getHook().sendMessage("Set **" + worldName + "** time to Night.").queue();
                }
                case "world_clear" -> {
                    w.setStorm(false);
                    w.setThundering(false);
                    event.getHook().sendMessage("Cleared weather in **" + worldName + "**.").queue();
                }
            }
        });
    }

    private void handlePlayerActionButton(ButtonInteractionEvent event, Member member, String id) {
        if (!permissions.canModerate(member)) {
            event.reply("No permission.").setEphemeral(true).queue();
            return;
        }
        String[] parts = id.split(":", 2);
        if (parts.length < 2) return;
        String action = parts[0];
        UUID uuid = UUID.fromString(parts[1]);

        if (action.equals("p_kick")) {
            TextInput reason = TextInput.create("reason", "Kick Reason", TextInputStyle.SHORT)
                    .setPlaceholder("Reason for kicking player")
                    .setRequired(false)
                    .build();
            event.replyModal(Modal.create("modal_kick:" + uuid, "Kick Player")
                    .addComponents(ActionRow.of(reason)).build()).queue();
            return;
        }

        if (action.equals("p_ban")) {
            TextInput reason = TextInput.create("reason", "Ban Reason", TextInputStyle.SHORT)
                    .setPlaceholder("Reason for banning player")
                    .setRequired(false)
                    .build();
            event.replyModal(Modal.create("modal_ban:" + uuid, "Ban Player")
                    .addComponents(ActionRow.of(reason)).build()).queue();
            return;
        }

        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) {
                event.getHook().sendMessage("That player is no longer online.").queue();
                return;
            }
            switch (action) {
                case "p_heal" -> {
                    p.setHealth(20.0);
                    p.setFireTicks(0);
                    event.getHook().sendMessage("Healed **" + p.getName() + "**.").queue();
                }
                case "p_feed" -> {
                    p.setFoodLevel(20);
                    p.setSaturation(20f);
                    event.getHook().sendMessage("Fed **" + p.getName() + "**.").queue();
                }
                case "p_gm" -> {
                    GameMode next = p.getGameMode() == GameMode.CREATIVE ? GameMode.SURVIVAL : GameMode.CREATIVE;
                    p.setGameMode(next);
                    event.getHook().sendMessage("Set **" + p.getName() + "** gamemode to **" + next.name() + "**.").queue();
                }
                case "p_inv" -> {
                    StringBuilder inv = new StringBuilder();
                    for (ItemStack item : p.getInventory().getContents()) {
                        if (item != null && !item.getType().isAir()) {
                            inv.append("• ").append(item.getType().name()).append(" x").append(item.getAmount()).append("\n");
                        }
                    }
                    EmbedBuilder eb = new EmbedBuilder()
                            .setTitle(p.getName() + "'s Inventory")
                            .setDescription(inv.isEmpty() ? "_Inventory is empty_" :
                                    (inv.length() > 3800 ? inv.substring(0, 3800) + "\n..." : inv.toString()))
                            .setColor(new Color(241, 196, 15));
                    event.getHook().sendMessageEmbeds(eb.build()).queue();
                }
            }
        });
    }

    @Override
    public void onStringSelectInteraction(StringSelectInteractionEvent event) {
        if (!event.getComponentId().equals("player_select")) return;
        if (!permissions.canViewInfo(event.getMember())) {
            event.reply("No permission.").setEphemeral(true).queue();
            return;
        }
        UUID uuid = UUID.fromString(event.getValues().get(0));
        event.deferReply(true).queue();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) {
                event.getHook().sendMessage("That player is no longer online.").queue();
                return;
            }
            event.getHook().sendMessageEmbeds(SlashCommandHandler.buildPlayerEmbed(p).build())
                    .addActionRow(
                            Button.success("p_heal:" + uuid, "Heal"),
                            Button.success("p_feed:" + uuid, "Feed"),
                            Button.primary("p_gm:" + uuid, "Toggle Creative"),
                            Button.secondary("p_inv:" + uuid, "Inventory")
                    )
                    .addActionRow(
                            Button.danger("p_kick:" + uuid, "Kick"),
                            Button.danger("p_ban:" + uuid, "Ban")
                    ).queue();
        });
    }

    @Override
    public void onModalInteraction(ModalInteractionEvent event) {
        String id = event.getModalId();
        if (!permissions.canModerate(event.getMember())) {
            event.reply("No permission.").setEphemeral(true).queue();
            return;
        }
        String reason = event.getValue("reason") != null ? event.getValue("reason").getAsString().trim() : "";
        if (reason.isEmpty()) {
            reason = "Action by " + event.getMember().getEffectiveName() + " via Discord";
        }
        String finalReason = reason;

        if (id.startsWith("modal_kick:")) {
            UUID uuid = UUID.fromString(id.substring("modal_kick:".length()));
            event.deferReply(true).queue();
            Bukkit.getScheduler().runTask(plugin, () -> {
                Player p = Bukkit.getPlayer(uuid);
                if (p == null) {
                    event.getHook().sendMessage("Player is no longer online.").queue();
                    return;
                }
                String name = p.getName();
                p.kickPlayer(ChatColor.RED + finalReason);
                event.getHook().sendMessage("Kicked **" + name + "** (" + finalReason + ").").queue();
            });
            return;
        }

        if (id.startsWith("modal_ban:")) {
            UUID uuid = UUID.fromString(id.substring("modal_ban:".length()));
            event.deferReply(true).queue();
            Bukkit.getScheduler().runTask(plugin, () -> {
                Player p = Bukkit.getPlayer(uuid);
                String name = p != null ? p.getName() : Bukkit.getOfflinePlayer(uuid).getName();
                if (name == null) {
                    event.getHook().sendMessage("Could not resolve player name.").queue();
                    return;
                }
                Bukkit.getBanList(BanList.Type.NAME).addBan(name, finalReason, null, event.getMember().getEffectiveName());
                if (p != null) {
                    p.kickPlayer(ChatColor.RED + "Banned: " + finalReason);
                }
                event.getHook().sendMessage("Banned **" + name + "** (" + finalReason + ").").queue();
            });
        }
    }
}
