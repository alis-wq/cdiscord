package com.discordlink.discord;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.managers.Report;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent;

import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.InteractionHook;
import net.dv8tion.jda.api.interactions.callbacks.IModalCallback;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.awt.Color;
import java.time.Instant;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.annotation.Nonnull;

/**
 * Discord olaylarını dinleyen sınıf
 */
public class DiscordListener extends ListenerAdapter {

    private final DiscordLinkPlugin plugin;

    public DiscordListener(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Safely handles interaction responses in a multi-server environment.
     * Prevents "Unknown Interaction" (10062) errors when multiple servers try to
     * respond.
     */
    private void safeReply(IReplyCallback event, EmbedBuilder embed, boolean ephemeral) {
        event.replyEmbeds(embed.build()).setEphemeral(ephemeral).queue(null, e -> {
            if (e instanceof ErrorResponseException) {
                ErrorResponseException ere = (ErrorResponseException) e;
                if (ere.getErrorCode() == 10062 || ere.getErrorCode() == 40060) {
                    // 10062 = UNKNOWN_INTERACTION, 40060 = INTERACTION_ALREADY_ACKNOWLEDGED
                    // Another server already handled this.
                    return;
                }
            }
            // Log other errors
            plugin.getLogger().warning("Discord Interaction Error: " + e.getMessage());
        });
    }

    private void safeReplyModal(IModalCallback event, Modal modal) {
        event.replyModal(modal).queue(null, e -> {
            if (e instanceof ErrorResponseException) {
                ErrorResponseException ere = (ErrorResponseException) e;
                if (ere.getErrorCode() == 10062 || ere.getErrorCode() == 40060)
                    return;
            }
            plugin.getLogger().warning("Discord Modal Interaction Error: " + e.getMessage());
        });
    }

    private void safeReply(IReplyCallback event, String message, boolean ephemeral) {
        event.reply(message).setEphemeral(ephemeral).queue(null, e -> {
            if (e instanceof ErrorResponseException) {
                ErrorResponseException ere = (ErrorResponseException) e;
                if (ere.getErrorCode() == 10062 || ere.getErrorCode() == 40060)
                    return;
            }
            plugin.getLogger().warning("Discord Interaction Error: " + e.getMessage());
        });
    }

    @Override
    public void onMessageReceived(@Nonnull MessageReceivedEvent event) {
        if (event.getAuthor().isBot())
            return;

        String msg = event.getMessage().getContentRaw();
        String channelId = event.getChannel().getId();

        // Auto-Thread: Belirlenen kanallarda her mesaja otomatik thread aç
        java.util.List<String> autoThreadChannels = plugin.getConfig().getStringList("auto_thread_channels");
        if (autoThreadChannels.contains(channelId)) {
            net.dv8tion.jda.api.entities.Message message = event.getMessage();
            // Thread adı: mesajın ilk 100 karakteri veya kullanıcı adı
            String threadName = msg.length() > 100 ? msg.substring(0, 97) + "..." : msg;
            if (threadName.isEmpty()) {
                threadName = event.getAuthor().getName() + " - Konu";
            }
            message.createThreadChannel(threadName).queue(
                    thread -> {
                        // Thread açıldı
                    },
                    error -> plugin.getLogger()
                            .warning("[CDiscord] Auto-thread oluşturulamadı: " + error.getMessage()));
        }

        // Auto-Reaction: Belirlenen kanallarda her mesaja sunucu emojisi tepkisi ekle
        java.util.List<String> autoReactionChannels = plugin.getConfig().getStringList("auto_reaction_channels");
        if (autoReactionChannels.contains(channelId)) {
            String upName = plugin.getConfig().getString("auto_reaction_upvote", "0up");
            String downName = plugin.getConfig().getString("auto_reaction_downvote", "0down");
            net.dv8tion.jda.api.entities.Guild guild = event.getGuild();

            // Sunucu emojilerini bul, bulamazsa Unicode fallback
            java.util.List<net.dv8tion.jda.api.entities.emoji.RichCustomEmoji> upEmojis = guild.getEmojisByName(upName,
                    true);
            java.util.List<net.dv8tion.jda.api.entities.emoji.RichCustomEmoji> downEmojis = guild
                    .getEmojisByName(downName, true);

            if (!upEmojis.isEmpty()) {
                event.getMessage().addReaction(upEmojis.get(0)).queue();
            } else {
                // Fallback: Unicode emoji
                event.getMessage().addReaction(net.dv8tion.jda.api.entities.emoji.Emoji.fromUnicode("👍")).queue();
            }

            if (!downEmojis.isEmpty()) {
                event.getMessage().addReaction(downEmojis.get(0)).queue();
            } else {
                // Fallback: Unicode emoji
                event.getMessage().addReaction(net.dv8tion.jda.api.entities.emoji.Emoji.fromUnicode("👎")).queue();
            }
        }

        // Link komutları
        handleLinkCommands(event, msg);

        // Ticket kanalı mesajları
        if (plugin.getReportManager() != null) {
            Report report = plugin.getReportManager().getReportByChannel(channelId);
            if (report != null && report.isOpen()) {
                // Bot mesajlarını atla
                if (msg.startsWith("**"))
                    return;

                Member member = event.getMember();
                String authorName = (member != null && member.getEffectiveName() != null)
                        ? member.getEffectiveName()
                        : event.getAuthor().getName();

                // Bağlı MC hesabı varsa ismini al
                String discordId = event.getAuthor().getId();
                UUID mcUuid = plugin.getLinkManager().getMinecraftUuid(discordId);

                if (mcUuid != null) {
                    OfflinePlayer mcPlayer = Bukkit.getOfflinePlayer(mcUuid);
                    // OfflinePlayer.getName() null dönebilir, eğer sunucuya hiç girmediyse veya
                    // cache temizlendi ise
                    if (mcPlayer.getName() != null) {
                        authorName = mcPlayer.getName();
                    } else {
                        // Eğer isim null ise, link manager'dan veya başka bir yerden bulmaya
                        // çalışabiliriz
                        // Ama şimdilik Discord ismini kullanmak zorunda kalırız veya "Unknown" deriz.
                        // Ancak rapor sisteminde oyuncu zaten kayıtlı olmalı.
                        // Raport'a bakalım, belki rapor sahibi odur?
                        if (report.getPlayerUuid().equals(mcUuid)) {
                            authorName = report.getPlayerName();
                        }
                    }
                }

                // Mention'ları formatla (ID yerine @İsim göster)
                String cleanMsg = formatMentions(event.getMessage(), msg);

                // Mesajı kaydet
                String formattedMessage = "§c" + authorName + "§7: §f" + cleanMsg;
                report.addMessage(event.getMessageId(), formattedMessage);
                plugin.getReportManager().markNeedsSave();

                // İstatistik takibi - Admin mesajlarını kaydet
                if (plugin.getTicketStatistics() != null) {
                    // Eğer mesaj gönderen ticket sahibi değilse, admin olarak say
                    if (mcUuid == null || !mcUuid.equals(report.getPlayerUuid())) {
                        plugin.getTicketStatistics().recordAdminMessage(discordId, report.getReportId(), msg);
                    } else {
                        plugin.getTicketStatistics().recordPlayerMessage();
                    }
                }

                // Lambda için final kopyalar
                final String finalAuthorName = authorName;
                final String finalCleanMsg = cleanMsg;

                // Raporu izleyen tüm admin/oyuncuların scoreboard'ını güncelle
                Bukkit.getScheduler().runTask(plugin, () -> {
                    // MC oyuncusuna bildir ve scoreboard'ı ZORLA GÖSTER (toggle açık olsa bile yeni
                    // mesajda açılır)
                    Player reportOwner = Bukkit.getPlayer(report.getPlayerUuid());
                    if (reportOwner != null && reportOwner.isOnline()) {
                        reportOwner.sendMessage("§a[Destek] §c" + finalAuthorName + "§7: §f" + finalCleanMsg);
                        plugin.getReportScoreboard().showScoreboard(reportOwner, report.getReportId(), true); // Force
                                                                                                              // show
                    }
                    plugin.getReportScoreboard().refreshWatchers(report.getReportId());
                });
            }
        }
    }

    @Override
    public void onMessageDelete(@Nonnull net.dv8tion.jda.api.events.message.MessageDeleteEvent event) {
        if (plugin.getReportManager() == null)
            return;
        String channelId = event.getChannel().getId();
        Report report = plugin.getReportManager().getReportByChannel(channelId);
        if (report == null || !report.isOpen())
            return;

        String deletedMsgId = event.getMessageId();
        boolean removed = report.removeByDiscordMessageId(deletedMsgId);

        if (removed) {
            plugin.getReportManager().markNeedsSave();
            // Scoreboard güncelle
            Bukkit.getScheduler().runTask(plugin, () -> {
                plugin.getReportScoreboard().refreshWatchers(report.getReportId());
                Player owner = Bukkit.getPlayer(report.getPlayerUuid());
                if (owner != null && owner.isOnline()) {
                    plugin.getReportScoreboard().showScoreboard(owner, report.getReportId(), false);
                }
            });
        }
    }

    private void handleLinkCommands(MessageReceivedEvent event, String msg) {
        if (msg.equals("!linkembed")) {
            // Check if channel restriction is enabled
            java.util.List<String> allowedChannels = plugin.getConfig().getStringList("link_embed_channels");
            if (allowedChannels != null && !allowedChannels.isEmpty()) {
                if (!allowedChannels.contains(event.getChannel().getId())) {
                    event.getChannel().sendMessage("❌ Bu komut bu kanalda kullanılamaz!").queue(m -> {
                        m.delete().queueAfter(5, java.util.concurrent.TimeUnit.SECONDS);
                    });
                    return;
                }
            }

            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle(plugin.getConfig().getString("embed.title"));
            embed.setDescription(
                    "Click the button below to link your Discord account with Minecraft!\n\n**How it works:**\n1️⃣ Click the '🎮 Get Link Code' button\n2️⃣ You'll receive a 6-digit code\n3️⃣ Join Minecraft server\n4️⃣ Use `/linkcode <code>` in-game\n\n✅ Your accounts will be linked!");
            embed.setColor(plugin.getMessageManager()
                    .parseHexColorToAwt(plugin.getConfig().getString("embed.color", "#2C8888")));
            embed.setThumbnail(plugin.getConfig().getString("embed.thumbnail"));
            embed.setFooter(plugin.getConfig().getString("embed.footer"));
            embed.setTimestamp(Instant.now());

            event.getChannel().sendMessageEmbeds(embed.build())
                    .setActionRow(Button.success("get_link_code", "🎮 Get Link Code"))
                    .queue(s -> event.getMessage().delete().queue());
        }

        if (msg.equals("!linkstatus")) {
            String discordId = event.getAuthor().getId();

            EmbedBuilder embed = new EmbedBuilder();
            if (plugin.getLinkManager().isDiscordLinked(discordId)) {
                UUID uuid = plugin.getLinkManager().getMinecraftUuid(discordId);
                OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);

                embed.setTitle("✅ Account Linked");
                embed.setDescription("Linked to " + player.getName() + "!");
                embed.setColor(Color.GREEN);
                if (player.getName() != null) {
                    embed.setThumbnail("https://minotar.net/helm/" + player.getName() + "/100.png");
                }
            } else {
                embed.setTitle("❌ Not Linked");
                embed.setDescription("Use !link (or find the embed) to get your code.");
                embed.setColor(Color.RED);
            }
            embed.setTimestamp(Instant.now());
            event.getChannel().sendMessageEmbeds(embed.build()).queue();
        }
        if (msg.equals("!ticketsetup")) {
            if (event.getMember() != null && !event.getMember().hasPermission(Permission.ADMINISTRATOR))
                return;

            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("📩 Destek Talebi Oluştur");
            embed.setDescription(
                    "Minecraft sunucumuzla ilgili bir sorun mu yaşıyorsunuz?\nAşağıdaki butona tıklayarak destek talebi oluşturabilirsiniz.");
            embed.setColor(plugin.getMessageManager()
                    .parseHexColorToAwt(plugin.getConfig().getString("embed.color", "#2C8888")));
            embed.setFooter(plugin.getConfig().getString("embed.footer", "Discord Link System"));

            event.getChannel().sendMessageEmbeds(embed.build())
                    .setActionRow(Button.primary("ticket_create", "🎫 Destek Talebi Aç"))
                    .queue(s -> event.getMessage().delete().queue());
        }

        // Link Embed kanal kısıtlama ayarı
        if (msg.equals("!linkembedsetup")) {
            if (event.getMember() != null && !event.getMember().hasPermission(Permission.ADMINISTRATOR))
                return;

            String currentChannelId = event.getChannel().getId();
            java.util.List<String> allowedChannels = plugin.getConfig().getStringList("link_embed_channels");
            if (allowedChannels == null) {
                allowedChannels = new java.util.ArrayList<>();
            } else {
                allowedChannels = new java.util.ArrayList<>(allowedChannels);
            }

            if (allowedChannels.contains(currentChannelId)) {
                allowedChannels.remove(currentChannelId);
                plugin.getConfig().set("link_embed_channels", allowedChannels);
                plugin.saveConfig();
                event.getChannel().sendMessage("❌ Bu kanal link embed listesinden **kaldırıldı**. ("
                        + allowedChannels.size() + " kanal kaldı)").queue(m -> {
                            m.delete().queueAfter(10, java.util.concurrent.TimeUnit.SECONDS);
                        });
            } else {
                allowedChannels.add(currentChannelId);
                plugin.getConfig().set("link_embed_channels", allowedChannels);
                plugin.saveConfig();
                event.getChannel()
                        .sendMessage("✅ Bu kanal link embed listesine **eklendi**! (!linkembed artık burada çalışır)")
                        .queue(m -> {
                            m.delete().queueAfter(10, java.util.concurrent.TimeUnit.SECONDS);
                        });
            }
            event.getMessage().delete().queue();
        }
    }

