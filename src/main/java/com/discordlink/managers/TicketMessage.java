package com.discordlink.managers;

import java.time.Instant;

/**
 * Ticket mesaj detaylarını tutan sınıf
 * Her mesajın yazarı, içeriği, zamanı ve avatar bilgisi saklanır
 */
public class TicketMessage {
    private final String authorName;
    private final String authorId; // Discord ID veya MC UUID
    private final String avatarUrl; // Minotar veya Discord avatar
    private final String content;
    private final Instant timestamp;
    private final boolean isAdmin;

    public TicketMessage(String authorName, String authorId, String avatarUrl, String content, boolean isAdmin) {
        this.authorName = authorName;
        this.authorId = authorId;
        this.avatarUrl = avatarUrl;
        this.content = content;
        this.timestamp = Instant.now();
        this.isAdmin = isAdmin;
    }

    // Timestamp ile constructor (yükleme için)
    public TicketMessage(String authorName, String authorId, String avatarUrl, String content, boolean isAdmin,
            Instant timestamp) {
        this.authorName = authorName;
        this.authorId = authorId;
        this.avatarUrl = avatarUrl;
        this.content = content;
        this.timestamp = timestamp;
        this.isAdmin = isAdmin;
    }

    public String getAuthorName() {
        return authorName;
    }

    public String getAuthorId() {
        return authorId;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getContent() {
        return content;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public boolean isAdmin() {
        return isAdmin;
    }
}
