package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanInvitation;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.hook.DynmapHook;
import com.rustcraft.storage.SqliteClanRepository;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public class ClanService {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final SqliteClanRepository repository;
    private final Logger logger;

    private WarService warService;
    private DynmapHook dynmapHook;

    private final Map<UUID, Clan> clansById = new ConcurrentHashMap<>();
    private final Map<String, UUID> clanIdByName = new ConcurrentHashMap<>();
    private final Map<String, UUID> clanIdByTag = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> playerClanMap = new ConcurrentHashMap<>();

    // Invitations: targetUuid -> Map<clanId, ClanInvitation>
    private final Map<UUID, Map<UUID, ClanInvitation>> invitations = new ConcurrentHashMap<>();

    // Active Clan Chat Toggles: playerUuid set
    private final Set<UUID> clanChatToggles = ConcurrentHashMap.newKeySet();

    // Teleport warmups: playerUuid -> BukkitTask
    private final Map<UUID, BukkitTask> activeTeleports = new ConcurrentHashMap<>();
    private final Map<UUID, Location> teleportInitialLocations = new ConcurrentHashMap<>();

    public ClanService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.repository = repository;
        this.logger = plugin.getLogger();
    }

    public void setWarService(WarService warService) {
        this.warService = warService;
    }

    public void setDynmapHook(DynmapHook dynmapHook) {
        this.dynmapHook = dynmapHook;
    }

    public void initialize() {
        clansById.clear();
        clanIdByName.clear();
        clanIdByTag.clear();
        playerClanMap.clear();

        Map<UUID, Clan> loaded = repository.loadAllClans().join();
        if (loaded != null) {
            for (Clan clan : loaded.values()) {
                registerClanInMemory(clan);
            }
        }
        logger.info("Loaded " + clansById.size() + " clans from database.");
    }

    private void registerClanInMemory(Clan clan) {
        clansById.put(clan.getId(), clan);
        clanIdByName.put(clan.getName().toLowerCase(), clan.getId());
        clanIdByTag.put(clan.getTag().toLowerCase(), clan.getId());
        for (ClanMember member : clan.getMembers().values()) {
            playerClanMap.put(member.getUniqueId(), clan.getId());
        }
    }

    private void unregisterClanInMemory(Clan clan) {
        clansById.remove(clan.getId());
        clanIdByName.remove(clan.getName().toLowerCase());
        clanIdByTag.remove(clan.getTag().toLowerCase());
        for (ClanMember member : clan.getMembers().values()) {
            playerClanMap.remove(member.getUniqueId());
            clanChatToggles.remove(member.getUniqueId());
            cancelTeleport(member.getUniqueId());
        }
    }

    public boolean createClan(Player creator, String name, String tag, Location chestLoc) {
        if (chestLoc == null || chestLoc.getWorld() == null) {
            return false;
        }
        if (getClanByPlayer(creator.getUniqueId()) != null) {
            localizationService.sendMessage(creator, "clan-already-in-clan");
            return false;
        }

        if (name.length() < configService.getMinNameLength() || name.length() > configService.getMaxNameLength() || !name.matches("^[a-zA-Z0-9_]+$")) {
            localizationService.sendMessage(creator, "clan-name-invalid", "{MIN}", String.valueOf(configService.getMinNameLength()), "{MAX}", String.valueOf(configService.getMaxNameLength()));
            return false;
        }

        if (clanIdByName.containsKey(name.toLowerCase())) {
            localizationService.sendMessage(creator, "clan-already-exists");
            return false;
        }

        String finalTag = (tag == null || tag.isBlank()) ? name.substring(0, Math.min(4, name.length())).toUpperCase() : tag;
        if (!finalTag.matches("^[a-zA-Z0-9_]{1,10}$")) {
            localizationService.sendMessage(creator, "clan-name-invalid", "{MIN}", "1", "{MAX}", "10");
            return false;
        }
        if (clanIdByTag.containsKey(finalTag.toLowerCase())) {
            localizationService.sendMessage(creator, "clan-already-exists");
            return false;
        }

        int initialRadius = configService.getRadiusForLevel(1);
        int minDistance = configService.getMinDistanceBetweenClans();

        // Check territory overlap
        String worldName = chestLoc.getWorld().getName();
        int cx = chestLoc.getBlockX();
        int cy = chestLoc.getBlockY();
        int cz = chestLoc.getBlockZ();

        for (Clan existing : clansById.values()) {
            Territory et = existing.getTerritory();
            if (et != null && et.wouldOverlap(worldName, cx, cz, initialRadius + minDistance)) {
                localizationService.sendMessage(creator, "clan-overlap", "{CLAN}", existing.getName());
                return false;
            }
        }

        UUID clanId = UUID.randomUUID();
        long now = System.currentTimeMillis();
        Clan clan = new Clan(clanId, name, finalTag, 1, now);
        // Grant initial protection period for the first cycle
        clan.setResupplyExpiresAt(now + (configService.getResupplyCycleSeconds() * 1000L));

        Territory territory = new Territory(clanId, worldName, cx, cy, cz, initialRadius);
        clan.setTerritory(territory);

        ClanMember leader = new ClanMember(creator.getUniqueId(), creator.getName(), clanId, ClanRole.LEADER, now, now);
        clan.addMember(leader);

        registerClanInMemory(clan);

        repository.saveClan(clan);
        repository.saveMember(leader);
        repository.saveTerritory(territory);

        if (dynmapHook != null) {
            dynmapHook.updateTerritory(clan);
        }

        localizationService.sendMessage(creator, "clan-created", "{CLAN}", name);
        return true;
    }

    public boolean disbandClan(Player actor, Clan clan) {
        if (warService != null) {
            warService.handleClanDisbanded(clan);
        }
        if (dynmapHook != null) {
            dynmapHook.removeTerritory(clan);
        }

        unregisterClanInMemory(clan);
        repository.deleteClan(clan.getId());

        for (ClanMember member : clan.getMembers().values()) {
            Player p = Bukkit.getPlayer(member.getUniqueId());
            if (p != null && p.isOnline()) {
                localizationService.sendMessage(p, "clan-disbanded");
            }
        }
        return true;
    }

    public boolean invitePlayer(Player inviter, Player target) {
        Clan clan = getClanByPlayer(inviter.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(inviter, "clan-not-in-clan");
            return false;
        }

        ClanMember inviterMember = clan.getMember(inviter.getUniqueId());
        if (inviterMember == null || !inviterMember.getRole().isAtLeast(ClanRole.OFFICER)) {
            localizationService.sendMessage(inviter, "no-permission");
            return false;
        }

        if (getClanByPlayer(target.getUniqueId()) != null) {
            localizationService.sendMessage(inviter, "player-already-in-clan");
            return false;
        }

        if (clan.getMemberCount() >= configService.getMaxMembers()) {
            localizationService.sendMessage(inviter, "clan-full", "{MAX}", String.valueOf(configService.getMaxMembers()));
            return false;
        }

        long now = System.currentTimeMillis();
        long expiresAt = now + (configService.getInviteTimeoutSeconds() * 1000L);
        ClanInvitation invite = new ClanInvitation(clan.getId(), clan.getName(), target.getUniqueId(), inviter.getUniqueId(), now, expiresAt);

        invitations.computeIfAbsent(target.getUniqueId(), k -> new ConcurrentHashMap<>()).put(clan.getId(), invite);

        localizationService.sendMessage(inviter, "invite-sent", "{PLAYER}", target.getName(), "{SECONDS}", String.valueOf(configService.getInviteTimeoutSeconds()));
        localizationService.sendMessage(target, "invite-received", "{CLAN}", clan.getName());
        return true;
    }

    public boolean acceptInvitation(Player player, String clanName) {
        if (getClanByPlayer(player.getUniqueId()) != null) {
            localizationService.sendMessage(player, "clan-already-in-clan");
            return false;
        }

        Map<UUID, ClanInvitation> playerInvites = invitations.get(player.getUniqueId());
        if (playerInvites == null || playerInvites.isEmpty()) {
            localizationService.sendMessage(player, "invite-expired", "{CLAN}", clanName != null ? clanName : "");
            return false;
        }

        Clan targetClan = null;
        if (clanName != null && !clanName.isBlank()) {
            targetClan = getClanByName(clanName);
            if (targetClan == null) {
                targetClan = getClanByTag(clanName);
            }
        } else {
            // Pick most recent non-expired invitation
            targetClan = playerInvites.values().stream()
                    .filter(inv -> !inv.isExpired(System.currentTimeMillis()))
                    .max(Comparator.comparingLong(ClanInvitation::getCreatedAt))
                    .map(inv -> getClanById(inv.getClanId()))
                    .filter(Objects::nonNull)
                    .orElse(null);
        }

        if (targetClan == null) {
            localizationService.sendMessage(player, "invite-expired", "{CLAN}", clanName != null ? clanName : "");
            return false;
        }

        ClanInvitation invite = playerInvites.get(targetClan.getId());
        if (invite == null || invite.isExpired(System.currentTimeMillis())) {
            localizationService.sendMessage(player, "invite-expired", "{CLAN}", targetClan.getName());
            return false;
        }

        if (targetClan.getMemberCount() >= configService.getMaxMembers()) {
            localizationService.sendMessage(player, "clan-full", "{MAX}", String.valueOf(configService.getMaxMembers()));
            return false;
        }

        playerInvites.remove(targetClan.getId());

        long now = System.currentTimeMillis();
        ClanMember member = new ClanMember(player.getUniqueId(), player.getName(), targetClan.getId(), ClanRole.MEMBER, now, now);
        targetClan.addMember(member);
        playerClanMap.put(player.getUniqueId(), targetClan.getId());

        repository.saveMember(member);

        localizationService.sendMessage(player, "invite-accepted", "{CLAN}", targetClan.getName());
        broadcastToClan(targetClan, "invite-member-joined", "{PLAYER}", player.getName());
        return true;
    }

    public boolean denyInvitation(Player player, String clanName) {
        Map<UUID, ClanInvitation> playerInvites = invitations.get(player.getUniqueId());
        if (playerInvites == null || playerInvites.isEmpty()) {
            localizationService.sendMessage(player, "invite-expired", "{CLAN}", clanName != null ? clanName : "");
            return false;
        }

        Clan targetClan = clanName != null ? getClanByName(clanName) : null;
        if (targetClan != null) {
            playerInvites.remove(targetClan.getId());
            localizationService.sendMessage(player, "invite-denied", "{CLAN}", targetClan.getName());
            return true;
        } else {
            playerInvites.clear();
            localizationService.sendMessage(player, "invite-denied", "{CLAN}", "");
            return true;
        }
    }

    public boolean leaveClan(Player player) {
        Clan clan = getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return false;
        }

        ClanMember member = clan.getMember(player.getUniqueId());
        if (member != null && member.getRole() == ClanRole.LEADER) {
            if (clan.getMemberCount() > 1) {
                localizationService.sendMessage(player, "leave-leader-error");
                return false;
            } else {
                return disbandClan(player, clan);
            }
        }

        clan.removeMember(player.getUniqueId());
        playerClanMap.remove(player.getUniqueId());
        clanChatToggles.remove(player.getUniqueId());
        cancelTeleport(player.getUniqueId());
        repository.deleteMember(player.getUniqueId());

        localizationService.sendMessage(player, "leave-success");
        broadcastToClan(clan, "kick-broadcast", "{PLAYER}", player.getName(), "{ACTOR}", player.getName());
        return true;
    }

    public boolean kickMember(Player actor, String targetName) {
        Clan clan = getClanByPlayer(actor.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(actor, "clan-not-in-clan");
            return false;
        }

        ClanMember actorMember = clan.getMember(actor.getUniqueId());
        ClanMember targetMember = clan.getMembers().values().stream()
                .filter(m -> m.getName().equalsIgnoreCase(targetName))
                .findFirst().orElse(null);

        if (targetMember == null) {
            localizationService.sendMessage(actor, "player-not-found");
            return false;
        }

        if (actorMember == null || !actorMember.getRole().canManage(targetMember.getRole())) {
            localizationService.sendMessage(actor, "cannot-kick-role");
            return false;
        }

        clan.removeMember(targetMember.getUniqueId());
        playerClanMap.remove(targetMember.getUniqueId());
        clanChatToggles.remove(targetMember.getUniqueId());
        cancelTeleport(targetMember.getUniqueId());
        repository.deleteMember(targetMember.getUniqueId());

        Player targetPlayer = Bukkit.getPlayer(targetMember.getUniqueId());
        if (targetPlayer != null && targetPlayer.isOnline()) {
            localizationService.sendMessage(targetPlayer, "kick-success", "{PLAYER}", targetMember.getName());
        }

        localizationService.sendMessage(actor, "kick-success", "{PLAYER}", targetMember.getName());
        broadcastToClan(clan, "kick-broadcast", "{PLAYER}", targetMember.getName(), "{ACTOR}", actor.getName());
        return true;
    }

    public boolean transferLeadership(Player actor, String targetName) {
        Clan clan = getClanByPlayer(actor.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(actor, "clan-not-in-clan");
            return false;
        }

        ClanMember actorMember = clan.getMember(actor.getUniqueId());
        if (actorMember == null || actorMember.getRole() != ClanRole.LEADER) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }

        ClanMember targetMember = clan.getMembers().values().stream()
                .filter(m -> m.getName().equalsIgnoreCase(targetName))
                .findFirst().orElse(null);

        if (targetMember == null || targetMember.getUniqueId().equals(actor.getUniqueId())) {
            localizationService.sendMessage(actor, "player-not-found");
            return false;
        }

        clan.transferLeadership(targetMember.getUniqueId());
        repository.saveMember(actorMember);
        repository.saveMember(targetMember);

        localizationService.sendMessage(actor, "lead-transferred", "{PLAYER}", targetMember.getName());
        Player targetPlayer = Bukkit.getPlayer(targetMember.getUniqueId());
        if (targetPlayer != null && targetPlayer.isOnline()) {
            localizationService.sendMessage(targetPlayer, "lead-transferred", "{PLAYER}", targetMember.getName());
        }
        return true;
    }

    public boolean moveClanChest(Player actor, Location newChestLoc) {
        if (newChestLoc == null || newChestLoc.getWorld() == null) {
            return false;
        }
        Clan clan = getClanByPlayer(actor.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(actor, "clan-not-in-clan");
            return false;
        }

        ClanMember actorMember = clan.getMember(actor.getUniqueId());
        if (actorMember == null || !actorMember.getRole().isAtLeast(ClanRole.OFFICER)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }

        Territory territory = clan.getTerritory();
        if (territory == null) {
            localizationService.sendMessage(actor, "no-territory-chest");
            return false;
        }

        String worldName = newChestLoc.getWorld().getName();
        int cx = newChestLoc.getBlockX();
        int cy = newChestLoc.getBlockY();
        int cz = newChestLoc.getBlockZ();
        int minDistance = configService.getMinDistanceBetweenClans();

        for (Clan other : clansById.values()) {
            if (other.getId().equals(clan.getId())) continue;
            Territory ot = other.getTerritory();
            if (ot != null && ot.wouldOverlap(worldName, cx, cz, territory.getRadius() + minDistance)) {
                localizationService.sendMessage(actor, "clan-overlap", "{CLAN}", other.getName());
                return false;
            }
        }

        territory.setCenter(worldName, cx, cy, cz);
        repository.saveTerritory(territory);

        if (dynmapHook != null) {
            dynmapHook.updateTerritory(clan);
        }

        localizationService.sendMessage(actor, "chest-moved");
        return true;
    }

    public void teleportToClanChest(Player player) {
        Clan clan = getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            localizationService.sendMessage(player, "clan-not-in-clan");
            return;
        }

        Territory territory = clan.getTerritory();
        if (territory == null || Bukkit.getWorld(territory.getWorld()) == null) {
            localizationService.sendMessage(player, "no-territory-chest");
            return;
        }

        int warmup = configService.getTpWarmupSeconds();
        if (warmup <= 0) {
            doTeleport(player, territory);
            return;
        }

        cancelTeleport(player.getUniqueId());

        localizationService.sendMessage(player, "tp-warmup", "{SECONDS}", String.valueOf(warmup));
        teleportInitialLocations.put(player.getUniqueId(), player.getLocation().clone());

        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            activeTeleports.remove(player.getUniqueId());
            teleportInitialLocations.remove(player.getUniqueId());
            if (player.isOnline()) {
                doTeleport(player, territory);
            }
        }, warmup * 20L);

        activeTeleports.put(player.getUniqueId(), task);
    }

    private void doTeleport(Player player, Territory territory) {
        World world = Bukkit.getWorld(territory.getWorld());
        if (world == null) {
            localizationService.sendMessage(player, "no-territory-chest");
            return;
        }
        Location target = new Location(
                world,
                territory.getCenterX() + 0.5,
                territory.getCenterY() + 1.0,
                territory.getCenterZ() + 0.5
        );
        player.teleportAsync(target).thenAccept(success -> {
            if (success && player.isOnline()) {
                localizationService.sendMessage(player, "tp-success");
            }
        });
    }

    public void cancelTeleport(UUID playerUuid) {
        BukkitTask task = activeTeleports.remove(playerUuid);
        teleportInitialLocations.remove(playerUuid);
        if (task != null) {
            task.cancel();
            Player player = Bukkit.getPlayer(playerUuid);
            if (player != null && player.isOnline()) {
                localizationService.sendMessage(player, "tp-cancelled");
            }
        }
    }

    public void cancelAllTeleports() {
        for (BukkitTask task : activeTeleports.values()) {
            task.cancel();
        }
        activeTeleports.clear();
        teleportInitialLocations.clear();
    }

    public Location getTeleportInitialLocation(UUID playerUuid) {
        return teleportInitialLocations.get(playerUuid);
    }

    public boolean isTeleporting(UUID playerUuid) {
        return activeTeleports.containsKey(playerUuid);
    }

    public boolean toggleClanChat(UUID playerUuid) {
        if (clanChatToggles.contains(playerUuid)) {
            clanChatToggles.remove(playerUuid);
            return false;
        } else {
            clanChatToggles.add(playerUuid);
            return true;
        }
    }

    public boolean isClanChatActive(UUID playerUuid) {
        return clanChatToggles.contains(playerUuid);
    }

    public void broadcastToClan(Clan clan, String key, String... placeholders) {
        for (ClanMember member : clan.getMembers().values()) {
            Player p = Bukkit.getPlayer(member.getUniqueId());
            if (p != null && p.isOnline()) {
                localizationService.sendMessage(p, key, placeholders);
            }
        }
    }

    public void saveClan(Clan clan) {
        if (clan != null) {
            repository.saveClan(clan);
        }
    }

    public Clan getClanByPlayer(UUID playerUuid) {
        if (playerUuid == null) return null;
        UUID clanId = playerClanMap.get(playerUuid);
        return clanId != null ? clansById.get(clanId) : null;
    }

    public Clan getClanById(UUID clanId) {
        return clanId != null ? clansById.get(clanId) : null;
    }

    public Clan getClanByName(String name) {
        if (name == null) return null;
        UUID clanId = clanIdByName.get(name.toLowerCase());
        return clanId != null ? clansById.get(clanId) : null;
    }

    public Clan getClanByTag(String tag) {
        if (tag == null) return null;
        UUID clanId = clanIdByTag.get(tag.toLowerCase());
        return clanId != null ? clansById.get(clanId) : null;
    }

    public Clan getClanAtLocation(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        String world = loc.getWorld().getName();
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();

        for (Clan clan : clansById.values()) {
            Territory territory = clan.getTerritory();
            if (territory != null && territory.contains(world, x, y, z)) {
                return clan;
            }
        }
        return null;
    }

    public boolean isClanChest(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        Clan clan = getClanAtLocation(loc);
        if (clan == null || clan.getTerritory() == null) return false;
        return clan.getTerritory().isChestLocation(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    public Collection<Clan> getAllClans() {
        return Collections.unmodifiableCollection(clansById.values());
    }

    public void updateMemberActivity(UUID playerUuid, String name) {
        Clan clan = getClanByPlayer(playerUuid);
        if (clan != null) {
            ClanMember member = clan.getMember(playerUuid);
            if (member != null) {
                member.setName(name);
                member.setLastSeen(System.currentTimeMillis());
                repository.saveMember(member);
            }
        }
    }
}
