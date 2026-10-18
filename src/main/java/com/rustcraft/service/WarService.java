package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.storage.SqliteClanRepository;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public class WarService {
    private final JavaPlugin plugin;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;
    private final Logger logger;
    private EconomyService economyService;

    private final Map<UUID, ClanWar> activeWars = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> clanToActiveWar = new ConcurrentHashMap<>();
    private BukkitTask warTickerTask;

    public WarService(JavaPlugin plugin, ConfigService configService, LocalizationService localizationService, ClanService clanService, SqliteClanRepository repository) {
        this.plugin = plugin;
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.repository = repository;
        this.logger = plugin.getLogger();
    }

    public void setEconomyService(EconomyService economyService) {
        this.economyService = economyService;
    }

    public void initialize() {
        activeWars.clear();
        clanToActiveWar.clear();

        repository.loadAllWars().thenAccept(loaded -> {
            long now = System.currentTimeMillis();
            for (ClanWar war : loaded.values()) {
                if (war.isActive()) {
                    if (war.isExpired(now)) {
                        // Expired while offline -> resolve immediately
                        resolveWar(war, now);
                    } else {
                        activeWars.put(war.getId(), war);
                        clanToActiveWar.put(war.getAttackerClanId(), war.getId());
                        clanToActiveWar.put(war.getDefenderClanId(), war.getId());
                    }
                }
            }
            logger.info("Loaded " + activeWars.size() + " active clan wars.");
        }).join();

        startTicker();
    }

    private void startTicker() {
        if (warTickerTask != null) {
            warTickerTask.cancel();
        }
        // Checks every 5 seconds (100 ticks)
        warTickerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            for (ClanWar war : new ArrayList<>(activeWars.values())) {
                if (war.isExpired(now)) {
                    resolveWar(war, now);
                }
            }
        }, 100L, 100L);
    }

    public void stop() {
        if (warTickerTask != null) {
            warTickerTask.cancel();
            warTickerTask = null;
        }
    }

    public boolean declareWar(Player leader, String targetClanName) {
        Clan attacker = clanService.getClanByPlayer(leader.getUniqueId());
        if (attacker == null) {
            localizationService.sendMessage(leader, "clan-not-in-clan");
            return false;
        }

        ClanMember leaderMember = attacker.getMember(leader.getUniqueId());
        if (leaderMember == null || leaderMember.getRole() != ClanRole.LEADER) {
            localizationService.sendMessage(leader, "no-permission");
            return false;
        }

        Clan defender = clanService.getClanByName(targetClanName);
        if (defender == null) {
            defender = clanService.getClanByTag(targetClanName);
        }

        if (defender == null) {
            leader.sendMessage(ChatColor.RED + "Clan enemigo no encontrado.");
            return false;
        }

        if (attacker.getId().equals(defender.getId())) {
            leader.sendMessage(ChatColor.RED + "No puedes declarar la guerra a tu propio clan.");
            return false;
        }

        // Check if either clan is already in an active war
        if (clanToActiveWar.containsKey(attacker.getId()) || clanToActiveWar.containsKey(defender.getId())) {
            localizationService.sendMessage(leader, "war-already-active");
            return false;
        }

        // Member count fairness check
        int maxDiff = configService.getWarMinMembersDifference();
        int memberDiff = Math.abs(attacker.getMemberCount() - defender.getMemberCount());
        if (memberDiff > maxDiff) {
            localizationService.sendMessage(leader, "war-invalid-difference", "{DIFF}", String.valueOf(maxDiff));
            return false;
        }

        UUID warId = UUID.randomUUID();
        long now = System.currentTimeMillis();
        long durationMillis = configService.getWarDurationSeconds() * 1000L;

        ClanWar war = new ClanWar(warId, attacker.getId(), defender.getId(), now, durationMillis);
        activeWars.put(warId, war);
        clanToActiveWar.put(attacker.getId(), warId);
        clanToActiveWar.put(defender.getId(), warId);

        repository.saveWar(war);

        // Global announcement
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "war-declared", "{ATTACKER}", attacker.getName(), "{DEFENDER}", defender.getName());
        }

        return true;
    }

    public void handleKill(Player killer, Player victim) {
        if (killer == null || victim == null || killer.equals(victim)) {
            return;
        }

        Clan killerClan = clanService.getClanByPlayer(killer.getUniqueId());
        Clan victimClan = clanService.getClanByPlayer(victim.getUniqueId());

        if (killerClan == null || victimClan == null) {
            return;
        }

        if (killerClan.getId().equals(victimClan.getId())) {
            return; // Friendly fire
        }

        UUID warId = clanToActiveWar.get(killerClan.getId());
        if (warId == null) {
            return;
        }

        ClanWar war = activeWars.get(warId);
        if (war == null || !war.involvesClan(victimClan.getId())) {
            return;
        }

        long now = System.currentTimeMillis();
        long cooldownMillis = configService.getWarKillCooldownSeconds() * 1000L;

        boolean registered = war.registerKill(killerClan.getId(), killer.getUniqueId(), victimClan.getId(), victim.getUniqueId(), now, cooldownMillis);
        if (registered) {
            killerClan.addKill();
            repository.saveClan(killerClan);
            repository.saveWar(war);

            if (economyService != null) {
                economyService.claimBounty(killer, victim);
            }

            String scoreMsg = ChatColor.RED + "[Guerra] " + ChatColor.YELLOW + killer.getName() + " (" + killerClan.getTag() + ") " +
                    ChatColor.GRAY + "asesinó a " + ChatColor.YELLOW + victim.getName() + " (" + victimClan.getTag() + ")! " +
                    ChatColor.GOLD + "[" + war.getAttackerKills() + " vs " + war.getDefenderKills() + "]";

            clanService.broadcastToClan(killerClan, scoreMsg);
            clanService.broadcastToClan(victimClan, scoreMsg);
        }
    }

    public void resolveWar(ClanWar war, long now) {
        war.setActive(false);
        activeWars.remove(war.getId());
        clanToActiveWar.remove(war.getAttackerClanId());
        clanToActiveWar.remove(war.getDefenderClanId());

        repository.saveWar(war);

        Clan attacker = clanService.getClanById(war.getAttackerClanId());
        Clan defender = clanService.getClanById(war.getDefenderClanId());

        if (attacker == null || defender == null) {
            return;
        }

        UUID winnerId = war.determineWinnerClanId();
        if (winnerId != null) {
            Clan winner = winnerId.equals(attacker.getId()) ? attacker : defender;
            Clan loser = winnerId.equals(attacker.getId()) ? defender : attacker;

            // Plunder war treasury
            if (economyService != null) {
                economyService.transferWarPlunder(winner, loser);
            }

            // Winner levels up
            winner.setWarWins(winner.getWarWins() + 1);
            winner.setLevel(winner.getLevel() + 1);
            updateTerritoryRadius(winner);

            // Loser levels down (min Level 1)
            loser.setWarLosses(loser.getWarLosses() + 1);
            loser.setLevel(Math.max(1, loser.getLevel() - 1));
            updateTerritoryRadius(loser);

            repository.saveClan(winner);
            repository.saveClan(loser);

            // Announce globally
            for (Player p : Bukkit.getOnlinePlayers()) {
                localizationService.sendMessage(p, "war-ended",
                        "{CLAN1}", attacker.getName(),
                        "{CLAN2}", defender.getName(),
                        "{WINNER}", winner.getName());
            }
        } else {
            // Draw
            for (Player p : Bukkit.getOnlinePlayers()) {
                localizationService.sendMessage(p, "war-ended",
                        "{CLAN1}", attacker.getName(),
                        "{CLAN2}", defender.getName(),
                        "{WINNER}", "Empate");
            }
        }
    }

    private void updateTerritoryRadius(Clan clan) {
        Territory t = clan.getTerritory();
        if (t != null) {
            int newRadius = configService.getRadiusForLevel(clan.getLevel());
            t.setRadius(newRadius);
            repository.saveTerritory(t);
        }
    }

    public ClanWar getActiveWar(UUID clanId) {
        UUID warId = clanToActiveWar.get(clanId);
        return warId != null ? activeWars.get(warId) : null;
    }

    public Collection<ClanWar> getActiveWars() {
        return Collections.unmodifiableCollection(activeWars.values());
    }
}