    @Override
    public void onButtonInteraction(@Nonnull ButtonInteractionEvent event) {
        String buttonId = event.getComponentId();

        if (buttonId.equals("get_link_code")) {
            handleLinkCodeButton(event);
            return;
        }

        if (buttonId.equals("ticket_create")) {
            // Setup Validation: Check if support roles are configured
            java.util.List<String> supportRoles = plugin.getDiscordManager().getSupportRoleIds();
            boolean hasConfig = (supportRoles != null && !supportRoles.isEmpty());

            if (!hasConfig) {
                safeReply(event,
                        "❌ **Sistem Hatası:** Support ekibi ayarlanmamış!\nLütfen sunucu yöneticisine bildirin. (Config: support_roles eksik)",
                        true);
                return;
            }

            TextInput nameInput = TextInput.create("username", "Minecraft Kullanıcı Adınız", TextInputStyle.SHORT)
                    .setPlaceholder("Oyundaki isminiz...")
                    .setMinLength(3)
                    .setMaxLength(16)
                    .setRequired(true)
                    .build();

            TextInput reasonInput = TextInput.create("reason", "Sebebi", TextInputStyle.PARAGRAPH)
                    .setPlaceholder("Neden destek talebi oluşturuyorsunuz?")
                    .setMinLength(10)
                    .setMaxLength(1000)
                    .setRequired(true)
                    .build();

            Modal modal = Modal.create("ticket_modal", "Destek Talebi Oluştur")
                    .addActionRow(nameInput)
                    .addActionRow(reasonInput)
                    .build();

            safeReplyModal(event, modal);
            return;
        }

        if (buttonId.equals("openclose") || buttonId.equals("delete") || buttonId.equals("close")
                || buttonId.equals("reopen")) {
            handleTicketButton(event, buttonId);
        }
    }

