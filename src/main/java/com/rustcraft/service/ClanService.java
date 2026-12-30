package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanInvitation;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.hook.DynmapHook;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.TerritoryIndex;
import com.rustcraft.ui.WorldEffectsService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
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
    private HudService hudService;
    private WorldEffectsService worldEffectsService;
    private ClanProgressionService progressionService;
    private LockService lockService;
    private LandmineService landmineService;
    private ResupplyService resupplyService;
    private final TerritoryIndex territoryIndex = new TerritoryIndex();

    private final Map<UUID, Clan> clansById = new ConcurrentHashMap<>();
    private final Map<String, UUID> clanIdByName = new ConcurrentHashMap<>();
    private final Map<String, UUID> clanIdByTag = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> playerClanMap = new ConcurrentHashMap<>();

    // Invitations: targetUuid -> Map<clanId, ClanInvitation>
    private final Map<UUID, Map<UUID, ClanInvitation>> invitations = new ConcurrentHashMap<>();
    // Join requests: clanId -> Map<applicantUuid, JoinRequest>
    private final Map<UUID, Map<UUID, JoinRequest>> joinRequests = new ConcurrentHashMap<>();

    public record JoinRequest(UUID clanId, UUID applicantUuid, String applicantName, long createdAt, long expiresAt) {
        public boolean isExpired(long now) {
            return now >= expiresAt;
        }
    }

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

    public void setHudService(HudService hudService) {
        this.hudService = hudService;
    }

    public void setWorldEffectsService(WorldEffectsService worldEffectsService) {
        this.worldEffectsService = worldEffectsService;
    }

    public void setProgressionService(ClanProgressionService progressionService) {
        this.progressionService = progressionService;
    }

    public ClanProgressionService getProgressionService() {
        return progressionService;
    }

    public void setLockService(LockService lockService) {
        this.lockService = lockService;
    }

    public void setLandmineService(LandmineService landmineService) {
        this.landmineService = landmineService;
    }

    public void setResupplyService(ResupplyService resupplyService) {
        this.resupplyService = resupplyService;
    }

    public DynmapHook getDynmapHook() {
        return dynmapHook;
    }

    public void refreshTerritoryIndex(Clan clan) {
        if (clan == null) return;
        territoryIndex.removeByClanId(clan.getId());
        if (clan.getTerritory() != null) {
            territoryIndex.add(clan.getTerritory());
        }
    }

    /**
     * Result of clamping a clan's desired territory radius against neighboring clans.
     */
    public record RadiusCapResult(int allowedRadius, String blockingClanName) {
        public boolean wasCapped() {
            return blockingClanName != null;
        }
    }

    /**
     * Caps {@code desiredRadius} so {@code clan}'s territory never overlaps another clan's territory
     * (preserving {@code min-distance-between-clans}). When expanding, never shrinks below the clan's
     * current radius if legacy data already placed two clans too close.
     */
    public RadiusCapResult capExpansionRadius(Clan clan, int desiredRadius) {
        Territory self = clan != null ? clan.getTerritory() : null;
        if (self == null) {
            return new RadiusCapResult(Math.max(1, desiredRadius), null);
        }
        int current = self.getRadius();
        int target = Math.max(1, desiredRadius);
        if (target <= current) {
            return new RadiusCapResult(target, null);
        }

        int minGap = configService.getMinDistanceBetweenClans();
        int capped = target;
        String blockingClan = null;

        for (Clan other : clansById.values()) {
            if (other.getId().equals(clan.getId())) continue;
            Territory ot = other.getTerritory();
            if (ot == null) continue;
            int maxAllowed = self.maxRadiusWithoutOverlapping(ot, minGap);
            if (maxAllowed < capped) {
                capped = maxAllowed;
                blockingClan = other.getName();
            }
        }

        // Also cap expansion against the Overworld Spawn Safe Zone so clans cannot swallow Spawn
        org.bukkit.World worldObj = Bukkit.getWorld(self.getWorld());
        if (worldObj != null && worldObj.getEnvironment() == org.bukkit.World.Environment.NORMAL) {
            Location spawn = worldObj.getSpawnLocation();
            int spawnSafe = Math.max(32, plugin.getConfig().getInt("protection.spawn-safe-radius", 72));
            int maxFromSpawn = self.maxRadiusWithoutOverlappingBox(
                    self.getWorld(),
                    spawn.getBlockX() - spawnSafe, spawn.getBlockX() + spawnSafe,
                    spawn.getBlockZ() - spawnSafe, spawn.getBlockZ() + spawnSafe,
                    10
            );
            if (maxFromSpawn < capped) {
                capped = maxFromSpawn;
                blockingClan = "Zona Segura del Spawn";
            }
        }

        // Also cap expansion against unique Block 2 Monuments (small structures remain wrap-able & protected)
        if (plugin instanceof com.rustcraft.RustCraftPlugin rcp && rcp.getStructureService() != null) {
            for (com.rustcraft.domain.model.StructureInstance inst : rcp.getStructureService().getStructureInstances()) {
                if (inst.category() != com.rustcraft.domain.model.StructureCategory.MONUMENT) continue;
                int maxFromMon = self.maxRadiusWithoutOverlappingBox(
                        inst.world(), inst.minX(), inst.maxX(), inst.minZ(), inst.maxZ(), 12
                );
                if (maxFromMon < capped) {
                    capped = maxFromMon;
                    com.rustcraft.domain.model.StructureType st = com.rustcraft.domain.model.StructureType.parse(inst.type());
                    blockingClan = (st != null) ? st.getDisplayName() : inst.type();
                }
            }
        }

        if (blockingClan != null) {
            return new RadiusCapResult(Math.max(current, capped), blockingClan);
        }
        return new RadiusCapResult(target, null);
    }

    /**
     * Notifies clan members when a territory expansion newly absorbs one or more SMALL structures.
     * Small structures remain protected (cannot break/build inside) even inside clan territory.
     */
    public void notifyAbsorbedSmallStructures(Clan clan, int previousRadius, int newRadius) {
        if (clan == null || newRadius <= previousRadius) return;
        Territory t = clan.getTerritory();
        if (t == null) return;
        if (!(plugin instanceof com.rustcraft.RustCraftPlugin rcp) || rcp.getStructureService() == null) return;

        int cx = t.getCenterX();
        int cz = t.getCenterZ();
        int oldMinX = cx - previousRadius, oldMaxX = cx + previousRadius;
        int oldMinZ = cz - previousRadius, oldMaxZ = cz + previousRadius;
        int newMinX = cx - newRadius, newMaxX = cx + newRadius;
        int newMinZ = cz - newRadius, newMaxZ = cz + newRadius;

        for (com.rustcraft.domain.model.StructureInstance inst : rcp.getStructureService().getStructureInstances()) {
            if (inst.category() != com.rustcraft.domain.model.StructureCategory.SMALL) continue;
            if (!inst.world().equalsIgnoreCase(t.getWorld())) continue;

            boolean overlapsNew = inst.maxX() >= newMinX && inst.minX() <= newMaxX
                    && inst.maxZ() >= newMinZ && inst.minZ() <= newMaxZ;
            boolean overlappedOld = inst.maxX() >= oldMinX && inst.minX() <= oldMaxX
                    && inst.maxZ() >= oldMinZ && inst.minZ() <= oldMaxZ;

            if (overlapsNew && !overlappedOld) {
                com.rustcraft.domain.model.StructureType st = com.rustcraft.domain.model.StructureType.parse(inst.type());
                String display = st != null ? st.getDisplayName() : inst.type();
                broadcastToClan(clan, "territory-absorbed-structure", "{STRUCTURE}", display);
            }
        }
    }

    public void initialize() {
        clansById.clear();
        clanIdByName.clear();
        clanIdByTag.clear();
        playerClanMap.clear();
        territoryIndex.clear();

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
        if (clan.getTerritory() != null) {
            territoryIndex.add(clan.getTerritory());
        }
    }

    private void unregisterClanInMemory(Clan clan) {
        clansById.remove(clan.getId());
        clanIdByName.remove(clan.getName().toLowerCase());
        clanIdByTag.remove(clan.getTag().toLowerCase());
        territoryIndex.removeByClanId(clan.getId());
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

        // Block creating a clan inside or overlapping the Spawn Safe Zone
        if (chestLoc.getWorld().getEnvironment() == World.Environment.NORMAL) {
            int minSpawnDist = Math.max(0, plugin.getConfig().getInt("territory.min-distance-from-spawn", 150));
            org.bukkit.Location spawn = chestLoc.getWorld().getSpawnLocation();
            if (!com.rustcraft.domain.service.StructureDistributionValidator.isOutsideSpawnExclusion(
                    chestLoc.getBlockX(), chestLoc.getBlockZ(),
                    spawn.getBlockX(), spawn.getBlockZ(), minSpawnDist)) {
                creator.sendMessage(localizationService.parse(
                        "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#EF4444>No puedes fundar un clan dentro ni cerca de la Zona Segura del Spawn (mínimo <#FACC15>"
                                + minSpawnDist + " bloques</#FACC15>)."));
                return false;
            }
            if (plugin instanceof com.rustcraft.RustCraftPlugin rcp
                    && rcp.getStructureService() != null
                    && (rcp.getStructureService().isInsideMonument(chestLoc, initialRadius + 16)
                    || rcp.getStructureService().isInsideProtectedStructure(chestLoc, initialRadius + 4))) {
                creator.sendMessage(localizationService.parse(
                        "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#EF4444>No puedes fundar un clan dentro ni pegado a una Estructura o Monumento protegido."));
                return false;
            }
        }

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

        // Economy sink: charge clan creation cost via Vault if configured (> 0)
        double creationCost = plugin.getConfig().getDouble("economy.clan-creation-cost", 1000.0);
        if (creationCost > 0.0 && plugin instanceof com.rustcraft.RustCraftPlugin rcp
                && rcp.getEconomyService() != null && rcp.getEconomyService().getVaultHook() != null
                && rcp.getEconomyService().getVaultHook().isAvailable()) {
            var vh = rcp.getEconomyService().getVaultHook();
            if (!vh.has(creator, creationCost)) {
                creator.sendMessage(localizationService.parse(
                        "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#EF4444>Necesitas <#FACC15>"
                                + String.format(java.util.Locale.forLanguageTag("es-ES"), "%,.0f$", creationCost)
                                + "</#FACC15> de Chatarra para fundar un clan."));
                return false;
            }
            if (!vh.withdraw(creator, creationCost)) {
                return false;
            }
            creator.sendMessage(localizationService.parse(
                    "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#94A3B8>Has pagado <#FACC15>"
                            + String.format(java.util.Locale.forLanguageTag("es-ES"), "%,.0f$", creationCost)
                            + "</#FACC15> de Chatarra por fundar el clan."));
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
        if (worldEffectsService != null) {
            worldEffectsService.updateHologram(clan);
        }
        ensureClanChestTopHitbox(territory);

        localizationService.sendMessage(creator, "clan-created", "{CLAN}", name);
        return true;
    }

    public boolean disbandClan(Player actor, Clan clan) {
        if (clan == null || !clansById.containsKey(clan.getId())) {
            return false;
        }
        if (actor != null) {
            ClanMember m = clan.getMember(actor.getUniqueId());
            if (m == null || m.getRole() != ClanRole.LEADER) {
                localizationService.sendMessage(actor, "no-permission");
                return false;
            }
        }
        if (warService != null) {
            warService.handleClanDisbanded(clan);
        }
        if (lockService != null) {
            lockService.purgeClan(clan.getId());
        }
        if (landmineService != null) {
            landmineService.purgeClan(clan.getId());
        }
        if (resupplyService != null) {
            resupplyService.purgeClan(clan.getId());
        }
        invitations.values().forEach(map -> map.remove(clan.getId()));
        joinRequests.remove(clan.getId());
        if (dynmapHook != null) {
            dynmapHook.removeTerritory(clan);
        }
        if (worldEffectsService != null) {
            worldEffectsService.removeHologram(clan.getId());
        }
        clearClanChestTopHitbox(clan.getTerritory());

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

        if (!clan.hasPermission(inviter.getUniqueId(), ClanPermission.INVITE)) {
            localizationService.sendMessage(inviter, "no-permission");
            return false;
        }

        if (getClanByPlayer(target.getUniqueId()) != null) {
            localizationService.sendMessage(inviter, "player-already-in-clan");
            return false;
        }

        int maxMembers = progressionService != null ? progressionService.getEffectiveMaxMembers(clan) : configService.getMaxMembers();
        if (clan.getMemberCount() >= maxMembers) {
            localizationService.sendMessage(inviter, "clan-full", "{MAX}", String.valueOf(maxMembers));
            return false;
        }

        long now = System.currentTimeMillis();
        long expiresAt = now + (configService.getInviteTimeoutSeconds() * 1000L);
        ClanInvitation invite = new ClanInvitation(clan.getId(), clan.getName(), target.getUniqueId(), inviter.getUniqueId(), now, expiresAt);

        invitations.computeIfAbsent(target.getUniqueId(), k -> new ConcurrentHashMap<>()).put(clan.getId(), invite);

        localizationService.sendMessage(inviter, "invite-sent", "{PLAYER}", target.getName(), "{SECONDS}", String.valueOf(configService.getInviteTimeoutSeconds()));

        // Interactive invitation with clickable [✔ ACCEPT] / [✖ DENY] buttons and rich hover
        String leaderName = clan.getLeader().map(ClanMember::getName).orElse(inviter.getName());
        Component hover = localizationService.getComponent("invite-hover",
                "{CLAN}", clan.getName(),
                "{TAG}", clan.getTag(),
                "{LEADER}", leaderName,
                "{LEVEL}", String.valueOf(clan.getLevel()),
                "{MEMBERS}", String.valueOf(clan.getMemberCount()),
                "{MAX}", String.valueOf(configService.getMaxMembers()));

        Component acceptBtn = localizationService.getComponent("invite-accept-btn")
                .clickEvent(ClickEvent.runCommand("/clan accept " + clan.getName()))
                .hoverEvent(HoverEvent.showText(hover));

        Component denyBtn = localizationService.getComponent("invite-deny-btn")
                .clickEvent(ClickEvent.runCommand("/clan deny " + clan.getName()))
                .hoverEvent(HoverEvent.showText(hover));

        Component inviteMsg = localizationService.getComponent("invite-received", "{CLAN}", clan.getName())
                .hoverEvent(HoverEvent.showText(hover))
                .append(Component.space())
                .append(acceptBtn)
                .append(Component.space())
                .append(denyBtn);

        localizationService.sendPrefixed(target, inviteMsg);
        if (hudService != null) {
            hudService.playSound(target, "territory-enter");
        }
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

        int maxMembers = progressionService != null ? progressionService.getEffectiveMaxMembers(targetClan) : configService.getMaxMembers();
        if (targetClan.getMemberCount() >= maxMembers) {
            localizationService.sendMessage(player, "clan-full", "{MAX}", String.valueOf(maxMembers));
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

        if (targetMember.getRole() == ClanRole.LEADER
                || !clan.hasPermission(actor.getUniqueId(), ClanPermission.KICK)
                || (actorMember != null && actorMember.getRole() != ClanRole.LEADER && !actorMember.getRole().canManage(targetMember.getRole()))) {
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

        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MOVE_CHEST)) {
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

        if (newChestLoc.getWorld().getEnvironment() == World.Environment.NORMAL) {
            int minSpawnDist = Math.max(0, plugin.getConfig().getInt("territory.min-distance-from-spawn", 150));
            org.bukkit.Location spawn = newChestLoc.getWorld().getSpawnLocation();
            if (!com.rustcraft.domain.service.StructureDistributionValidator.isOutsideSpawnExclusion(
                    cx, cz, spawn.getBlockX(), spawn.getBlockZ(), minSpawnDist)) {
                actor.sendMessage(localizationService.parse(
                        "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#EF4444>No puedes mover el clan dentro ni cerca de la Zona Segura del Spawn (mínimo <#FACC15>"
                                + minSpawnDist + " bloques</#FACC15>)."));
                return false;
            }
            if (plugin instanceof com.rustcraft.RustCraftPlugin rcp
                    && rcp.getStructureService() != null
                    && (rcp.getStructureService().isInsideMonument(newChestLoc, territory.getRadius() + 16)
                    || rcp.getStructureService().isInsideProtectedStructure(newChestLoc, territory.getRadius() + 4))) {
                actor.sendMessage(localizationService.parse(
                        "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#EF4444>No puedes mover el clan dentro ni pegado a una Estructura o Monumento protegido."));
                return false;
            }
        }

        for (Clan other : clansById.values()) {
            if (other.getId().equals(clan.getId())) continue;
            Territory ot = other.getTerritory();
            if (ot != null && ot.wouldOverlap(worldName, cx, cz, territory.getRadius() + minDistance)) {
                localizationService.sendMessage(actor, "clan-overlap", "{CLAN}", other.getName());
                return false;
            }
        }

        clearClanChestTopHitbox(territory);
        territory.setCenter(worldName, cx, cy, cz);
        refreshTerritoryIndex(clan);
        repository.saveTerritory(territory);
        ensureClanChestTopHitbox(territory);

        if (dynmapHook != null) {
            dynmapHook.updateTerritory(clan);
        }
        if (worldEffectsService != null) {
            worldEffectsService.updateHologram(clan);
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

        int warmup = progressionService != null
                ? progressionService.getEffectiveTpWarmupSeconds(clan)
                : configService.getTpWarmupSeconds();
        if (warmup <= 0) {
            doTeleport(player, territory);
            return;
        }

        cancelTeleport(player.getUniqueId());

        localizationService.sendMessage(player, "tp-warmup", "{SECONDS}", String.valueOf(warmup));
        teleportInitialLocations.put(player.getUniqueId(), player.getLocation().clone());

        final int[] remaining = {warmup};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline()) {
                cancelTeleport(player.getUniqueId());
                return;
            }
            if (remaining[0] <= 0) {
                BukkitTask self = activeTeleports.remove(player.getUniqueId());
                teleportInitialLocations.remove(player.getUniqueId());
                if (self != null) self.cancel();
                doTeleport(player, territory);
                return;
            }
            if (hudService != null) {
                hudService.onTeleportTick(player, remaining[0], warmup);
            }
            remaining[0]--;
        }, 0L, 20L);

        activeTeleports.put(player.getUniqueId(), task);
    }

    private void doTeleport(Player player, Territory territory) {
        World world = Bukkit.getWorld(territory.getWorld());
        if (world == null) {
            localizationService.sendMessage(player, "no-territory-chest");
            return;
        }
        Location target = findSafeLocationAroundChest(world, territory);
        player.teleportAsync(target).thenAccept(success -> {
            if (success && player.isOnline()) {
                localizationService.sendMessage(player, "tp-success");
                if (hudService != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> hudService.onTeleportSuccess(player));
                }
            }
        });
    }

    /**
     * Finds a safe standing spot around the 2-block-tall Clan Tool Cupboard instead of
     * teleporting on top of the barrel inside its upper BARRIER hitbox.
     */
    private Location findSafeLocationAroundChest(World world, Territory territory) {
        int cx = territory.getCenterX();
        int cy = territory.getCenterY();
        int cz = territory.getCenterZ();

        int[][] offsets = {
                // Distance 1 cardinal
                {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                // Distance 1 diagonal
                {1, 1}, {1, -1}, {-1, 1}, {-1, -1},
                // Distance 2 cardinal & outer ring
                {2, 0}, {-2, 0}, {0, 2}, {0, -2},
                {2, 1}, {2, -1}, {-2, 1}, {-2, -1},
                {1, 2}, {-1, 2}, {1, -2}, {-1, -2}
        };
        int[] yOffsets = {0, -1, 1, -2, 2};

        for (int[] off : offsets) {
            int x = cx + off[0];
            int z = cz + off[1];
            for (int dy : yOffsets) {
                int y = cy + dy;
                if (y <= world.getMinHeight() || y + 1 >= world.getMaxHeight()) continue;
                if (isSafeStandingSpot(world, x, y, z)) {
                    return lookAtChest(new Location(world, x + 0.5, y, z + 0.5), cx, cz);
                }
            }
        }

        // Fallback: 2 blocks above barrel (clear of upper BARRIER hitbox)
        return new Location(world, cx + 0.5, cy + 2.0, cz + 0.5);
    }

    private boolean isSafeStandingSpot(World world, int x, int y, int z) {
        org.bukkit.block.Block ground = world.getBlockAt(x, y - 1, z);
        org.bukkit.block.Block feet = world.getBlockAt(x, y, z);
        org.bukkit.block.Block head = world.getBlockAt(x, y + 1, z);
        return !ground.isPassable() && !ground.isLiquid()
                && feet.isPassable() && !feet.isLiquid()
                && head.isPassable() && !head.isLiquid();
    }

    private Location lookAtChest(Location loc, int chestX, int chestZ) {
        double dx = (chestX + 0.5) - loc.getX();
        double dz = (chestZ + 0.5) - loc.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        loc.setYaw(yaw);
        loc.setPitch(10.0f);
        return loc;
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
        Territory found = territoryIndex.findAt(
                loc.getWorld().getName(),
                loc.getBlockX(),
                loc.getBlockY(),
                loc.getBlockZ()
        );
        return found != null ? clansById.get(found.getClanId()) : null;
    }

    public List<ClanInvitation> getPendingInvitations(UUID playerUuid) {
        Map<UUID, ClanInvitation> map = invitations.get(playerUuid);
        if (map == null || map.isEmpty()) return Collections.emptyList();
        long now = System.currentTimeMillis();
        return map.values().stream()
                .filter(inv -> !inv.isExpired(now))
                .sorted(Comparator.comparingLong(ClanInvitation::getCreatedAt).reversed())
                .toList();
    }

    public boolean sendJoinRequest(Player applicant, Clan clan) {
        boolean es = "es".equalsIgnoreCase(configService.getLanguage());
        if (clan == null) return false;
        if (getClanByPlayer(applicant.getUniqueId()) != null) {
            localizationService.sendMessage(applicant, "clan-already-in-clan");
            return false;
        }
        int maxMembers = progressionService != null ? progressionService.getEffectiveMaxMembers(clan) : configService.getMaxMembers();
        if (clan.getMemberCount() >= maxMembers) {
            localizationService.sendMessage(applicant, "clan-full", "{MAX}", String.valueOf(maxMembers));
            return false;
        }
        long now = System.currentTimeMillis();
        Map<UUID, JoinRequest> map = joinRequests.computeIfAbsent(clan.getId(), k -> new ConcurrentHashMap<>());
        JoinRequest existing = map.get(applicant.getUniqueId());
        if (existing != null && !existing.isExpired(now)) {
            localizationService.sendPrefixed(applicant, localizationService.parse(
                    es ? "<warn>Ya tienes una solicitud pendiente en <white>" + clan.getName() + "</white>.</warn>"
                       : "<warn>You already have a pending request to <white>" + clan.getName() + "</white>.</warn>"
            ));
            return false;
        }

        // If player already has a pending invite from this clan, accept it directly
        Map<UUID, ClanInvitation> playerInvites = invitations.get(applicant.getUniqueId());
        if (playerInvites != null) {
            ClanInvitation inv = playerInvites.get(clan.getId());
            if (inv != null && !inv.isExpired(now)) {
                return acceptInvitation(applicant, clan.getName());
            }
        }

        long ttlMs = 7L * 24L * 60L * 60L * 1000L; // 7 days
        JoinRequest req = new JoinRequest(clan.getId(), applicant.getUniqueId(), applicant.getName(), now, now + ttlMs);
        map.put(applicant.getUniqueId(), req);

        localizationService.sendPrefixed(applicant, localizationService.parse(
                es ? "<rad>✔ Solicitud enviada a <white>" + clan.getName() + "</white> [" + clan.getTag() + "].</rad>"
                   : "<rad>✔ Join request sent to <white>" + clan.getName() + "</white> [" + clan.getTag() + "].</rad>"
        ));
        if (hudService != null) {
            hudService.playSound(applicant, "gui-confirm");
        }

        for (ClanMember member : clan.getMembers().values()) {
            if (!clan.hasPermission(member.getUniqueId(), ClanPermission.INVITE)) continue;
            Player online = Bukkit.getPlayer(member.getUniqueId());
            if (online != null && online.isOnline()) {
                localizationService.sendPrefixed(online, localizationService.parse(
                        es ? "<warn>✉ <white>" + applicant.getName() + "</white> ha solicitado unirse al clan. Ábrelo en <rad>/clan → Miembros → Solicitudes</rad>.</warn>"
                           : "<warn>✉ <white>" + applicant.getName() + "</white> requested to join your clan. Open <rad>/clan → Members → Requests</rad>.</warn>"
                ));
                if (hudService != null) {
                    hudService.playSound(online, "territory-enter");
                }
            }
        }
        return true;
    }

    public boolean hasPendingJoinRequest(UUID clanId, UUID applicantUuid) {
        Map<UUID, JoinRequest> map = joinRequests.get(clanId);
        if (map == null) return false;
        JoinRequest req = map.get(applicantUuid);
        if (req == null) return false;
        if (req.isExpired(System.currentTimeMillis())) {
            map.remove(applicantUuid);
            return false;
        }
        return true;
    }

    public List<JoinRequest> getPendingJoinRequests(UUID clanId) {
        Map<UUID, JoinRequest> map = joinRequests.get(clanId);
        if (map == null || map.isEmpty()) return Collections.emptyList();
        long now = System.currentTimeMillis();
        map.entrySet().removeIf(e -> e.getValue().isExpired(now));
        return map.values().stream()
                .sorted(Comparator.comparingLong(JoinRequest::createdAt).reversed())
                .toList();
    }

    public boolean acceptJoinRequest(Player actor, Clan clan, UUID applicantUuid) {
        boolean es = "es".equalsIgnoreCase(configService.getLanguage());
        if (clan == null || !clan.hasPermission(actor.getUniqueId(), ClanPermission.INVITE)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        Map<UUID, JoinRequest> map = joinRequests.get(clan.getId());
        JoinRequest req = map != null ? map.remove(applicantUuid) : null;
        if (req == null || req.isExpired(System.currentTimeMillis())) {
            localizationService.sendPrefixed(actor, localizationService.parse(
                    es ? "<blood>Esa solicitud ya expiró o fue atendida.</blood>"
                       : "<blood>That request has expired or was already handled.</blood>"
            ));
            return false;
        }
        if (getClanByPlayer(applicantUuid) != null) {
            localizationService.sendPrefixed(actor, localizationService.parse(
                    es ? "<blood>" + req.applicantName() + " ya pertenece a otro clan.</blood>"
                       : "<blood>" + req.applicantName() + " is already in another clan.</blood>"
            ));
            return false;
        }
        int maxMembers = progressionService != null ? progressionService.getEffectiveMaxMembers(clan) : configService.getMaxMembers();
        if (clan.getMemberCount() >= maxMembers) {
            localizationService.sendMessage(actor, "clan-full", "{MAX}", String.valueOf(maxMembers));
            return false;
        }

        // Remove any other pending requests/invitations for this applicant
        joinRequests.values().forEach(m -> m.remove(applicantUuid));
        invitations.remove(applicantUuid);

        long now = System.currentTimeMillis();
        ClanMember member = new ClanMember(applicantUuid, req.applicantName(), clan.getId(), ClanRole.MEMBER, now, now);
        clan.addMember(member);
        playerClanMap.put(applicantUuid, clan.getId());
        repository.saveMember(member);

        broadcastToClan(clan, "invite-member-joined", "{PLAYER}", req.applicantName());
        Player onlineApplicant = Bukkit.getPlayer(applicantUuid);
        if (onlineApplicant != null && onlineApplicant.isOnline()) {
            localizationService.sendMessage(onlineApplicant, "invite-accepted", "{CLAN}", clan.getName());
            if (hudService != null) {
                hudService.playSound(onlineApplicant, "gui-confirm");
            }
        }
        return true;
    }

    public boolean denyJoinRequest(Player actor, Clan clan, UUID applicantUuid) {
        boolean es = "es".equalsIgnoreCase(configService.getLanguage());
        if (clan == null || !clan.hasPermission(actor.getUniqueId(), ClanPermission.INVITE)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }
        Map<UUID, JoinRequest> map = joinRequests.get(clan.getId());
        JoinRequest req = map != null ? map.remove(applicantUuid) : null;
        if (req == null) return false;
        localizationService.sendPrefixed(actor, localizationService.parse(
                es ? "<metal>Solicitud de <white>" + req.applicantName() + "</white> rechazada.</metal>"
                   : "<metal>Denied request from <white>" + req.applicantName() + "</white>.</metal>"
        ));
        Player onlineApplicant = Bukkit.getPlayer(applicantUuid);
        if (onlineApplicant != null && onlineApplicant.isOnline()) {
            localizationService.sendPrefixed(onlineApplicant, localizationService.parse(
                    es ? "<blood>Tu solicitud para unirte a <white>" + clan.getName() + "</white> fue rechazada.</blood>"
                       : "<blood>Your request to join <white>" + clan.getName() + "</white> was denied.</blood>"
            ));
        }
        return true;
    }

    public boolean isClanChest(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        Clan clan = getClanAtLocation(loc);
        if (clan == null || clan.getTerritory() == null) return false;
        return clan.getTerritory().isChestLocation(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    /**
     * Returns true if the given location is the upper half (centerY + 1) of a 2-block-tall Clan Tool Cupboard.
     */
    public boolean isClanChestTop(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        Clan clan = getClanAtLocation(loc);
        if (clan == null || clan.getTerritory() == null) return false;
        return clan.getTerritory().isChestLocation(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY() - 1, loc.getBlockZ());
    }

    /**
     * Places a solid invisible BARRIER directly above the Clan Barrel (only if that space is AIR)
     * so the tall 3D Tool Cupboard cannot be walked through, built inside, and forwards right-clicks.
     */
    public void ensureClanChestTopHitbox(Territory t) {
        if (t == null || !configService.isRpCustomBlockModels()) return;
        World world = Bukkit.getWorld(t.getWorld());
        if (world == null) return;
        int topY = t.getCenterY() + 1;
        if (topY >= world.getMaxHeight()) return;
        if (!world.isChunkLoaded(Math.floorDiv(t.getCenterX(), 16), Math.floorDiv(t.getCenterZ(), 16))) return;
        org.bukkit.block.Block top = world.getBlockAt(t.getCenterX(), topY, t.getCenterZ());
        if (top.getType().isAir()) {
            top.setType(Material.BARRIER, false);
        }
    }

    /**
     * Safely removes the upper Tool Cupboard BARRIER hitbox if present (never touches player-built blocks).
     */
    public void clearClanChestTopHitbox(Territory t) {
        if (t == null) return;
        World world = Bukkit.getWorld(t.getWorld());
        if (world == null) return;
        int topY = t.getCenterY() + 1;
        if (topY >= world.getMaxHeight()) return;
        if (!world.isChunkLoaded(Math.floorDiv(t.getCenterX(), 16), Math.floorDiv(t.getCenterZ(), 16))) return;
        org.bukkit.block.Block top = world.getBlockAt(t.getCenterX(), topY, t.getCenterZ());
        if (top.getType() == Material.BARRIER) {
            top.setType(Material.AIR, false);
        }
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
