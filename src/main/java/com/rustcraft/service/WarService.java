package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.WorldEffectsService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.net.InetSocketAddress;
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
    private ClanProgressionService progressionService;
    private HudService hudService;
    private WorldEffectsService worldEffectsService;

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

    public void setProgressionService(ClanProgressionService progressionService) {
        this.progressionService = progressionService;
    }

    public void setHudService(HudService hudService) {
        this.hudService = hudService;
    }

    public void setWorldEffectsService(WorldEffectsService worldEffectsService) {
        this.worldEffectsService = worldEffectsService;
    }

    public void initialize() {
        activeWars.clear();
        clanToActiveWar.clear();

        // Wait for async DB query, then process results on the MAIN server thread
        Map<UUID, ClanWar> loaded = repository.loadAllWars().join();
        if (loaded != null) {
            long now = System.currentTimeMillis();
            for (ClanWar war : loaded.values()) {
                if (war.isActive()) {
                    if (war.isExpired(now)) {
                        // Expired while offline -> resolve safely on main thread
                        resolveWar(war, now);
                    } else {
                        activeWars.put(war.getId(), war);
                        clanToActiveWar.put(war.getAttackerClanId(), war.getId());
                        clanToActiveWar.put(war.getDefenderClanId(), war.getId());
                    }
                }
            }
        }
        logger.info("Loaded " + activeWars.size() + " active clan wars.");

        startTicker();
    }

    private void startTicker() {
        if (warTickerTask != null) {
            warTickerTask.cancel();
        }
        // Checks every 5 seconds (100 ticks) on main thread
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

        if (!attacker.hasPermission(leader.getUniqueId(), ClanPermission.DECLARE_WAR)) {
            localizationService.sendMessage(leader, "no-permission");
            return false;
        }

        Clan defender = clanService.getClanByName(targetClanName);
        if (defender == null) {
            defender = clanService.getClanByTag(targetClanName);
        }

        if (defender == null) {
            localizationService.sendMessage(leader, "war-clan-not-found");
            return false;
        }

        if (attacker.getId().equals(defender.getId())) {
            localizationService.sendMessage(leader, "war-self-error");
            return false;
        }

        // Check if either clan is already in an active war
        if (clanToActiveWar.containsKey(attacker.getId()) || clanToActiveWar.containsKey(defender.getId())) {
            localizationService.sendMessage(leader, "war-already-active");
            return false;
        }

        // Anti-alt check: prevent a player from declaring war against another clan sharing the same IP
        if (sharesIpWithClan(leader, defender)) {
            localizationService.sendMessage(leader, "war-same-ip-denied");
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

        // Global announcement + HUD & world visual refresh
        for (Player p : Bukkit.getOnlinePlayers()) {
            localizationService.sendMessage(p, "war-declared", "{ATTACKER}", attacker.getName(), "{DEFENDER}", defender.getName());
        }
        if (hudService != null) {
            hudService.onWarStarted(attacker, defender, war);
        }
        if (worldEffectsService != null) {
            worldEffectsService.updateHologram(attacker);
            worldEffectsService.updateHologram(defender);
        }
        if (clanService.getDynmapHook() != null) {
            clanService.getDynmapHook().updateTerritory(attacker);
            clanService.getDynmapHook().updateTerritory(defender);
        }

        return true;
    }

    private boolean sharesIpWithClan(Player actor, Clan otherClan) {
        InetSocketAddress actorAddr = actor.getAddress();
        if (actorAddr == null || actorAddr.getAddress() == null) return false;
        String actorIp = actorAddr.getAddress().getHostAddress();

        for (ClanMember member : otherClan.getMembers().values()) {
            Player p = Bukkit.getPlayer(member.getUniqueId());
            if (p != null && p.isOnline()) {
                InetSocketAddress pAddr = p.getAddress();
                if (pAddr != null && pAddr.getAddress() != null && actorIp.equals(pAddr.getAddress().getHostAddress())) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean haveSameIp(Player p1, Player p2) {
        InetSocketAddress a1 = p1.getAddress();
        InetSocketAddress a2 = p2.getAddress();
        if (a1 == null || a2 == null || a1.getAddress() == null || a2.getAddress() == null) {
            return false;
        }
        return a1.getAddress().getHostAddress().equals(a2.getAddress().getHostAddress());
    }

    public void handleKill(Player killer, Player victim) {
        if (killer == null || victim == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        // Anti-alt abuse: reject kills between two accounts on the same IP
        if (haveSameIp(killer, victim)) {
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
                double mult = progressionService != null ? progressionService.getWarBonusMultiplier(killerClan) : 1.0;
                economyService.rewardWarKill(killerClan, mult);
            }
            if (progressionService != null) {
                long killXp = Math.round(15.0 * progressionService.getWarBonusMultiplier(killerClan));
                progressionService.awardXp(killerClan, killXp, "War Kill");
            }

            clanService.broadcastToClan(killerClan, "war-kill-broadcast",
                    "{KILLER}", killer.getName(),
                    "{KILLER_TAG}", killerClan.getTag(),
                    "{VICTIM}", victim.getName(),
                    "{VICTIM_TAG}", victimClan.getTag(),
                    "{ATK_KILLS}", String.valueOf(war.getAttackerKills()),
                    "{DEF_KILLS}", String.valueOf(war.getDefenderKills()));
            clanService.broadcastToClan(victimClan, "war-kill-broadcast",
                    "{KILLER}", killer.getName(),
                    "{KILLER_TAG}", killerClan.getTag(),
                    "{VICTIM}", victim.getName(),
                    "{VICTIM_TAG}", victimClan.getTag(),
                    "{ATK_KILLS}", String.valueOf(war.getAttackerKills()),
                    "{DEF_KILLS}", String.valueOf(war.getDefenderKills()));
            if (hudService != null) {
                hudService.onWarKill(killer, victim, war);
            }
        }
    }

    /**
     * Called when a clan is disbanded so any active war is immediately forfeited and cleaned up.
     */
    public void handleClanDisbanded(Clan disbandedClan) {
        if (disbandedClan == null) return;
        UUID warId = clanToActiveWar.remove(disbandedClan.getId());
        if (warId == null) return;

        ClanWar war = activeWars.remove(warId);
        if (war == null) return;

        war.setActive(false);
        UUID opponentId = war.getAttackerClanId().equals(disbandedClan.getId())
                ? war.getDefenderClanId()
                : war.getAttackerClanId();
        clanToActiveWar.remove(opponentId);
        repository.saveWar(war);

        Clan opponent = clanService.getClanById(opponentId);
        if (opponent != null) {
            opponent.setWarWins(opponent.getWarWins() + 1);
            opponent.addPoints(1);
            if (progressionService != null) {
                long winXp = Math.round(100.0 * progressionService.getWarBonusMultiplier(opponent));
                progressionService.awardXp(opponent, winXp, "War Victory");
            } else {
                opponent.setLevel(opponent.getLevel() + 1);
                updateTerritoryRadius(opponent);
                repository.saveClan(opponent);
            }

            for (Player p : Bukkit.getOnlinePlayers()) {
                localizationService.sendMessage(p, "war-ended",
                        "{CLAN1}", disbandedClan.getName(),
                        "{CLAN2}", opponent.getName(),
                        "{WINNER}", opponent.getName());
            }
            if (hudService != null) {
                hudService.onWarEnded(disbandedClan, opponent, opponent, war);
            }
            if (worldEffectsService != null) {
                worldEffectsService.updateHologram(opponent);
            }
            if (clanService.getDynmapHook() != null) {
                clanService.getDynmapHook().updateTerritory(opponent);
            }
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

            // Progressive XP leveling: 1st win lifts Lv1 -> Lv2 (100 XP), higher levels need increasingly more XP
            winner.setWarWins(winner.getWarWins() + 1);
            winner.addPoints(1);
            loser.setWarLosses(loser.getWarLosses() + 1);

            if (progressionService != null) {
                long winXp = Math.round(100.0 * progressionService.getWarBonusMultiplier(winner));
                progressionService.awardXp(winner, winXp, "War Victory");
                progressionService.penalizeXp(loser, 40L);
            } else {
                winner.setLevel(winner.getLevel() + 1);
                updateTerritoryRadius(winner);
                loser.setLevel(Math.max(1, loser.getLevel() - 1));
                updateTerritoryRadius(loser);
                repository.saveClan(winner);
                repository.saveClan(loser);
            }

            // Announce globally
            for (Player p : Bukkit.getOnlinePlayers()) {
                localizationService.sendMessage(p, "war-ended",
                        "{CLAN1}", attacker.getName(),
                        "{CLAN2}", defender.getName(),
                        "{WINNER}", winner.getName());
            }
            if (hudService != null) {
                hudService.onWarEnded(attacker, defender, winner, war);
            }
        } else {
            // Draw
            for (Player p : Bukkit.getOnlinePlayers()) {
                localizationService.sendMessage(p, "war-ended",
                        "{CLAN1}", attacker.getName(),
                        "{CLAN2}", defender.getName(),
                        "{WINNER}", localizationService.getRaw("war-draw"));
            }
            if (hudService != null) {
                hudService.onWarEnded(attacker, defender, null, war);
            }
        }
        if (worldEffectsService != null) {
            worldEffectsService.updateHologram(attacker);
            worldEffectsService.updateHologram(defender);
        }
        if (clanService.getDynmapHook() != null) {
            clanService.getDynmapHook().updateTerritory(attacker);
            clanService.getDynmapHook().updateTerritory(defender);
        }
    }

    private void updateTerritoryRadius(Clan clan) {
        Territory t = clan.getTerritory();
        if (t != null) {
            int previous = t.getRadius();
            int desired = configService.getRadiusForLevel(clan.getLevel());
            ClanService.RadiusCapResult cap = clanService.capExpansionRadius(clan, desired);
            int applied = cap.allowedRadius();
            t.setRadius(applied);
            clanService.refreshTerritoryIndex(clan);
            repository.saveTerritory(t);
            if (cap.wasCapped() && applied < desired) {
                clanService.broadcastToClan(clan, "territory-expansion-capped",
                        "{RADIUS}", String.valueOf(applied),
                        "{DESIRED}", String.valueOf(desired),
                        "{CLAN}", cap.blockingClanName());
            }
            if (applied > previous) {
                clanService.notifyAbsorbedSmallStructures(clan, previous, applied);
            }
        }
    }

    public ClanWar getActiveWar(UUID clanId) {
        if (clanId == null) return null;
        UUID warId = clanToActiveWar.get(clanId);
        return warId != null ? activeWars.get(warId) : null;
    }

    public Collection<ClanWar> getActiveWars() {
        return Collections.unmodifiableCollection(activeWars.values());
    }
}