    private void handleLinkCodeButton(ButtonInteractionEvent event) {
        String discordId = event.getUser().getId();
        long cooldown = plugin.getLinkManager().getButtonCooldown(discordId);
        long now = System.currentTimeMillis();
        long diff = now - cooldown;
        if (diff < 30 * 1000) {
            long waitSeconds = 30 - (diff / 1000);
            safeReply(event, new EmbedBuilder()
                    .setTitle("⏳ Bekleme Süresi")
                    .setDescription("Yeni kod almak için **" + waitSeconds + " saniye** bekleyin!")
                    .setColor(Color.ORANGE), true);
            return;
        }

        plugin.getLinkManager().setButtonCooldown(discordId);

        if (plugin.getLinkManager().isDiscordLinked(discordId)) {
            UUID uuid = plugin.getLinkManager().getMinecraftUuid(discordId);
            OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
            safeReply(event, new EmbedBuilder()
                    .setTitle("❌ Zaten Bağlı")
                    .setDescription("Discord hesabınız **" + player.getName() + "** hesabına bağlı!")
                    .setColor(Color.RED), true);
            return;
        }

        String existingCode = plugin.getLinkManager().getActiveCode(discordId);
        if (existingCode != null) {
            safeReply(event, new EmbedBuilder()
                    .setTitle("⏳ Bağlantı Kodunuz")
                    .setDescription("**Mevcut kodunuz:** `" + existingCode
                            + "`\n\nMinecraft'ta bu komutu kullanın:\n`/linkcode " + existingCode
                            + "`\n\n⏰ Kod 10 dakika sonra geçersiz olur.")
                    .setColor(Color.ORANGE), true);
            return;
        }

        String code = plugin.getLinkManager().generateCode(discordId);

        safeReply(event, new EmbedBuilder()
                .setTitle("🎉 Bağlantı Kodu Oluşturuldu!")
                .setDescription("**Kodunuz:** `" + code
                        + "`\n\n**Nasıl bağlanılır:**\n1. Minecraft sunucusuna girin\n2. Oyun içinde bu komutu kullanın:\n`/linkcode "
                        + code + "`\n\n⏰ Kod 10 dakika sonra geçersiz olur")
                .setColor(Color.GREEN)
                .setFooter("Discord Link System"), true);
    }

