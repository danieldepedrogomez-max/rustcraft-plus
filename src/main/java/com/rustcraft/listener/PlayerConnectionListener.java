package com.rustcraft.listener;

import com.rustcraft.service.ClanService;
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

    public PlayerConnectionListener(ClanService clanService) {
        this.clanService = clanService;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        clanService.updateMemberActivity(player.getUniqueId(), player.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        clanService.cancelTeleport(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (clanService.isTeleporting(player.getUniqueId())) {
            Location initial = clanService.getTeleportInitialLocation(player.getUniqueId());
            Location current = event.getTo();
            if (initial != null && current != null) {
                if (current.getBlockX() != initial.getBlockX() ||
                    current.getBlockY() != initial.getBlockY() ||
                    current.getBlockZ() != initial.getBlockZ()) {
                    clanService.cancelTeleport(player.getUniqueId());
                }
            }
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
