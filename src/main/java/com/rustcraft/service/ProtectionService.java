package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ContainerLock;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.WorldEffectsService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Iterator;
import java.util.List;

public class ProtectionService {
    private final ClanService clanService;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private HudService hudService;
    private WorldEffectsService worldEffectsService;
    private LockService lockService;
    private ClanProgressionService progressionService;
    private StructureService structureService;
    private SpecialItemService specialItemService;

    public ProtectionService(ClanService clanService, ConfigService configService, LocalizationService localizationService) {
        this.clanService = clanService;
        this.configService = configService;
        this.localizationService = localizationService;
    }

    public void setSpecialItemService(SpecialItemService specialItemService) {
        this.specialItemService = specialItemService;
    }

    public void setStructureService(StructureService structureService) {
        this.structureService = structureService;
    }

    public void setHudService(HudService hudService) {
        this.hudService = hudService;
    }

    public void setWorldEffectsService(WorldEffectsService worldEffectsService) {
        this.worldEffectsService = worldEffectsService;
    }

    public void setLockService(LockService lockService) {
        this.lockService = lockService;
    }

    public void setProgressionService(ClanProgressionService progressionService) {
        this.progressionService = progressionService;
    }

    /**
     * Centralized check for breaking blocks.
     */
    public boolean canBreakBlock(Player player, Block block) {
        Location loc = block.getLocation();

        // 0. Clan Chest & its upper Tool Cupboard hitbox are ALWAYS invulnerable (even in Creative / OP)
        if (clanService.isClanChest(loc) || clanService.isClanChestTop(loc)) {
            localizationService.sendMessage(player, "chest-break-denied");
            return false;
        }

        if (player.hasPermission("rustcraft.admin.bypass")) {
            if (lockService != null) {
                ContainerLock lock = lockService.getLock(loc);
                if (lock != null) {
                    removeAndDropLock(lock, loc);
                }
            }
            return true;
        }
        if (isProtectedByStructure(player, loc)) {
            localizationService.sendMessage(player, "structure-protected");
            return false;
        }
        Clan clanAtLoc = clanService.getClanAtLocation(loc);

        // Outside any clan territory -> permitted
        if (clanAtLoc == null) {
            if (lockService != null) {
                ContainerLock orphanLock = lockService.getLock(loc);
                if (orphanLock != null) {
                    removeAndDropLock(orphanLock, loc);
                }
            }
            return true;
        }

        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());

        // 2. Friendly clan member
        if (playerClan != null && playerClan.getId().equals(clanAtLoc.getId())) {
            if (lockService != null) {
                ContainerLock lock = lockService.getLock(loc);
                if (lock != null) {
                    if (!lockService.canAccess(player, lock)) {
                        localizationService.sendMessage(player, "lock-access-denied");
                        return false;
                    }
                    removeAndDropLock(lock, loc);
                }
            }
            if (block.getType() == Material.DRAGON_EGG && clanAtLoc.isDragonEggProtected()) {
                clanAtLoc.setDragonEggProtected(false);
                clanService.saveClan(clanAtLoc);
                broadcastDragonEggRemoved(clanAtLoc);
            }
            return true;
        }

        // 3. Enemy player
        // If maintenance expired and no Dragon Egg is active, territory is unprotected
        long now = System.currentTimeMillis();
        if (!clanAtLoc.isProtectionActive(now)) {
            if (lockService != null) {
                ContainerLock expiredLock = lockService.getLock(loc);
                if (expiredLock != null) {
                    removeAndDropLock(expiredLock, loc);
                }
            }
            return true;
        }

