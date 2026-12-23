package com.rustcraft.domain.model;

import java.util.Objects;
import java.util.UUID;

public class ClanAnnouncement {
    private final UUID id;
    private final UUID clanId;
    private final String title;
    private final String body;
    private final String authorName;
    private boolean pinned;
    private final long createdAt;

    public ClanAnnouncement(UUID id, UUID clanId, String title, String body, String authorName, boolean pinned, long createdAt) {
        this.id = Objects.requireNonNull(id);
        this.clanId = Objects.requireNonNull(clanId);
        this.title = Objects.requireNonNull(title);
        this.body = body != null ? body : "";
        this.authorName = authorName != null ? authorName : "Clan";
        this.pinned = pinned;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getClanId() { return clanId; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getAuthorName() { return authorName; }
    public boolean isPinned() { return pinned; }
    public void setPinned(boolean pinned) { this.pinned = pinned; }
    public long getCreatedAt() { return createdAt; }
}
