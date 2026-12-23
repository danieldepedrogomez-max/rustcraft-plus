package com.rustcraft.domain.model;

import java.util.Objects;
import java.util.UUID;

public class ClanMember {
    private final UUID uniqueId;
    private String name;
    private final UUID clanId;
    private ClanRole role;
    private UUID customRoleId;
    private final long joinedAt;
    private long lastSeen;

    public ClanMember(UUID uniqueId, String name, UUID clanId, ClanRole role, long joinedAt, long lastSeen) {
        this(uniqueId, name, clanId, role, null, joinedAt, lastSeen);
    }

    public ClanMember(UUID uniqueId, String name, UUID clanId, ClanRole role, UUID customRoleId, long joinedAt, long lastSeen) {
        this.uniqueId = Objects.requireNonNull(uniqueId, "uniqueId cannot be null");
        this.name = Objects.requireNonNull(name, "name cannot be null");
        this.clanId = Objects.requireNonNull(clanId, "clanId cannot be null");
        this.role = Objects.requireNonNull(role, "role cannot be null");
        this.customRoleId = customRoleId;
        this.joinedAt = joinedAt;
        this.lastSeen = lastSeen;
    }

    public UUID getUniqueId() {
        return uniqueId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name cannot be null");
    }

    public UUID getClanId() {
        return clanId;
    }

    public ClanRole getRole() {
        return role;
    }

    public void setRole(ClanRole role) {
        this.role = Objects.requireNonNull(role, "role cannot be null");
    }

    public UUID getCustomRoleId() {
        return customRoleId;
    }

    public void setCustomRoleId(UUID customRoleId) {
        this.customRoleId = customRoleId;
    }

    public long getJoinedAt() {
        return joinedAt;
    }

    public long getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(long lastSeen) {
        this.lastSeen = lastSeen;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ClanMember that)) return false;
        return Objects.equals(uniqueId, that.uniqueId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uniqueId);
    }
}
