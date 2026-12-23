package com.rustcraft.domain.model;

import java.util.*;

/**
 * Custom role created inside a clan with configurable granular permissions.
 */
public class CustomClanRole {
    private final UUID id;
    private final UUID clanId;
    private String name;
    private String colorHex;
    private int priority; // higher = more authority (Leader is always 1000)
    private final Set<ClanPermission> permissions;

    public CustomClanRole(UUID id, UUID clanId, String name, String colorHex, int priority, Set<ClanPermission> permissions) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.clanId = Objects.requireNonNull(clanId, "clanId cannot be null");
        this.name = Objects.requireNonNull(name, "name cannot be null");
        this.colorHex = (colorHex != null && colorHex.matches("^#[0-9a-fA-F]{6}$")) ? colorHex.toUpperCase(Locale.ROOT) : "#F2B233";
        this.priority = Math.max(1, Math.min(999, priority));
        this.permissions = permissions != null && !permissions.isEmpty()
                ? EnumSet.copyOf(permissions)
                : EnumSet.noneOf(ClanPermission.class);
    }

    public UUID getId() { return id; }
    public UUID getClanId() { return clanId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) {
        if (colorHex != null && colorHex.matches("^#[0-9a-fA-F]{6}$")) {
            this.colorHex = colorHex.toUpperCase(Locale.ROOT);
        }
    }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = Math.max(1, Math.min(999, priority)); }

    public Set<ClanPermission> getPermissions() {
        return Collections.unmodifiableSet(permissions);
    }

    public boolean hasPermission(ClanPermission perm) {
        return perm != null && permissions.contains(perm);
    }

    public boolean togglePermission(ClanPermission perm) {
        if (perm == null) return false;
        if (permissions.contains(perm)) {
            permissions.remove(perm);
            return false;
        } else {
            permissions.add(perm);
            return true;
        }
    }

    public String serializePermissions() {
        List<String> names = new ArrayList<>();
        for (ClanPermission p : permissions) {
            names.add(p.name());
        }
        return String.join(",", names);
    }

    public static Set<ClanPermission> parsePermissions(String csv) {
        Set<ClanPermission> set = EnumSet.noneOf(ClanPermission.class);
        if (csv == null || csv.isBlank()) return set;
        for (String token : csv.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) continue;
            try {
                set.add(ClanPermission.valueOf(trimmed.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {}
        }
        return set;
    }
}
