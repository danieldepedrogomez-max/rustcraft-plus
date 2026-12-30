package com.rustcraft.listener;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.service.AirdropService;
import com.rustcraft.service.ClanManagementService;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.StructureService;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.WorldEffectsService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerConnectionListener implements Listener {
    private final ClanService clanService;
    private final HudService hudService;
    private final WorldEffectsService worldEffectsService;
    private final StructureService structureService;
    private final ClanManagementService managementService;
    private AirdropService airdropService;

    public PlayerConnectionListener(ClanService clanService, HudService hudService,
                                    WorldEffectsService worldEffectsService, StructureService structureService,
                                    ClanManagementService managementService) {
        this.clanService = clanService;
        this.hudService = hudService;
        this.worldEffectsService = worldEffectsService;
        this.structureService = structureService;
        this.managementService = managementService;
    }

    public void setAirdropService(AirdropService airdropService) {
        this.airdropService = airdropService;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        clanService.updateMemberActivity(player.getUniqueId(), player.getName());
        if (hudService != null) {
            hudService.refreshWarBossBars();
        }
        if (airdropService != null) {
            airdropService.syncBossBarsForPlayer(player);
        }
        if (managementService != null) {
            Clan clan = clanService.getClanByPlayer(player.getUniqueId());
            if (clan != null) {
                managementService.showLoginAnnouncements(player, clan);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        clanService.updateMemberActivity(player.getUniqueId(), player.getName());
        clanService.cancelTeleport(player.getUniqueId());
        if (hudService != null) {
            hudService.onPlayerQuit(player);
        }
        if (worldEffectsService != null) {
            worldEffectsService.cancelBorder(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;

        // Only evaluate when the player actually crosses a block boundary (ignores head rotation)
        boolean blockChanged = from.getBlockX() != to.getBlockX()
                || from.getBlockY() != to.getBlockY()
                || from.getBlockZ() != to.getBlockZ()
                || !from.getWorld().equals(to.getWorld());
        if (!blockChanged) {
            return;
        }

        Player player = event.getPlayer();

        // 1. Teleport warmup cancellation on movement
        if (clanService.isTeleporting(player.getUniqueId())) {
            Location initial = clanService.getTeleportInitialLocation(player.getUniqueId());
            if (initial != null && (to.getBlockX() != initial.getBlockX()
                    || to.getBlockY() != initial.getBlockY()
                    || to.getBlockZ() != initial.getBlockZ())) {
                clanService.cancelTeleport(player.getUniqueId());
            }
        }

        // 2. O(1) Territory enter/exit ActionBar (only when X/Z or world changed)
        boolean horizontalChanged = from.getBlockX() != to.getBlockX()
                || from.getBlockZ() != to.getBlockZ()
                || !from.getWorld().equals(to.getWorld());
        if (horizontalChanged && hudService != null) {
            hudService.handleTerritoryMove(player, to);
        }

        // 3. Structure discovery ActionBar (only when chunk changed)
        boolean chunkChanged = (from.getBlockX() >> 4) != (to.getBlockX() >> 4)
                || (from.getBlockZ() >> 4) != (to.getBlockZ() >> 4)
                || !from.getWorld().equals(to.getWorld());
        if (chunkChanged && structureService != null) {
            structureService.checkStructureDiscovery(player, to);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            if (clanService.isTeleporting(player.getUniqueId())) {
                clanService.cancelTeleport(player.getUniqueId());
            }
        }
    }
}
