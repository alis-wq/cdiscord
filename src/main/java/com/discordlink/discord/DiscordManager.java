package com.discordlink.discord;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.utils.PlaceholderProcessor;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.cache.CacheFlag;
import net.dv8tion.jda.api.entities.MessageEmbed;

import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.Permission;
import java.util.EnumSet;
import java.util.List;
import java.util.ArrayList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import com.discordlink.managers.Report;

import java.awt.Color;
import java.time.Instant;

public class DiscordManager {

    private final DiscordLinkPlugin plugin;
    private final PlaceholderProcessor placeholderProcessor;
    private JDA jda;
    private DiscordQueue queue;
    private int activityTaskId = -1;
    private final List<EmbedBuilder> logBuffer = new ArrayList<>();
    private int logBufferTaskId = -1;

    public DiscordManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        this.queue = new DiscordQueue(plugin, this);
        this.placeholderProcessor = new PlaceholderProcessor(plugin);
    }

    public void start() {
        String token = plugin.getConfig().getString("bot_token", "");
        if (token.isEmpty() || token.equals("BOT_TOKEN_HERE")) {
            plugin.getLogger().warning("Bot Token is invalid or not set in config.yml!");
            return;
        }

        try {
            String activityTemplate = plugin.getConfig().getString("bot_activity", "Discord Link System");
            String processedActivity = placeholderProcessor
                    .process(activityTemplate != null ? activityTemplate : "Discord Link System");

            String safeActivity = (processedActivity != null && !processedActivity.trim().isEmpty()) ? processedActivity
                    : "Discord Link System";

            jda = JDABuilder.createDefault(token)
                    .enableIntents(GatewayIntent.GUILD_MEMBERS, GatewayIntent.GUILD_MESSAGES,
                            GatewayIntent.MESSAGE_CONTENT)
                    .disableCache(CacheFlag.ACTIVITY, CacheFlag.VOICE_STATE,
                            CacheFlag.EMOJI, CacheFlag.STICKER,
                            CacheFlag.CLIENT_STATUS, CacheFlag.ONLINE_STATUS,
                            CacheFlag.SCHEDULED_EVENTS)
                    .setActivity(Activity.playing(safeActivity))
                    .addEventListeners(new DiscordListener(plugin))
                    .build();

            jda.awaitReady();
            plugin.getLogger().info("Successfully connected to Discord as " + jda.getSelfUser().getName());

            // Start periodic activity update task (every 60 seconds)
            startActivityUpdateTask();

            // Start log buffer flush task (every 5 seconds)
            startLogBufferTask();

        } catch (Exception e) {
            plugin.getLogger()
                    .severe("Failed to connect to Discord! Check your Bot Token and Intents.");
            e.printStackTrace();
        }
    }

    /**
     * Update the bot's activity with placeholder support.
     * Called periodically to refresh dynamic values like player count.
     */
    public void updateActivity() {
        if (jda == null)
            return;

        String activityTemplate = plugin.getConfig().getString("bot_activity", "Discord Link System");
        String processedActivity = placeholderProcessor
                .process(activityTemplate != null ? activityTemplate : "Discord Link System");

        String safeActivity = (processedActivity != null && !processedActivity.trim().isEmpty()) ? processedActivity
                : "Discord Link System";

        jda.getPresence().setActivity(Activity.playing(safeActivity));
    }

    /**
     * Start the periodic activity update task.
     * Updates every 60 seconds to refresh placeholder values.
     */
    private void startActivityUpdateTask() {
        if (activityTaskId != -1) {
            plugin.getServer().getScheduler().cancelTask(activityTaskId);
        }

        // Update every 60 seconds (1200 ticks)
        activityTaskId = plugin.getServer().getScheduler()
                .runTaskTimerAsynchronously(plugin, this::updateActivity, 1200L, 1200L).getTaskId();
    }

    /**
     * Get the PlaceholderProcessor instance.
     * 
     * @return PlaceholderProcessor instance
     */
    public PlaceholderProcessor getPlaceholderProcessor() {
        return placeholderProcessor;
    }

    public void shutdown() {
        // Cancel activity update task
        if (activityTaskId != -1) {
            plugin.getServer().getScheduler().cancelTask(activityTaskId);
            activityTaskId = -1;
        }

        if (jda != null) {
            jda.shutdown();
            jda = null;
        }
    }

    public void reload() {
        shutdown();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, this::start);
    }

    public JDA getJda() {
        return jda;
    }

    public void sendLogMessage(String title, String description, Color color, String footer) {
        String channelId = plugin.getConfig().getString("match_channel_id", "");
        if (channelId.isEmpty())
            return;

        queue.add(() -> {
            if (jda == null)
                return;
            TextChannel activeChannel = jda.getTextChannelById(channelId);
            if (activeChannel != null) {
                EmbedBuilder eb = new EmbedBuilder();
                eb.setTitle(title);
                eb.setDescription(description);
                eb.setColor(color);
                if (footer != null)
                    eb.setFooter(footer);
                eb.setTimestamp(Instant.now());

                activeChannel.sendMessageEmbeds(eb.build()).queue();
            }
        });
    }

    public void sendEventLog(EmbedBuilder eb) {
        if (!plugin.getConfig().getBoolean("logs_enabled", true))
            return;
        String channelId = plugin.getConfig().getString("log_channel_id", "");
        if (channelId.isEmpty())
            return;

        eb.setTimestamp(Instant.now());
        synchronized (logBuffer) {
            logBuffer.add(eb);
        }
    }

    private void startLogBufferTask() {
        if (logBufferTaskId != -1) {
            Bukkit.getScheduler().cancelTask(logBufferTaskId);
        }
        logBufferTaskId = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            flushLogBuffer();
        }, 100L, 100L).getTaskId(); // Her 5 saniyede bir (100 tick)
    }

    private void flushLogBuffer() {
        List<EmbedBuilder> toSend;
        synchronized (logBuffer) {
            if (logBuffer.isEmpty())
                return;
            toSend = new ArrayList<>(logBuffer);
            logBuffer.clear();
        }

        String channelId = plugin.getConfig().getString("log_channel_id", "");
        if (channelId.isEmpty() || jda == null)
            return;

        TextChannel channel = jda.getTextChannelById(channelId);
        if (channel == null)
            return;

        // Discord max 10 embed per message
        for (int i = 0; i < toSend.size(); i += 10) {
            int end = Math.min(i + 10, toSend.size());
            List<MessageEmbed> embeds = new ArrayList<>();
            for (int j = i; j < end; j++) {
                embeds.add(toSend.get(j).build());
            }
            channel.sendMessageEmbeds(embeds).queue();
        }
    }

    public void sendLogEmbed(EmbedBuilder eb) {
        String channelId = plugin.getConfig().getString("match_channel_id", "");
        if (channelId.isEmpty())
            return;

        queue.add(() -> {
            if (jda == null)
                return;
            TextChannel activeChannel = jda.getTextChannelById(channelId);
            if (activeChannel != null) {
                eb.setTimestamp(Instant.now());
                activeChannel.sendMessageEmbeds(eb.build()).queue();
            }
        });
    }

    public void sendDirectMessage(String discordId, EmbedBuilder embed) {
        if (discordId == null || discordId.isEmpty() || jda == null)
            return;
        queue.add(() -> {
            jda.retrieveUserById(discordId).queue(user -> {
                user.openPrivateChannel().queue(channel -> {
                    channel.sendMessageEmbeds(embed.build()).queue();
                });
            }, failure -> {
                plugin.getLogger().warning("Could not send DM to " + discordId);
            });
        });
    }

    public void sendDirectTextMessage(String discordId, String message,
            java.util.function.Consumer<Void> onSuccess, java.util.function.Consumer<String> onFailure) {
        if (discordId == null || discordId.isEmpty() || jda == null) {
            if (onFailure != null)
                onFailure.accept("Bot bağlı değil veya geçersiz Discord ID");
            return;
        }
        queue.add(() -> {
            jda.retrieveUserById(discordId).queue(user -> {
                user.openPrivateChannel().queue(channel -> {
                    channel.sendMessage(message).queue(
                            success -> {
                                if (onSuccess != null)
                                    onSuccess.accept(null);
                            },
                            error -> {
                                plugin.getLogger()
                                        .warning("Could not send text DM to " + discordId + ": " + error.getMessage());
                                if (onFailure != null)
                                    onFailure.accept(error.getMessage());
                            });
                }, error -> {
                    plugin.getLogger().warning("Could not open DM channel for " + discordId);
                    if (onFailure != null)
                        onFailure.accept("DM kanalı açılamadı");
                });
            }, failure -> {
                plugin.getLogger().warning("Could not find user " + discordId);
                if (onFailure != null)
                    onFailure.accept("Kullanıcı bulunamadı");
            });
        });
    }

    public void findMemberByName(String username,
            java.util.function.Consumer<net.dv8tion.jda.api.entities.Member> onSuccess,
            java.util.function.Consumer<String> onFailure) {
        if (jda == null) {
            if (onFailure != null)
                onFailure.accept("Bot bağlı değil");
            return;
        }

        String guildId = plugin.getConfig().getString("guild_id", "");
        if (guildId.isEmpty()) {
            if (onFailure != null)
                onFailure.accept("Guild ID ayarlanmamış");
            return;
        }

        Guild guild = jda.getGuildById(guildId);
        if (guild == null) {
            if (onFailure != null)
                onFailure.accept("Guild bulunamadı");
            return;
        }

        // Strip discriminator if present (e.g., "User#1234" -> "User")
        String searchName = username.contains("#") ? username.split("#")[0] : username;
        String searchLower = searchName.toLowerCase();

        guild.retrieveMembersByPrefix(searchName, 10).onSuccess(members -> {
            if (members.isEmpty()) {
                if (onFailure != null)
                    onFailure.accept("Kullanıcı bulunamadı: " + username);
                return;
            }
            // Find exact match first
            for (net.dv8tion.jda.api.entities.Member m : members) {
                if (m.getUser().getName().equalsIgnoreCase(searchLower)
                        || m.getEffectiveName().equalsIgnoreCase(searchLower)) {
                    if (onSuccess != null)
                        onSuccess.accept(m);
                    return;
                }
            }
            // If no exact match, use first result
            if (onSuccess != null)
                onSuccess.accept(members.get(0));
        }).onError(error -> {
            if (onFailure != null)
                onFailure.accept("Arama hatası: " + error.getMessage());
        });
    }

    public void sendChannelMessage(String channelId, String message,
            java.util.function.Consumer<Void> onSuccess, java.util.function.Consumer<String> onFailure) {
        if (channelId == null || channelId.isEmpty() || jda == null) {
            if (onFailure != null)
                onFailure.accept("Bot bağlı değil veya geçersiz kanal ID");
            return;
        }
        queue.add(() -> {
            TextChannel channel = jda.getTextChannelById(channelId);
            if (channel == null) {
                plugin.getLogger().warning("Channel not found: " + channelId);
                if (onFailure != null)
                    onFailure.accept("Kanal bulunamadı: " + channelId);
                return;
            }
            channel.sendMessage(message).queue(
                    success -> {
                        if (onSuccess != null)
                            onSuccess.accept(null);
                    },
                    error -> {
                        plugin.getLogger()
                                .warning("Could not send message to channel " + channelId + ": " + error.getMessage());
                        if (onFailure != null)
                            onFailure.accept(error.getMessage());
                    });
        });
    }

    public String getUserTag(String discordId) {
        if (discordId == null || discordId.isEmpty() || jda == null)
            return discordId != null ? discordId : "";
        User user = jda.getUserById(discordId);
        return user != null ? user.getName() : discordId;
    }

    public String getUserMention(String discordId) {
        return "<@" + discordId + ">";
    }

    public void createTicketChannel(Report report, String message) {
        createTicketChannel(report, message, null);
    }

    public void createTicketChannel(Report report, String message, String openerDiscordId) {
        // Update Scoreboard immediately if player is online, regardless of Discord
        // status
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(report.getPlayerUuid());
            if (player != null) {
                plugin.getReportScoreboard().showScoreboard(player, report.getReportId(), true);
            }
        });

        if (jda == null)
            return;

        String guildId = plugin.getConfig().getString("guild_id");
        String categoryId = plugin.getConfig().getString("ticket_category_id");

        if (guildId == null || categoryId == null || guildId.isEmpty() || categoryId.isEmpty())
            return;

        Guild guild = jda.getGuildById(guildId);
        if (guild == null)
            return;

        Category category = guild.getCategoryById(categoryId);
        if (category == null)
            return;

        String channelName = "ticket-" + report.getPlayerName().toLowerCase() + "-" + report.getReportId();

        final String finalOpenerDiscordId = openerDiscordId;

        guild.createTextChannel(channelName, category)
                .addPermissionOverride(guild.getPublicRole(), null, EnumSet.of(Permission.VIEW_CHANNEL))
                .queue(channel -> {
                    // Support Role Permissions (List)
                    java.util.List<String> supportRoleIds = getSupportRoleIds();

                    for (String roleId : supportRoleIds) {

                        try {
                            Role supportRole = guild.getRoleById(roleId);
                            if (supportRole != null) {
                                channel.upsertPermissionOverride(supportRole)
                                        .setAllowed(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND)
                                        .queue();
                            }
                        } catch (Exception e) {
                            plugin.getLogger().warning("Error adding permission for Role ID: " + roleId);
                        }
                    }

                    // Ticket Owner Permissions - linked hesap veya discord opener
                    String discordId = plugin.getLinkManager().getDiscordId(report.getPlayerUuid());
                    // Linked hesap yoksa, ticket'ı açan Discord kullanıcısını kullan
                    if (discordId == null && finalOpenerDiscordId != null) {
                        discordId = finalOpenerDiscordId;
                    }
                    final String finalDiscordId = discordId;
                    if (finalDiscordId != null) {
                        guild.retrieveMemberById(finalDiscordId).queue(member -> {
                            if (member != null) {
                                channel.upsertPermissionOverride(member)
                                        .setAllowed(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND)
                                        .queue();
                            }
                        }, error -> {
                            plugin.getLogger().warning("Failed to find member for ID: " + finalDiscordId);
                        });
                    }

                    // Store Channel ID
                    plugin.getReportManager().setReportChannel(report.getReportId(), channel.getId());

                    // Send Embed
                    sendTicketEmbed(report, message, channel);
                });
    }

    private void sendTicketEmbed(Report report, String message, TextChannel channel) {
        // 5. Etiketleme Mesajı
        java.util.List<String> supportRoleIds = getSupportRoleIds();

        StringBuilder mentionBuilder = new StringBuilder();
        boolean mentionSent = false;

        for (String roleId : supportRoleIds) {
            try {
                Role role = channel.getGuild().getRoleById(roleId);
                if (role != null) {
                    mentionBuilder.append(role.getAsMention()).append(" ");
                    mentionSent = true;
                } else {
                    plugin.getLogger().warning("[Ticket] Could not find Support Role with ID: " + roleId
                            + ". Check your config.yml!");
                }
            } catch (Exception e) {
                plugin.getLogger().warning("[Ticket] Error fetching role " + roleId + ": " + e.getMessage());
            }
        }

        if (mentionSent) {
            mentionBuilder.append("🎫 Yeni destek talebi açıldı!");
            channel.sendMessage(mentionBuilder.toString()).queue();
        } else {
            // Fallback to Owner if no support roles were successfully mentioned
            channel.getGuild().retrieveOwner().queue(owner -> {
                if (owner != null) {
                    channel.sendMessage(owner.getAsMention()
                            + " 🎫 Yeni destek talebi açıldı! (Support roles not configured/found)").queue();
                }
            });
        }

        EmbedBuilder embed = new EmbedBuilder();
        embed.setTitle(plugin.getConfig().getString("embed.title", "Ticket System"));

        // Phase 4: Use display name (DC or MC based on source)
        String desc = "**" + report.getDisplayName() + "**: " + message;
        // Phase 5b: Embed character limit safety (max 4096)
        if (desc.length() > 4093)
            desc = desc.substring(0, 4093) + "...";
        embed.setDescription(desc);

        embed.addField("Rapor ID", "#" + report.getReportId(), true);

        String discordId = plugin.getLinkManager().getDiscordId(report.getPlayerUuid());
        String discordTag = (discordId != null) ? "<@" + discordId + ">" : "(Bağlı Değil)";
        embed.addField("Discord", discordTag, true);

        // Phase 4: Discord-first source indicator
        if (report.isOpenedFromDiscord()) {
            embed.addField("📌 Kaynak", "Discord", true);
        }

        // Phase 2: Location field
        embed.addField("📍 Konum", report.getLocationString(), true);

        // Phase 2: Language field
        embed.addField("🌐 Dil", report.getLanguage(), true);

        embed.setColor(
                plugin.getMessageManager().parseHexColorToAwt(plugin.getConfig().getString("embed.color", "#2C8888")));
        embed.setTimestamp(Instant.now());

        channel.sendMessageEmbeds(embed.build())
                .setActionRow(Button.secondary("openclose", "🛡️ Kapat"))
                .queue();

        if (plugin.getTicketStatistics() != null) {
            plugin.getTicketStatistics().recordNewTicket();
        }
    }

    public void closeTicket(Report report, String closedBy) {
        if (report == null)
            return;

        // 1. Generate Transcript
        String transcriptUrl = null;
        if (plugin.getTranscriptManager() != null) {
            String token = plugin.getTranscriptManager().createTranscriptToken(report.getReportId());
            transcriptUrl = plugin.getTranscriptManager().getTranscriptUrl(token);
        }

        // 2. Mark as closed in DB
        plugin.getReportManager().closeReport(report.getReportId());

        // Statistics
        if (plugin.getTicketStatistics() != null) {
            plugin.getTicketStatistics().onTicketClosed(report.getReportId());
        }

        final String finalTranscriptUrlInGame = transcriptUrl;
        // 4. Notify In-Game
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player mcPlayer = Bukkit.getPlayer(report.getPlayerUuid());
            if (mcPlayer != null) {
                mcPlayer.sendMessage("§c⚠ Destek talebiniz #" + report.getReportId() + " kapatıldı!");
                if (finalTranscriptUrlInGame != null) {
                    mcPlayer.sendMessage("§e📄 Transcript: §b" + finalTranscriptUrlInGame);
                }
                plugin.getReportScoreboard().hideScoreboard(mcPlayer);
            }

            // Notify the admin who closed it, if they are online and different from the
            // creator
            if (finalTranscriptUrlInGame != null && closedBy != null && !closedBy.equals("Konsol/Discord")) {
                Player adminPlayer = Bukkit.getPlayerExact(closedBy);
                if (adminPlayer != null && !adminPlayer.equals(mcPlayer)) {
                    adminPlayer.sendMessage("§aTicket #" + report.getReportId() + " başarıyla kapatıldı.");
                    adminPlayer.sendMessage("§e📄 Transcript: §b" + finalTranscriptUrlInGame);
                }
            }

            plugin.getReportScoreboard().cleanAdminWatching(report.getReportId());
        });

        if (jda == null)
            return;

        String guildId = plugin.getConfig().getString("guild_id");
        if (guildId == null || guildId.isEmpty())
            return;

        Guild guild = jda.getGuildById(guildId);
        if (guild == null)
            return;

        String channelId = report.getDiscordChannelId();
        if (channelId == null || channelId.isEmpty())
            return;

        TextChannel channel = guild.getTextChannelById(channelId);
        if (channel == null)
            return;

        // 2. Notify User via DM
        String discordId = plugin.getLinkManager().getDiscordId(report.getPlayerUuid());
        if (discordId != null) {
            final String finalTranscriptUrl = transcriptUrl;
            jda.retrieveUserById(discordId).queue(user -> {
                EmbedBuilder dmEmbed = new EmbedBuilder();
                dmEmbed.setTitle("Ticket Kapatıldı #" + report.getReportId());
                dmEmbed.setDescription("Destek talebiniz kapatıldı.");
                dmEmbed.setColor(Color.RED);
                dmEmbed.addField("Kapatan", closedBy, true);

                if (finalTranscriptUrl != null) {
                    dmEmbed.addField("📄 Transcript", "[Görüntüle](" + finalTranscriptUrl + ")", false);
                }

                user.openPrivateChannel().queue(dmChannel -> {
                    dmChannel.sendMessageEmbeds(dmEmbed.build()).queue(null, e -> {
                    });
                });
            }, e -> {
            });
        }

        // 5. Check Archival vs Deletion
        boolean directDelete = plugin.getConfig().getBoolean("direct_delete_on_close", false);
        String archiveCategoryId = plugin.getConfig().getString("archive_category_id", "");
        boolean archiveMode = !directDelete && !archiveCategoryId.isEmpty();

        if (archiveMode) {
            // ARCHIVE MODE

            // Send "Ticket Closed" Embed FIRST (before moving channel to avoid permission
            // issues)
            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("Ticket Kapatıldı");
            embed.setDescription(
                    "Oda oyuncudan gizlendi. Tekrar açmak, silmek veya transcript almak için butonları kullanın.");
            embed.setColor(Color.RED);
            embed.setFooter("Kapatan: " + closedBy);
            embed.setTimestamp(Instant.now());
            if (transcriptUrl != null)
                embed.addField("📄 Transcript", "[Chat logunu görüntüle](" + transcriptUrl + ")", false);

            channel.sendMessageEmbeds(embed.build())
                    .setActionRow(
                            Button.success("reopen", "🔓 Tekrar Aç"),
                            Button.danger("delete", "🗑️ Kanalı Sil"))
                    .queue();
            channel.sendMessage("✅ Rapor #" + report.getReportId() + " kapatıldı!").queue();

            // Move channel to archive category
            Category archiveCategory = guild.getCategoryById(archiveCategoryId);
            if (archiveCategory != null) {
                channel.getManager().setParent(archiveCategory).queue();
            }

            // Remove User Permissions (use retrieveMemberById to avoid cache miss)
            if (discordId != null) {
                final String finalDiscordIdForPerm = discordId;
                guild.retrieveMemberById(discordId).queue(member -> {
                    if (member == null)
                        return;

                    boolean isStaff = member.hasPermission(Permission.ADMINISTRATOR)
                            || member.hasPermission(Permission.MANAGE_CHANNEL);
                    if (!isStaff) {
                        java.util.List<String> supportRoleIds = getSupportRoleIds();

                        for (String roleId : supportRoleIds) {
                            for (Role r : member.getRoles()) {
                                if (r.getId().equals(roleId)) {
                                    isStaff = true;
                                    break;
                                }
                            }
                            if (isStaff)
                                break;
                        }
                    }

                    if (!isStaff) {
                        channel.upsertPermissionOverride(member).setDenied(Permission.VIEW_CHANNEL).queue();
                    }
                }, error -> {
                    plugin.getLogger().warning("[CDiscord] Could not retrieve member " + finalDiscordIdForPerm
                            + " for permission removal: " + error.getMessage());
                });
            }

        } else {
            // DELETE MODE
            channel.sendMessage(
                    "🔒 **Ticket kapatıldı.** (Arşiv kategorisi ayarlanmadığı için siliniyor...)\n📄 Transcript: "
                            + (transcriptUrl != null ? transcriptUrl : "Oluşturulamadı"))
                    .queue();
            channel.delete().queueAfter(5, java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    public java.util.List<String> getSupportRoleIds() {
        java.util.List<String> validRoles = new java.util.ArrayList<>();
        java.util.List<String> configRoles = plugin.getConfig().getStringList("support_roles");
        if (configRoles != null) {
            for (String roleId : configRoles) {
                if (roleId != null && !roleId.isEmpty() && roleId.matches("\\d+") && !roleId.equals("ROLE_ID_1")
                        && !roleId.equals("ROLE_ID_2")) {
                    validRoles.add(roleId);
                }
            }
        }
        String oldRole = plugin.getConfig().getString("support_role_id");
        if (oldRole != null && !oldRole.isEmpty() && oldRole.matches("\\d+")) {
            if (!validRoles.contains(oldRole)) {
                validRoles.add(oldRole);
            }
        }
        return validRoles;
    }
}