        // Offline raid protection check for block breaking
        if (!configService.isOfflineRaidAllowed() && !isAnyClanMemberOnline(clanAtLoc)) {
            localizationService.sendMessage(player, "protection-offline-raid", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        // Dragon Egg prevents breaking blocks (except the egg itself if stolen) while active
        if (clanAtLoc.isDragonEggProtected() && block.getType() != Material.DRAGON_EGG) {
            localizationService.sendMessage(player, "protection-denied", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        // Enemy stealing or breaking Dragon Egg
        if (block.getType() == Material.DRAGON_EGG && clanAtLoc.isDragonEggProtected()) {
            clanAtLoc.setDragonEggProtected(false);
            clanService.saveClan(clanAtLoc);
            broadcastDragonEggRemoved(clanAtLoc);
            return true;
        }

        // Mining in protected enemy territory: slow down mining with fatigue (+ FORTIFIED_WALLS upgrade)
        int amplifier = configService.getSlowDigAmplifier()
                + (progressionService != null ? progressionService.getExtraMiningFatigue(clanAtLoc) : 0);
        if (amplifier > 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 100, Math.min(10, amplifier - 1), false, false, true));
        }

        // Prevent enemies from breaking locked containers directly while protected
        if (lockService != null && lockService.getLock(loc) != null) {
            localizationService.sendMessage(player, "lock-access-denied");
            return false;
        }

        // Prevent breaking the block supporting a locked door directly above
        if (lockService != null) {
            Block above = block.getRelative(org.bukkit.block.BlockFace.UP);
            if (above.getType().name().endsWith("_DOOR") && lockService.getLock(above.getLocation()) != null) {
                localizationService.sendMessage(player, "lock-access-denied");
                return false;
            }
        }

        return true;
    }

    private void removeAndDropLock(ContainerLock lock, Location loc) {
        if (lockService == null || lock == null) return;
        lockService.removeLock(lock);
        if (specialItemService != null && loc != null && loc.getWorld() != null) {
            loc.getWorld().dropItemNaturally(loc.clone().add(0.5, 0.5, 0.5), specialItemService.createClanLock());
        }
    }

    /**
     * Centralized check for placing blocks.
     */
    public boolean canPlaceBlock(Player player, Block block, Material material) {
        Location loc = block.getLocation();
        if (player.hasPermission("rustcraft.admin.bypass")) {
            return true;
        }
        if (isProtectedByStructure(player, loc)) {
            localizationService.sendMessage(player, "structure-protected");
            return false;
        }
        Clan clanAtLoc = clanService.getClanAtLocation(loc);

        if (clanAtLoc == null) {
            return true;
        }

        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());

        // Friendly clan member
        if (playerClan != null && playerClan.getId().equals(clanAtLoc.getId())) {
            // Check dragon egg placement
            if (material == Material.DRAGON_EGG) {
                if (loc.getBlockY() >= configService.getDragonEggMinY()) {
                    clanAtLoc.setDragonEggProtected(true);
                    clanService.saveClan(clanAtLoc);
                    broadcastDragonEggPlaced(clanAtLoc, loc.getBlockY());
                }
            }
            return true;
        }

        // If territory maintenance has expired, enemies can raid freely
        long now = System.currentTimeMillis();
        if (!clanAtLoc.isProtectionActive(now)) {
            return true;
        }

        // Enemy player: ONLY TNT can be placed in protected enemy territory!
        if (material == Material.TNT) {
            if (clanAtLoc.isDragonEggProtected()) {
                localizationService.sendMessage(player, "protection-denied", "{CLAN}", clanAtLoc.getName());
                return false;
            }
            // Check offline protection
            if (!configService.isOfflineRaidAllowed() && !isAnyClanMemberOnline(clanAtLoc)) {
                localizationService.sendMessage(player, "protection-offline-raid", "{CLAN}", clanAtLoc.getName());
                return false;
            }
            return true;
        }

        // Other block placement is denied to enemies
        localizationService.sendMessage(player, "protection-denied", "{CLAN}", clanAtLoc.getName());
        return false;
    }

    /**
     * Custom fuse handling for TNT placed in enemy territory.
     */
    public void onTntPrimed(TNTPrimed tnt) {
        Location loc = tnt.getLocation();
        Clan clanAtLoc = clanService.getClanAtLocation(loc);
        if (clanAtLoc != null) {
            int extraTicks = progressionService != null ? progressionService.getExtraTntFuseTicks(clanAtLoc) : 0;
            tnt.setFuseTicks(configService.getTntFuseTicks() + extraTicks);
        }
    }

