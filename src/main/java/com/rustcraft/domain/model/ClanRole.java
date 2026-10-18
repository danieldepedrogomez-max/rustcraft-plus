package com.rustcraft.domain.model;

public enum ClanRole {
    MEMBER(1, "Member"),
    OFFICER(2, "Officer"),
    LEADER(3, "Leader");

    private final int priority;
    private final String displayName;

    ClanRole(int priority, String displayName) {
        this.priority = priority;
        this.displayName = displayName;
    }

    public int getPriority() {
        return priority;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isAtLeast(ClanRole other) {
        return this.priority >= other.priority;
    }

    public boolean canManage(ClanRole targetRole) {
        return this.priority > targetRole.priority;
    }
}