    private void handleTicketButton(ButtonInteractionEvent event, String buttonId) {
        String channelId = event.getChannel().getId();
        Report report = plugin.getReportManager().getReportByChannel(channelId);

        if (report == null) {
            safeReply(event, "❌ Bu kanal için rapor bulunamadı!", true);
            return;
        }

        String guildId = plugin.getConfig().getString("guild_id", "");
        if (guildId.isEmpty())
            return;
        Guild guild = event.getJDA().getGuildById(guildId);
        if (guild == null)
            return;

        switch (buttonId) {
            case "openclose":
                handleOpenCloseButton(event, report, guild);
                break;
            case "delete":
                handleDeleteButton(event, report, guild);
                break;
            case "reopen":
                handleReopenButton(event, report, guild);
                break;
            case "close":
                // Arşivleme artık istenmiyor veya farklı çalışabilir, şimdilik ignore veya
                // "openclose" ile aynı işlev
                safeReply(event, "Artık 'Kapat' butonu kullanılıyor.", true);
                break;
        }
    }

    private void handleOpenCloseButton(ButtonInteractionEvent event, Report report, Guild guild) {
        if (!report.isOpen()) {
            safeReply(event, "❌ Bu rapor zaten kapalı!", true);
            return;
        }

        // Defer reply immediately since this might take a moment
        event.deferReply(true).queue(null, e -> {
            if (e instanceof ErrorResponseException) {
                if (((ErrorResponseException) e).getErrorCode() == 10062)
                    return;
            }
        });

        TextChannel channel = event.getChannel().asTextChannel();
        String discordId = plugin.getLinkManager().getDiscordId(report.getPlayerUuid());

        // 1. Generate Transcript first (while channel is still readable/accessible)
        String transcriptUrl = null;
        if (plugin.getTranscriptManager() != null) {
            String token = plugin.getTranscriptManager().createTranscriptToken(report.getReportId());
            transcriptUrl = plugin.getTranscriptManager().getTranscriptUrl(token);
        }

        // 2. Notify User via DM (before closing channel view)
        if (discordId != null) {
            final String finalTranscriptUrl = transcriptUrl;
            if (plugin.getDiscordManager().getJda() != null) {
                plugin.getDiscordManager().getJda().retrieveUserById(discordId).queue(user -> {
                    EmbedBuilder dmEmbed = new EmbedBuilder();
                    dmEmbed.setTitle("Ticket Kapatıldı #" + report.getReportId());
                    dmEmbed.setDescription("Destek talebiniz kapatıldı.");
                    dmEmbed.setColor(Color.RED);
                    dmEmbed.addField("Kapatan", event.getUser().getAsMention(), true);

                    if (finalTranscriptUrl != null) {
                        dmEmbed.addField("📄 Transcript", "[Görüntüle](" + finalTranscriptUrl + ")", false);
                    }

                    user.openPrivateChannel().queue(dmChannel -> {
                        dmChannel.sendMessageEmbeds(dmEmbed.build()).queue(null, e -> {
                        });
                    });
                }, e -> {
                }); // Ignore if user not found
            }
        }

        // 3. Mark as closed in DB/Manager
        plugin.getReportManager().closeReport(report.getReportId());

        // Statistics
        if (plugin.getTicketStatistics() != null) {
            plugin.getTicketStatistics().onTicketClosed(report.getReportId());
        }

        // 4. Send "Ticket Closed" Embed FIRST (before moving channel to avoid
        // permission issues)
        EmbedBuilder embed = new EmbedBuilder();
        embed.setTitle("Ticket Kapatıldı");
        embed.setDescription(
                "Oda oyuncudan gizlendi. Tekrar açmak, silmek veya transcript almak için butonları kullanın.");
        embed.setColor(Color.RED);
        embed.setFooter("Kapatan: " + event.getUser().getName());
        embed.setTimestamp(Instant.now());

        if (transcriptUrl != null) {
            embed.addField("📄 Transcript", "[Chat logunu görüntüle](" + transcriptUrl + ")", false);
        }

        channel.sendMessageEmbeds(embed.build())
                .setActionRow(
                        Button.success("reopen", "🔓 Tekrar Aç"),
                        Button.danger("delete", "🗑️ Kanalı Sil"))
                .queue();

        event.getHook().sendMessage("✅ Rapor #" + report.getReportId() + " kapatıldı!").queue();

        // 5. Move Channel (Optional) - after embed is sent
        String closedCategoryId = plugin.getConfig().getString("closed_ticket_category_id", "");
        if (!closedCategoryId.isEmpty()) {
            Category closedCategory = guild.getCategoryById(closedCategoryId);
            if (closedCategory != null) {
                channel.getManager().setParent(closedCategory).queue();
            }
        }

        // 6. Remove User Permissions (use retrieveMemberById to avoid cache miss)
        if (discordId != null) {
            final String finalDiscordIdForPerm = discordId;
            guild.retrieveMemberById(discordId).queue(member -> {
                if (member == null)
                    return;

                // Check if member is STAFF (Admin, Manage Channels, or Support Role)
                boolean isStaff = false;

                if (member.hasPermission(Permission.ADMINISTRATOR)
                        || member.hasPermission(Permission.MANAGE_CHANNEL)) {
                    isStaff = true;
                }

                if (!isStaff) {
                    java.util.List<String> supportRoleIds = plugin.getDiscordManager().getSupportRoleIds();
                    for (String roleId : supportRoleIds) {
                        for (net.dv8tion.jda.api.entities.Role role : member.getRoles()) {
                            if (role.getId().equals(roleId)) {
                                isStaff = true;
                                break;
                            }
                        }
                        if (isStaff)
                            break;
                    }
                }

                // ONLY remove permission if they are NOT staff
                if (!isStaff) {
                    channel.upsertPermissionOverride(member)
                            .setDenied(Permission.VIEW_CHANNEL)
                            .queue();
                } else {
                    // If staff, notify them
                    try {
                        event.getHook().sendMessage("🛡️ Yetkili olduğunuz için kanal erişiminiz kaldırılmadı.")
                                .setEphemeral(true).queue();
                    } catch (Exception ignored) {
                    }
                }
            }, error -> {
                plugin.getLogger().warning("[CDiscord] Could not retrieve member " + finalDiscordIdForPerm
                        + " for permission removal: " + error.getMessage());
            });
        }

        // 7. Notify In-Game
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player mcPlayer = Bukkit.getPlayer(report.getPlayerUuid());
            if (mcPlayer != null) {
                mcPlayer.sendMessage("§c⚠ Destek talebiniz #" + report.getReportId() + " kapatıldı!");
                plugin.getReportScoreboard().hideScoreboard(mcPlayer);
            }
            plugin.getReportScoreboard().cleanAdminWatching(report.getReportId());
        });
    }

    // YENİ: Tekrar Aç butonu
    private void handleReopenButton(ButtonInteractionEvent event, Report report, Guild guild) {
        if (report.isOpen()) {
            safeReply(event, "❌ Bu rapor zaten açık!", true);
            return;
        }

        // Bug 6 Fix: "Ticket Kapatıldı" embed mesajını sil
        event.getMessage().delete().queue(null, e -> {
            plugin.getLogger().warning("Kapatma embedi silinemedi: " + e.getMessage());
        });

        // Raporu tekrar aç (kalıcı olarak kaydedilir)
        plugin.getReportManager().reopenReport(report.getReportId());

        TextChannel channel = event.getChannel().asTextChannel();

        // Kanalı ticket kategorisine taşı
        String categoryId = plugin.getConfig().getString("ticket_category_id", "");
        if (!categoryId.isEmpty()) {
            Category category = guild.getCategoryById(categoryId);
            if (category != null) {
                channel.getManager().setParent(category).queue();
            }
        }

        // Oyuncu iznini geri ver
        String discordId = plugin.getLinkManager().getDiscordId(report.getPlayerUuid());
        if (discordId != null) {
            Member member = guild.getMemberById(discordId);
            if (member != null) {
                channel.upsertPermissionOverride(member)
                        .setAllowed(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND)
                        .queue();
            }
        }

        // Oyuncuya bildirim (Discord ve Oyun İçi)
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player mcPlayer = Bukkit.getPlayer(report.getPlayerUuid());
            if (mcPlayer != null && mcPlayer.isOnline()) {
                mcPlayer.sendMessage("§a🔓 Destek talebiniz #" + report.getReportId() + " tekrar açıldı!");
                mcPlayer.sendTitle("§aTICKET AÇILDI", "§eAdmin talebinizi tekrar açtı", 10, 60, 20);
                plugin.getReportScoreboard().showScoreboard(mcPlayer, report.getReportId(), true);
            }
        });

        // Embed güncelle
        channel.sendMessage("🔓 **Ticket tekrar açıldı!**").queue();

        safeReply(event, "✅ Rapor tekrar açıldı!", true);
    }

    private void handleDeleteButton(ButtonInteractionEvent event, Report report, Guild guild) {
        // Silme yetkisi kontrolü
        Member member = event.getMember();
        if (member == null) {
            safeReply(event, "❌ Raporları silme yetkiniz yok!", true);
            return;
        }

        boolean hasPermission = false;

        // Sunucu sahibi mi?
        if (member.isOwner()) {
            hasPermission = true;
        }

        // ADMINISTRATOR yetkisi var mı?
        if (member.hasPermission(Permission.ADMINISTRATOR)) {
            hasPermission = true;
        }

        // MANAGE_CHANNELS yetkisi var mı?
        if (member.hasPermission(Permission.MANAGE_CHANNEL)) {
            hasPermission = true;
        }

        // Support rolüne sahip mi?
        if (!hasPermission) {
            java.util.List<String> supportRoleIds = plugin.getDiscordManager().getSupportRoleIds();
            for (String roleId : supportRoleIds) {
                for (net.dv8tion.jda.api.entities.Role role : member.getRoles()) {
                    if (role.getId().equals(roleId)) {
                        hasPermission = true;
                        break;
                    }
                }
                if (hasPermission)
                    break;
            }
        }

        // Admin ID ile eşleşiyor mu? (eski uyumluluk)
        String adminDiscordId = plugin.getConfig().getString("admin_discord_id");
        if (adminDiscordId != null && event.getUser().getId().equals(adminDiscordId)) {
            hasPermission = true;
        }

        // Ticket kanalında yazma yetkisi varsa (support yetkilileri)
        if (member.hasPermission(event.getGuildChannel(), Permission.MESSAGE_SEND)) {
            // Ticket sahibi değilse izin ver
            String ticketOwnerDiscordId = plugin.getLinkManager().getDiscordId(report.getPlayerUuid());
            if (ticketOwnerDiscordId == null || !ticketOwnerDiscordId.equals(member.getId())) {
                hasPermission = true;
            }
        }

        if (!hasPermission) {
            safeReply(event, "❌ Raporları silme yetkiniz yok!", true);
            return;
        }

        plugin.getReportManager().deleteReport(report.getReportId());

        Bukkit.getScheduler().runTask(plugin, () -> {
            Player mcPlayer = Bukkit.getPlayer(report.getPlayerUuid());
            if (mcPlayer != null) {
                plugin.getReportScoreboard().hideScoreboard(mcPlayer);
            }
            plugin.getReportScoreboard().cleanAdminWatching(report.getReportId());
        });

        event.getChannel().delete().queueAfter(2, TimeUnit.SECONDS);
    }

    @Override
    public void onGuildMemberRemove(@Nonnull GuildMemberRemoveEvent event) {
        String discordId = event.getUser().getId();
        if (plugin.getLinkManager().isDiscordLinked(discordId)) {
            UUID uuid = plugin.getLinkManager().getMinecraftUuid(discordId);
            OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);

            plugin.getLinkManager().unlinkAccount(uuid);

            if (player.isOnline()) {
                player.getPlayer().sendMessage("§c⚠️ Bağlantı Kesildi - Discord sunucusundan ayrıldınız!");
            }

            plugin.getDiscordManager().sendLogMessage(
                    "🚪 Otomatik Bağlantı Kesme",
                    "Üye ayrıldı: " + player.getName(),
                    Color.ORANGE,
                    null);
        }
    }

    /**
     * Discord mention'larını okunabilir isimlere çevirir
     * <@123456> -> §b@KullanıcıAdı§f
     * <@&123456> -> §b@RolAdı§f
     * <#123456> -> §b#KanalAdı§f
     */
    private String formatMentions(net.dv8tion.jda.api.entities.Message message, String content) {
        String result = content;

        // @everyone ve @here
        result = result.replace("@everyone", "§b@everyone§f").replace("@here", "§b@here§f");

        // Kullanıcı mention'ları
        for (net.dv8tion.jda.api.entities.User user : message.getMentions().getUsers()) {
            String mentionPattern = "<@" + user.getId() + ">";
            String mentionPatternAlt = "<@!" + user.getId() + ">";
            String replacement = "§b@" + user.getName() + "§f";
            result = result.replace(mentionPattern, replacement);
            result = result.replace(mentionPatternAlt, replacement);
        }

        // Rol mention'ları
        for (net.dv8tion.jda.api.entities.Role role : message.getMentions().getRoles()) {
            String mentionPattern = "<@&" + role.getId() + ">";
            String replacement = "§b@" + role.getName() + "§f";
            result = result.replace(mentionPattern, replacement);
        }

        // Kanal mention'ları
        for (net.dv8tion.jda.api.entities.channel.middleman.GuildChannel channel : message.getMentions()
                .getChannels()) {
            String mentionPattern = "<#" + channel.getId() + ">";
            String replacement = "§b#" + channel.getName() + "§f";
            result = result.replace(mentionPattern, replacement);
        }

        // Eğer hala <@123456> formatında mention varsa, regex ile temizle
        result = result.replaceAll("<@!?(\\d+)>", "§b@Kullanıcı§f");
        result = result.replaceAll("<@&(\\d+)>", "§b@Rol§f");
        result = result.replaceAll("<#(\\d+)>", "§b#Kanal§f");

        return result;
    }

    @Override
    public void onModalInteraction(@Nonnull ModalInteractionEvent event) {
        if (event.getModalId().equals("ticket_modal")) {
            String username = event.getValue("username").getAsString();
            String reason = event.getValue("reason").getAsString();
            String discordId = event.getUser().getId();

            UUID uuid = null; // Default to null if not found

            // 1. Check if user is linked
            if (plugin.getLinkManager().isDiscordLinked(discordId)) {
                uuid = plugin.getLinkManager().getMinecraftUuid(discordId);
            }

            // 2. If not linked, try to fetch UUID from username
            if (uuid == null) {
                try {
                    OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(username);
                    if (offlinePlayer.hasPlayedBefore() || offlinePlayer.isOnline()) {
                        uuid = offlinePlayer.getUniqueId();
                    } else {
                        // For cracked servers, UUID is deterministic based on name
                        uuid = java.util.UUID.nameUUIDFromBytes(
                                ("OfflinePlayer:" + username).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    }
                } catch (Exception e) {
                    uuid = java.util.UUID.nameUUIDFromBytes(
                            ("OfflinePlayer:" + username).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            }

            // Create Report
            final UUID finalUuid = uuid;
            Report report = plugin.getReportManager().createReport(finalUuid, username, reason);

            // Phase 4: Set Discord-first identity
            report.setOpenedFromDiscord(true);
            report.setDiscordOpenerName(event.getUser().getName());

            // Bug 3 Fix: Discord'dan açan kullanıcının ID'sini de gönder
            plugin.getDiscordManager().createTicketChannel(report, reason, discordId);

            // Phase 4: If linked account is online, show scoreboard
            if (finalUuid != null) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Player mcPlayer = Bukkit.getPlayer(finalUuid);
                    if (mcPlayer != null && mcPlayer.isOnline()) {
                        plugin.getReportScoreboard().showScoreboard(mcPlayer, report.getReportId(), true);
                    }
                });
            }

            // Reply to Modal
            safeReply(event, "✅ Destek talebiniz oluşturuldu! Sizin için bir kanal açtık.", true);
        }
    }
}