    /**
     * Centralized check for interacting with inventories (chests, barrels, etc.).
     */
    public boolean canInteractContainer(Player player, Block block) {
        Location loc = block.getLocation();
        Clan clanAtLoc = clanService.getClanAtLocation(loc);

        if (clanAtLoc == null) {
            return true;
        }

        // Clan barrel/chest (center): ONLY clan members can open
        if (clanService.isClanChest(loc)) {
            Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());
            if (playerClan != null && playerClan.getId().equals(clanAtLoc.getId())) {
                return true;
            }
            localizationService.sendMessage(player, "chest-enemy-denied", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        // Padlocked containers/doors: restricted strictly to authorized clan members (OPEN_LOCKED_CHESTS)
        if (lockService != null) {
            ContainerLock lock = lockService.getLock(loc);
            if (lock != null) {
                if (lockService.canAccess(player, lock)) {
                    return true;
                }
                localizationService.sendMessage(player, "lock-access-denied");
                return false;
            }
        }

        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());
        if (playerClan != null && playerClan.getId().equals(clanAtLoc.getId())) {
            return true;
        }

        // Rust-style rule: UNLOCKED chests/containers in protected territory CAN be opened by enemies!
        // Players must hide them behind walls or secure them with a Padlock (CLAN_LOCK).
        if (configService.isAllowUnlockedChestLooting()) {
            return true;
        }

        // Legacy fallback when allow-unlocked-chest-looting is explicitly set to false
        long now = System.currentTimeMillis();
        if (!clanAtLoc.isProtectionActive(now)) {
            return true;
        }
        if (clanAtLoc.isDragonEggProtected()) {
            localizationService.sendMessage(player, "protection-denied", "{CLAN}", clanAtLoc.getName());
            return false;
        }
        if (!configService.isOfflineRaidAllowed() || isAnyClanMemberOnline(clanAtLoc)) {
            localizationService.sendMessage(player, "chest-enemy-denied", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        return true;
    }

    /**
     * Centralized explosion filter: protects Clan Chest, containers, locked doors, Dragon Egg, and offline bases.
     */
    public void filterExplosion(List<Block> blockList) {
        long now = System.currentTimeMillis();
        Iterator<Block> it = blockList.iterator();
        while (it.hasNext()) {
            Block b = it.next();
            Location loc = b.getLocation();
            if (structureService != null && structureService.isInsideProtectedStructure(loc, 0)) {
                it.remove();
                continue;
            }
            Clan clan = clanService.getClanAtLocation(loc);
            if (clan != null) {
                // Clan Chest & upper Tool Cupboard hitbox NEVER explode
                if (clanService.isClanChest(loc) || clanService.isClanChestTop(loc)) {
                    it.remove();
                    continue;
                }
                // Chests and barrels in territory NEVER explode
                Material type = b.getType();
                if (type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.BARREL
                        || type == Material.SHULKER_BOX || type.name().endsWith("_SHULKER_BOX")) {
                    it.remove();
                    continue;
                }
                // Padlocked doors / trapdoors / gates are protected from casual explosions
                if (lockService != null && lockService.getLock(loc) != null) {
                    it.remove();
                    continue;
                }
                // Dragon egg base protection
                if (clan.isDragonEggProtected() || type == Material.DRAGON_EGG) {
                    it.remove();
                    continue;
                }
                // Respect offline-raid-allowed for explosions too
                if (clan.isProtectionActive(now) && !configService.isOfflineRaidAllowed() && !isAnyClanMemberOnline(clan)) {
                    it.remove();
                }
            }
        }
    }

    /**
     * Piston movement check (validates source blocks, destination blocks, and piston head target).
     */
    public boolean canPistonMove(Block piston, List<Block> affectedBlocks, org.bukkit.block.BlockFace direction) {
        Location pistonLoc = piston.getLocation();
        Clan pistonClan = clanService.getClanAtLocation(pistonLoc);

        Block headTarget = piston.getRelative(direction);
        if (structureService != null && structureService.isInsideProtectedStructure(headTarget.getLocation(), 0)) {
            return false;
        }
        Clan headClan = clanService.getClanAtLocation(headTarget.getLocation());
        if (headClan != null && (pistonClan == null || !pistonClan.getId().equals(headClan.getId()))) {
            return false;
        }

        for (Block b : affectedBlocks) {
            Location bLoc = b.getLocation();
            if (structureService != null && (structureService.isInsideProtectedStructure(bLoc, 0)
                    || structureService.isInsideProtectedStructure(b.getRelative(direction).getLocation(), 0))) {
                return false;
            }
            if (clanService.isClanChest(bLoc) || clanService.isClanChestTop(bLoc) || b.getType() == Material.DRAGON_EGG) {
                return false;
            }
            Clan bClan = clanService.getClanAtLocation(bLoc);
            if (bClan != null && (pistonClan == null || !pistonClan.getId().equals(bClan.getId()))) {
                return false;
            }
            Block dest = b.getRelative(direction);
            Clan destClan = clanService.getClanAtLocation(dest.getLocation());
            if (destClan != null && (pistonClan == null || !pistonClan.getId().equals(destClan.getId()))) {
                return false;
            }
        }
        return true;
    }

    public boolean canPistonMove(Block piston, List<Block> affectedBlocks) {
        return canPistonMove(piston, affectedBlocks, org.bukkit.block.BlockFace.SELF);
    }

    public boolean canModifyAt(Player player, Location loc) {
        if (player == null || loc == null) return true;
        if (isProtectedByStructure(player, loc)) return false;
        if (player.hasPermission("rustcraft.admin.bypass")) return true;
        Clan clan = clanService.getClanAtLocation(loc);
        if (clan == null) return true;
        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());
        if (playerClan != null && playerClan.getId().equals(clan.getId())) return true;
        if (!clan.isProtectionActive(System.currentTimeMillis())) return true;
        return false;
    }

    public boolean isTerritoryProtectedForFireOrMob(Location loc) {
        if (structureService != null && structureService.isInsideProtectedStructure(loc, 0)) {
            return true;
        }
        Clan clan = clanService.getClanAtLocation(loc);
        if (clan == null) return false;
        return clan.isDragonEggProtected() || clan.isProtectionActive(System.currentTimeMillis());
    }

    private boolean isProtectedByStructure(Player player, Location loc) {
        if (structureService == null || loc == null) return false;
        if (player != null && (player.hasPermission("rustcraft.admin.bypass")
                || (player.hasPermission("rustcraft.admin") && player.getGameMode() == org.bukkit.GameMode.CREATIVE))) {
            return false;
        }
        return structureService.isInsideProtectedStructure(loc, 0);
    }

    /**
     * Fluid flow and Dragon Egg teleportation check (BlockFromToEvent).
     */
    public boolean canFluidFlow(Block from, Block to) {
        // Prevent Dragon Egg from teleporting away on right-click inside a territory
        if (from.getType() == Material.DRAGON_EGG) {
            Clan fromClan = clanService.getClanAtLocation(from.getLocation());
            if (fromClan != null) {
                return false;
            }
        }

        if (structureService != null && structureService.isInsideProtectedStructure(to.getLocation(), 0)
                && !structureService.isInsideProtectedStructure(from.getLocation(), 0)) {
            return false;
        }
        Clan toClan = clanService.getClanAtLocation(to.getLocation());
        if (toClan == null) {
            return true;
        }
        Clan fromClan = clanService.getClanAtLocation(from.getLocation());
        return fromClan != null && fromClan.getId().equals(toClan.getId());
    }

    public boolean isAnyClanMemberOnline(Clan clan) {
        for (ClanMember member : clan.getMembers().values()) {
            Player p = Bukkit.getPlayer(member.getUniqueId());
            if (p != null && p.isOnline()) {
                return true;
            }
        }
        return false;
    }

    private void broadcastDragonEggPlaced(Clan clan, int y) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "dragon-egg-placed", "{CLAN}", clan.getName(), "{Y}", String.valueOf(y));
        }
        if (hudService != null) hudService.onDragonEggPlaced(clan);
        if (worldEffectsService != null) worldEffectsService.updateHologram(clan);
        if (clanService.getDynmapHook() != null) clanService.getDynmapHook().updateTerritory(clan);
    }

    private void broadcastDragonEggRemoved(Clan clan) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "dragon-egg-removed", "{CLAN}", clan.getName());
        }
        if (hudService != null) hudService.onDragonEggRemoved(clan);
        if (worldEffectsService != null) worldEffectsService.updateHologram(clan);
        if (clanService.getDynmapHook() != null) clanService.getDynmapHook().updateTerritory(clan);
    }
}
