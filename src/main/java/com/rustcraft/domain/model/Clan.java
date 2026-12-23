package com.rustcraft.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Clan {
    private final UUID id;
    private String name;
    private String tag;
    private int level;
    private long xp;
    private int points;
    private final long createdAt;
    private final Map<UUID, ClanMember> members = new ConcurrentHashMap<>();
    private final Map<ClanUpgradeType, Integer> upgrades = new ConcurrentHashMap<>();
    private final Map<UUID, CustomClanRole> customRoles = new ConcurrentHashMap<>();
    private final Map<UUID, ClanTask> tasks = new ConcurrentHashMap<>();
    private final Map<UUID, ClanAnnouncement> announcements = new ConcurrentHashMap<>();
    private final Map<UUID, ClanRule> rules = new ConcurrentHashMap<>();
    private Territory territory;
    private double balance;
    private int kills;
    private int warWins;
    private int warLosses;
    private long resupplyExpiresAt;
    private boolean dragonEggProtected;
    private volatile BigDecimal cachedTerritoryValue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    public Clan(UUID id, String name, String tag, int level, long createdAt) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.name = Objects.requireNonNull(name, "name cannot be null");
        this.tag = (tag == null || tag.isBlank()) ? name.substring(0, Math.min(4, name.length())).toUpperCase() : tag;
        this.level = Math.max(1, level);
        this.xp = 0L;
        this.points = 0;
        this.createdAt = createdAt;
        this.balance = 0.0;
        this.kills = 0;
        this.warWins = 0;
        this.warLosses = 0;
        this.resupplyExpiresAt = 0L;
        this.dragonEggProtected = false;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name cannot be null");
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = Objects.requireNonNull(tag, "tag cannot be null");
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = Math.max(1, level);
    }

    public synchronized long getXp() {
        return xp;
    }

    public synchronized void setXp(long xp) {
        this.xp = Math.max(0L, xp);
    }

    public synchronized long addXp(long delta) {
        this.xp = Math.max(0L, this.xp + delta);
        return this.xp;
    }

    public synchronized int getPoints() {
        return points;
    }

    public synchronized void setPoints(int points) {
        this.points = Math.max(0, points);
    }

    public synchronized void addPoints(int delta) {
        this.points = Math.max(0, this.points + delta);
    }

    public synchronized boolean spendPoints(int cost) {
        if (cost <= 0 || this.points < cost) return false;
        this.points -= cost;
        return true;
    }

    public int getUpgradeLevel(ClanUpgradeType type) {
        return type == null ? 0 : upgrades.getOrDefault(type, 0);
    }

    public void setUpgradeLevel(ClanUpgradeType type, int lvl) {
        if (type != null) {
            upgrades.put(type, Math.max(0, Math.min(type.getMaxLevel(), lvl)));
        }
    }

    public Map<ClanUpgradeType, Integer> getUpgrades() {
        return Collections.unmodifiableMap(upgrades);
    }

    public Map<UUID, CustomClanRole> getCustomRoles() {
        return Collections.unmodifiableMap(customRoles);
    }

    public CustomClanRole getCustomRole(UUID roleId) {
        return roleId != null ? customRoles.get(roleId) : null;
    }

    public void putCustomRole(CustomClanRole role) {
        if (role != null) customRoles.put(role.getId(), role);
    }

    public void removeCustomRole(UUID roleId) {
        if (roleId != null) {
            customRoles.remove(roleId);
            for (ClanMember m : members.values()) {
                if (roleId.equals(m.getCustomRoleId())) {
                    m.setCustomRoleId(null);
                }
            }
        }
    }

    /**
     * Unified granular permission check supporting Leader override, custom roles, and built-in role defaults.
     */
    public boolean hasPermission(UUID playerUuid, ClanPermission perm) {
        if (playerUuid == null || perm == null) return false;
        ClanMember member = members.get(playerUuid);
        if (member == null) return false;
        if (member.getRole() == ClanRole.LEADER) return true;
        UUID customId = member.getCustomRoleId();
        if (customId != null) {
            CustomClanRole custom = customRoles.get(customId);
            if (custom != null) {
                return custom.hasPermission(perm);
            }
        }
        return switch (member.getRole()) {
            case LEADER -> true;
            case OFFICER -> ClanPermission.defaultOfficer().contains(perm);
            case MEMBER -> ClanPermission.defaultMember().contains(perm);
        };
    }

    public String getMemberRoleDisplayName(ClanMember member) {
        if (member == null) return "Member";
        if (member.getRole() == ClanRole.LEADER) return "Leader";
        if (member.getCustomRoleId() != null) {
            CustomClanRole custom = customRoles.get(member.getCustomRoleId());
            if (custom != null) return custom.getName();
        }
        return member.getRole().getDisplayName();
    }

    public Map<UUID, ClanTask> getTasks() { return Collections.unmodifiableMap(tasks); }
    public ClanTask getTask(UUID taskId) { return taskId != null ? tasks.get(taskId) : null; }
    public void putTask(ClanTask task) { if (task != null) tasks.put(task.getId(), task); }
    public void removeTask(UUID taskId) { if (taskId != null) tasks.remove(taskId); }

    public Map<UUID, ClanAnnouncement> getAnnouncements() { return Collections.unmodifiableMap(announcements); }
    public void putAnnouncement(ClanAnnouncement a) { if (a != null) announcements.put(a.getId(), a); }
    public void removeAnnouncement(UUID id) { if (id != null) announcements.remove(id); }

    public Map<UUID, ClanRule> getRules() { return Collections.unmodifiableMap(rules); }
    public void putRule(ClanRule r) { if (r != null) rules.put(r.getId(), r); }
    public void removeRule(UUID id) { if (id != null) rules.remove(id); }

    public long getCreatedAt() {
        return createdAt;
    }

    public Territory getTerritory() {
        return territory;
    }

    public void setTerritory(Territory territory) {
        this.territory = territory;
    }

    public synchronized double getBalance() {
        return balance;
    }

    public synchronized void setBalance(double balance) {
        if (!Double.isFinite(balance) || balance < 0.0) {
            this.balance = 0.0;
            return;
        }
        this.balance = java.math.BigDecimal.valueOf(balance)
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .doubleValue();
    }

    public synchronized void deposit(double amount) {
        if (Double.isFinite(amount) && amount > 0) {
            this.balance = java.math.BigDecimal.valueOf(this.balance)
                    .add(java.math.BigDecimal.valueOf(amount))
                    .setScale(2, java.math.RoundingMode.HALF_UP)
                    .doubleValue();
        }
    }

    public synchronized boolean withdraw(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            return false;
        }
        java.math.BigDecimal scaledAmount = java.math.BigDecimal.valueOf(amount)
                .setScale(2, java.math.RoundingMode.HALF_UP);
        java.math.BigDecimal current = java.math.BigDecimal.valueOf(this.balance)
                .setScale(2, java.math.RoundingMode.HALF_UP);
        if (current.compareTo(scaledAmount) >= 0) {
            this.balance = current.subtract(scaledAmount)
                    .setScale(2, java.math.RoundingMode.HALF_UP)
                    .doubleValue();
            return true;
        }
        return false;
    }

    public int getKills() {
        return kills;
    }

    public void setKills(int kills) {
        this.kills = kills;
    }

    public void addKill() {
        this.kills++;
    }

    public int getWarWins() {
        return warWins;
    }

    public void setWarWins(int warWins) {
        this.warWins = warWins;
    }

    public int getWarLosses() {
        return warLosses;
    }

    public void setWarLosses(int warLosses) {
        this.warLosses = warLosses;
    }

    public long getResupplyExpiresAt() {
        return resupplyExpiresAt;
    }

    public void setResupplyExpiresAt(long resupplyExpiresAt) {
        this.resupplyExpiresAt = resupplyExpiresAt;
    }

    public boolean isDragonEggProtected() {
        return dragonEggProtected;
    }

    public void setDragonEggProtected(boolean dragonEggProtected) {
        this.dragonEggProtected = dragonEggProtected;
    }

    /**
     * Checks whether the clan's territory protection is currently active.
     * Protection is active if the Dragon Egg is placed or if resupply maintenance has not expired.
     */
    public boolean isProtectionActive(long currentTimeMillis) {
        return dragonEggProtected || resupplyExpiresAt > currentTimeMillis;
    }

    public BigDecimal getCachedTerritoryValue() {
        return cachedTerritoryValue;
    }

    public void setCachedTerritoryValue(BigDecimal cachedTerritoryValue) {
        if (cachedTerritoryValue != null) {
            this.cachedTerritoryValue = cachedTerritoryValue;
        }
    }

    public Map<UUID, ClanMember> getMembers() {
        return Collections.unmodifiableMap(members);
    }

    public void addMember(ClanMember member) {
        Objects.requireNonNull(member, "member cannot be null");
        members.put(member.getUniqueId(), member);
    }

    public ClanMember removeMember(UUID uniqueId) {
        return members.remove(uniqueId);
    }

    public boolean isMember(UUID uniqueId) {
        return uniqueId != null && members.containsKey(uniqueId);
    }

    public ClanMember getMember(UUID uniqueId) {
        return members.get(uniqueId);
    }

    public Optional<ClanMember> getLeader() {
        return members.values().stream()
                .filter(m -> m.getRole() == ClanRole.LEADER)
                .findFirst();
    }

    public List<ClanMember> getOfficers() {
        return members.values().stream()
                .filter(m -> m.getRole() == ClanRole.OFFICER)
                .toList();
    }

    public List<ClanMember> getRegularMembers() {
        return members.values().stream()
                .filter(m -> m.getRole() == ClanRole.MEMBER)
                .toList();
    }

    public int getMemberCount() {
        return members.size();
    }

    public boolean transferLeadership(UUID newLeaderUuid) {
        ClanMember currentLeader = getLeader().orElse(null);
        ClanMember newLeader = getMember(newLeaderUuid);
        if (newLeader == null) {
            return false;
        }
        if (currentLeader != null) {
            currentLeader.setRole(ClanRole.OFFICER);
        }
        newLeader.setRole(ClanRole.LEADER);
        return true;
    }
}
