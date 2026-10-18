package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.Territory;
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

    public ProtectionService(ClanService clanService, ConfigService configService, LocalizationService localizationService) {
        this.clanService = clanService;
        this.configService = configService;
        this.localizationService = localizationService;
    }

    /**
     * Centralized check for breaking blocks.
     */
    public boolean canBreakBlock(Player player, Block block) {
        Location loc = block.getLocation();
        Clan clanAtLoc = clanService.getClanAtLocation(loc);

        // Outside any clan territory -> permitted
        if (clanAtLoc == null) {
            return true;
        }

        // 1. Clan Chest is completely invulnerable
        if (clanService.isClanChest(loc)) {
            localizationService.sendMessage(player, "chest-break-denied");
            return false;
        }

        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());

        // 2. Friendly clan member
        if (playerClan != null && playerClan.getId().equals(clanAtLoc.getId())) {
            // Dragon egg removal by friendly clan
            if (block.getType() == Material.DRAGON_EGG && clanAtLoc.isDragonEggProtected()) {
                clanAtLoc.setDragonEggProtected(false);
                broadcastDragonEggRemoved(clanAtLoc);
            }
            return true;
        }

        // 3. Enemy player
        // Dragon Egg prevents breaking blocks while active
        if (clanAtLoc.isDragonEggProtected() && block.getType() != Material.DRAGON_EGG) {
            localizationService.sendMessage(player, "protection-denied", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        // Enemy stealing or breaking Dragon Egg
        if (block.getType() == Material.DRAGON_EGG) {
            clanAtLoc.setDragonEggProtected(false);
            broadcastDragonEggRemoved(clanAtLoc);
            return true;
        }

        // Mining in enemy territory: slow down mining with fatigue (configurable)
        int amplifier = configService.getSlowDigAmplifier();
        if (amplifier > 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 60, amplifier - 1, false, false, false));
        }

        return true;
    }

    /**
     * Centralized check for placing blocks.
     */
    public boolean canPlaceBlock(Player player, Block block, Material material) {
        Location loc = block.getLocation();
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
                    broadcastDragonEggPlaced(clanAtLoc, loc.getBlockY());
                }
            }
            return true;
        }

        // Enemy player: ONLY TNT can be placed in enemy territory!
        if (material == Material.TNT) {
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
            tnt.setFuseTicks(configService.getTntFuseTicks());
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

        // Clan chest: only clan members can open
        if (clanService.isClanChest(loc)) {
            Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());
            if (playerClan != null && playerClan.getId().equals(clanAtLoc.getId())) {
                return true;
            }
            localizationService.sendMessage(player, "chest-enemy-denied", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());
        if (playerClan != null && playerClan.getId().equals(clanAtLoc.getId())) {
            return true;
        }

        // Enemy player interacting with chests:
        // Indefinite dragon egg protection locks all chests
        if (clanAtLoc.isDragonEggProtected()) {
            localizationService.sendMessage(player, "protection-denied", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        // Offline protection check: must have >= 1 member online
        if (!configService.isOfflineRaidAllowed() && !isAnyClanMemberOnline(clanAtLoc)) {
            localizationService.sendMessage(player, "protection-offline-raid", "{CLAN}", clanAtLoc.getName());
            return false;
        }

        // Online raid allowed
        return true;
    }

    /**
     * Centralized explosion filter: protects Clan Chest and containers.
     */
    public void filterExplosion(List<Block> blockList) {
        Iterator<Block> it = blockList.iterator();
        while (it.hasNext()) {
            Block b = it.next();
            Location loc = b.getLocation();
            Clan clan = clanService.getClanAtLocation(loc);
            if (clan != null) {
                // Clan Chest NEVER explodes
                if (clanService.isClanChest(loc)) {
                    it.remove();
                    continue;
                }
                // Chests in protected territory don't explode
                if (b.getType() == Material.CHEST || b.getType() == Material.TRAPPED_CHEST || b.getType() == Material.BARREL) {
                    it.remove();
                    continue;
                }
                // Dragon egg base protection
                if (clan.isDragonEggProtected() || b.getType() == Material.DRAGON_EGG) {
                    it.remove();
                }
            }
        }
    }

    /**
     * Piston movement check.
     */
    public boolean canPistonMove(Block piston, List<Block> affectedBlocks) {
        Location pistonLoc = piston.getLocation();
        Clan pistonClan = clanService.getClanAtLocation(pistonLoc);

        for (Block b : affectedBlocks) {
            Location bLoc = b.getLocation();
            if (clanService.isClanChest(bLoc)) {
                return false; // Clan Chest cannot be moved by pistons
            }
            Clan bClan = clanService.getClanAtLocation(bLoc);
            if (bClan != null && (pistonClan == null || !pistonClan.getId().equals(bClan.getId()))) {
                return false; // Cannot push into or manipulate enemy clan territory
            }
        }
        return true;
    }

    /**
     * Fluid flow check.
     */
    public boolean canFluidFlow(Block from, Block to) {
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
    }

    private void broadcastDragonEggRemoved(Clan clan) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "dragon-egg-removed", "{CLAN}", clan.getName());
        }
    }
}
