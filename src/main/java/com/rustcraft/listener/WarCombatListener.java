package com.rustcraft.listener;

import com.rustcraft.service.EconomyService;
import com.rustcraft.service.WarService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class WarCombatListener implements Listener {
    private final WarService warService;
    private final EconomyService economyService;

    public WarCombatListener(WarService warService, EconomyService economyService) {
        this.warService = warService;
        this.economyService = economyService;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer != null) {
            warService.handleKill(killer, victim);
            if (economyService != null) {
                economyService.claimBounty(killer, victim);
            }
        }
    }
}
