package com.rustcraft.service;

import com.rustcraft.domain.model.*;
import com.rustcraft.storage.SqliteClanRepository;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Manages Clan internal organization:
 * - Custom roles with granular permissions
 * - Clan Tasks / Bounties with optional treasury reward and optional leader review
 * - Clan Announcements (with pinning & login summary)
 * - Clan Internal Rules
 */
public class ClanManagementService {
    private static final int MAX_CUSTOM_ROLES = 12;
    private static final int MAX_OPEN_TASKS = 28;
    private static final int MAX_ANNOUNCEMENTS = 20;
    private static final int MAX_RULES = 20;

    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private EconomyService economyService;
    private ClanProgressionService progressionService;

    public ClanManagementService(LocalizationService localizationService, ClanService clanService, SqliteClanRepository repository) {
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.repository = repository;
    }

    public void setEconomyService(EconomyService economyService) { this.economyService = economyService; }
    public void setProgressionService(ClanProgressionService progressionService) { this.progressionService = progressionService; }

    // ==================== CUSTOM ROLES ====================

    public CustomClanRole createRole(Player actor, Clan clan, String name, String colorHex) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ROLES)) {
            localizationService.sendMessage(actor, "no-permission");
            return null;
        }
        String clean = name == null ? "" : name.trim();
        if (clean.length() < 2 || clean.length() > 20) {
            localizationService.sendMessage(actor, "role-name-invalid");
            return null;
        }
        if (clan.getCustomRoles().size() >= MAX_CUSTOM_ROLES) {
            localizationService.sendMessage(actor, "role-limit-reached");
            return null;
        }
        for (CustomClanRole existing : clan.getCustomRoles().values()) {
            if (existing.getName().equalsIgnoreCase(clean)) {
                localizationService.sendMessage(actor, "role-already-exists");
                return null;
            }
        }

        CustomClanRole role = new CustomClanRole(
                UUID.randomUUID(), clan.getId(), clean,
                colorHex != null ? colorHex : "#F2B233",
                50, ClanPermission.defaultMember()
        );
        clan.putCustomRole(role);
        repository.saveCustomRole(role);
        localizationService.sendMessage(actor, "role-created", "{ROLE}", clean);
        return role;
    }

    private static final List<String> ROLE_COLORS = List.of(
            "#F2B233", "#C0582B", "#9BE15D", "#B57EDC",
            "#E8C547", "#5BC0EB", "#F25F5C", "#FFFFFF"
    );

    public boolean toggleRolePermission(Player actor, Clan clan, CustomClanRole role, ClanPermission perm) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ROLES)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        ClanMember actorMember = clan.getMember(actor.getUniqueId());
        boolean isLeader = actorMember != null && actorMember.getRole() == ClanRole.LEADER;
        if (!isLeader && !role.hasPermission(perm) && !clan.hasPermission(actor.getUniqueId(), perm)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        role.togglePermission(perm);
        repository.saveCustomRole(role);
        return true;
    }

    public boolean cycleRoleColor(Player actor, Clan clan, CustomClanRole role) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ROLES)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        int idx = ROLE_COLORS.indexOf(role.getColorHex().toUpperCase(Locale.ROOT));
        String next = ROLE_COLORS.get((idx + 1) % ROLE_COLORS.size());
        role.setColorHex(next);
        repository.saveCustomRole(role);
        return true;
    }

    public boolean deleteRole(Player actor, Clan clan, UUID roleId) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ROLES)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        CustomClanRole removed = clan.getCustomRole(roleId);
        if (removed == null) return false;
        clan.removeCustomRole(roleId);
        repository.deleteCustomRole(roleId);
        localizationService.sendMessage(actor, "role-deleted", "{ROLE}", removed.getName());
        return true;
    }

    public boolean assignRole(Player actor, Clan clan, ClanMember target, UUID customRoleId) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ROLES)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        if (target == null || target.getRole() == ClanRole.LEADER) {
            localizationService.sendMessage(actor, "cannot-kick-role");
            return false;
        }
        ClanMember actorMember = clan.getMember(actor.getUniqueId());
        boolean isLeader = actorMember != null && actorMember.getRole() == ClanRole.LEADER;
        if (!isLeader && target.getUniqueId().equals(actor.getUniqueId())) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        if (customRoleId != null && clan.getCustomRole(customRoleId) == null) {
            return false;
        }
        target.setCustomRoleId(customRoleId);
        repository.saveMember(target);
        String roleName = clan.getMemberRoleDisplayName(target);
        localizationService.sendMessage(actor, "role-assigned", "{PLAYER}", target.getName(), "{ROLE}", roleName);
        Player targetPlayer = Bukkit.getPlayer(target.getUniqueId());
        if (targetPlayer != null && targetPlayer.isOnline()) {
            localizationService.sendMessage(targetPlayer, "role-assigned", "{PLAYER}", target.getName(), "{ROLE}", roleName);
        }
        return true;
    }

    // ==================== CLAN TASKS ====================

    public ClanTask createTask(Player actor, Clan clan, String title, String description, double reward, boolean requireReview) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_TASKS)) {
            localizationService.sendMessage(actor, "no-permission");
            return null;
        }
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.length() < 3 || cleanTitle.length() > 56) {
            localizationService.sendMessage(actor, "task-title-invalid");
            return null;
        }
        long activeCount = clan.getTasks().values().stream()
                .filter(t -> t.getStatus() != ClanTask.Status.COMPLETED).count();
        if (activeCount >= MAX_OPEN_TASKS) {
            localizationService.sendMessage(actor, "task-limit-reached");
            return null;
        }
        double safeReward = Double.isFinite(reward) && reward > 0 ? reward : 0.0;
        if (safeReward > 0) {
            // Reserve reward from clan treasury on creation so rewards are always guaranteed
            if (!clan.withdraw(safeReward)) {
                localizationService.sendMessage(actor, "economy-clan-insufficient-funds",
                        "{BALANCE}", localizationService.formatMoney(clan.getBalance()));
                return null;
            }
            repository.saveClan(clan);
        }

        ClanTask task = new ClanTask(
                UUID.randomUUID(), clan.getId(), cleanTitle, description,
                actor.getUniqueId(), actor.getName(), safeReward, requireReview,
                ClanTask.Status.OPEN, System.currentTimeMillis()
        );
        clan.putTask(task);
        repository.saveTask(task);

        clanService.broadcastToClan(clan, "task-created",
                "{TITLE}", cleanTitle,
                "{REWARD}", localizationService.formatMoney(safeReward),
                "{PLAYER}", actor.getName());
        return task;
    }

    public boolean claimTask(Player member, Clan clan, UUID taskId) {
        ClanTask task = clan.getTask(taskId);
        if (task == null || task.getStatus() == ClanTask.Status.COMPLETED || task.getStatus() == ClanTask.Status.PENDING_REVIEW) {
            return false;
        }
        task.addAssignee(member.getUniqueId(), member.getName());
        repository.saveTask(task);
        clanService.broadcastToClan(clan, "task-claimed", "{PLAYER}", member.getName(), "{TITLE}", task.getTitle());
        return true;
    }

    public boolean markTaskDone(Player member, Clan clan, UUID taskId) {
        ClanTask task = clan.getTask(taskId);
        if (task == null || task.getStatus() == ClanTask.Status.COMPLETED) return false;
        if (!task.isAssigned(member.getUniqueId())) {
            task.addAssignee(member.getUniqueId(), member.getName());
        }

        if (task.isRequireReview() && !clan.hasPermission(member.getUniqueId(), ClanPermission.REVIEW_TASKS)) {
            if (task.getStatus() == ClanTask.Status.PENDING_REVIEW) {
                return false;
            }
            task.setStatus(ClanTask.Status.PENDING_REVIEW);
            repository.saveTask(task);
            clanService.broadcastToClan(clan, "task-submitted-review",
                    "{PLAYER}", member.getName(), "{TITLE}", task.getTitle());
            return true;
        }

        finalizeTask(clan, task, member.getName());
        return true;
    }

    public boolean reviewTask(Player reviewer, Clan clan, UUID taskId, boolean approve) {
        if (!clan.hasPermission(reviewer.getUniqueId(), ClanPermission.REVIEW_TASKS)) {
            localizationService.sendMessage(reviewer, "no-permission");
            return false;
        }
        ClanTask task = clan.getTask(taskId);
        if (task == null || task.getStatus() != ClanTask.Status.PENDING_REVIEW) return false;

        if (approve) {
            finalizeTask(clan, task, reviewer.getName());
        } else {
            task.setStatus(ClanTask.Status.IN_PROGRESS);
            repository.saveTask(task);
            clanService.broadcastToClan(clan, "task-rejected",
                    "{TITLE}", task.getTitle(), "{PLAYER}", reviewer.getName());
        }
        return true;
    }

    public boolean deleteTask(Player actor, Clan clan, UUID taskId) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_TASKS)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        ClanTask task = clan.getTask(taskId);
        if (task == null) return false;
        // Refund reserved treasury reward if task was not completed
        if (task.getStatus() != ClanTask.Status.COMPLETED && task.getReward() > 0) {
            clan.deposit(task.getReward());
            repository.saveClan(clan);
        }
        clan.removeTask(taskId);
        repository.deleteTask(taskId);
        localizationService.sendMessage(actor, "task-deleted", "{TITLE}", task.getTitle());
        return true;
    }

    private final Map<UUID, Long> lastTaskXpByClan = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long TASK_XP_COOLDOWN_MS = 60_000L; // Max 1 XP-granting task completion per minute per clan

    private void finalizeTask(Clan clan, ClanTask task, String completedBy) {
        task.setStatus(ClanTask.Status.COMPLETED);
        repository.saveTask(task);

        // Split reward equally among assignees via Vault (or return to treasury if Vault unavailable)
        if (task.getReward() > 0 && economyService != null) {
            Set<UUID> assignees = task.getAssigneeUuids();
            if (!assignees.isEmpty() && economyService.isVaultAvailable()) {
                double share = task.getReward() / assignees.size();
                for (UUID u : assignees) {
                    economyService.payPlayerDirect(u, share);
                }
            } else {
                clan.deposit(task.getReward());
                repository.saveClan(clan);
            }
        }

        clanService.broadcastToClan(clan, "task-completed",
                "{TITLE}", task.getTitle(),
                "{PLAYER}", completedBy,
                "{REWARD}", localizationService.formatMoney(task.getReward()));

        if (progressionService != null) {
            long now = System.currentTimeMillis();
            boolean eligibleAge = (now - task.getCreatedAt()) >= 15_000L;
            Long lastXp = lastTaskXpByClan.get(clan.getId());
            boolean offCooldown = lastXp == null || (now - lastXp) >= TASK_XP_COOLDOWN_MS;
            if (eligibleAge && offCooldown) {
                lastTaskXpByClan.put(clan.getId(), now);
                progressionService.awardXp(clan, 25L, task.getTitle());
            }
        }
    }

    // ==================== ANNOUNCEMENTS ====================

    public ClanAnnouncement postAnnouncement(Player actor, Clan clan, String title, String body, boolean pinned) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ANNOUNCEMENTS)) {
            localizationService.sendMessage(actor, "no-permission");
            return null;
        }
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.length() < 2 || cleanTitle.length() > 56) {
            localizationService.sendMessage(actor, "announcement-invalid");
            return null;
        }
        if (clan.getAnnouncements().size() >= MAX_ANNOUNCEMENTS) {
            // Prune oldest non-pinned announcement
            clan.getAnnouncements().values().stream()
                    .filter(a -> !a.isPinned())
                    .min(Comparator.comparingLong(ClanAnnouncement::getCreatedAt))
                    .ifPresent(old -> {
                        clan.removeAnnouncement(old.getId());
                        repository.deleteAnnouncement(old.getId());
                    });
        }
        ClanAnnouncement a = new ClanAnnouncement(
                UUID.randomUUID(), clan.getId(), cleanTitle, body,
                actor.getName(), pinned, System.currentTimeMillis()
        );
        clan.putAnnouncement(a);
        repository.saveAnnouncement(a);
        clanService.broadcastToClan(clan, "announcement-posted", "{TITLE}", cleanTitle, "{PLAYER}", actor.getName());
        return a;
    }

    public boolean togglePinAnnouncement(Player actor, Clan clan, UUID id) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ANNOUNCEMENTS)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        ClanAnnouncement a = clan.getAnnouncements().get(id);
        if (a == null) return false;
        a.setPinned(!a.isPinned());
        repository.saveAnnouncement(a);
        return true;
    }

    public boolean deleteAnnouncement(Player actor, Clan clan, UUID id) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_ANNOUNCEMENTS)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        if (clan.getAnnouncements().get(id) == null) return false;
        clan.removeAnnouncement(id);
        repository.deleteAnnouncement(id);
        return true;
    }

    public void showLoginAnnouncements(Player player, Clan clan) {
        if (player == null || clan == null) return;
        List<ClanAnnouncement> pinned = clan.getAnnouncements().values().stream()
                .filter(ClanAnnouncement::isPinned)
                .sorted(Comparator.comparingLong(ClanAnnouncement::getCreatedAt).reversed())
                .limit(2)
                .toList();
        for (ClanAnnouncement a : pinned) {
            localizationService.sendMessage(player, "announcement-login-pin",
                    "{TITLE}", a.getTitle(),
                    "{BODY}", a.getBody().isBlank() ? "—" : a.getBody());
        }
    }

    // ==================== RULES ====================

    public ClanRule addRule(Player actor, Clan clan, String text) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_RULES)) {
            localizationService.sendMessage(actor, "no-permission");
            return null;
        }
        String clean = text == null ? "" : text.trim();
        if (clean.length() < 3 || clean.length() > 140) {
            localizationService.sendMessage(actor, "rule-invalid");
            return null;
        }
        if (clan.getRules().size() >= MAX_RULES) {
            localizationService.sendMessage(actor, "rule-limit-reached");
            return null;
        }
        int nextOrder = clan.getRules().values().stream().mapToInt(ClanRule::getOrder).max().orElse(0) + 1;
        ClanRule rule = new ClanRule(UUID.randomUUID(), clan.getId(), nextOrder, clean);
        clan.putRule(rule);
        repository.saveRule(rule);
        localizationService.sendMessage(actor, "rule-added", "{NUM}", String.valueOf(nextOrder), "{TEXT}", clean);
        return rule;
    }

    public boolean deleteRule(Player actor, Clan clan, UUID ruleId) {
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_RULES)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        if (clan.getRules().get(ruleId) == null) return false;
        clan.removeRule(ruleId);
        repository.deleteRule(ruleId);
        localizationService.sendMessage(actor, "rule-deleted");
        return true;
    }
}
