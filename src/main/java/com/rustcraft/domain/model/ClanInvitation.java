package com.rustcraft.domain.model;

import java.util.Objects;
import java.util.UUID;

public class ClanInvitation {
    private final UUID clanId;
    private final String clanName;
    private final UUID invitedPlayerUuid;
    private final UUID inviterUuid;
    private final long createdAt;
    private final long expiresAt;

    public ClanInvitation(UUID clanId, String clanName, UUID invitedPlayerUuid, UUID inviterUuid, long createdAt, long expiresAt) {
        this.clanId = Objects.requireNonNull(clanId, "clanId cannot be null");
        this.clanName = Objects.requireNonNull(clanName, "clanName cannot be null");
        this.invitedPlayerUuid = Objects.requireNonNull(invitedPlayerUuid, "invitedPlayerUuid cannot be null");
        this.inviterUuid = Objects.requireNonNull(inviterUuid, "inviterUuid cannot be null");
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public UUID getClanId() {
        return clanId;
    }

    public String getClanName() {
        return clanName;
    }

    public UUID getInvitedPlayerUuid() {
        return invitedPlayerUuid;
    }

    public UUID getInviterUuid() {
        return inviterUuid;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired(long currentTimeMillis) {
        return currentTimeMillis >= expiresAt;
    }
}
