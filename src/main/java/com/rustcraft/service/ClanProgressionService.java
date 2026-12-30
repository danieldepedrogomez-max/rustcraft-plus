package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ClanUpgradeType;
import com.rustcraft.domain.model.Territory;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.WorldEffectsService;
import org.bukkit.entity.Player;

/**
 * Manages progressive clan XP leveling, Clan Points, and the Clan Upgrade Skill Tree.
 */
public class ClanProgressionService {
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private final ClanService clanService;
    private final SqliteClanRepository repository;

    private HudService hudService;
    private WorldEffectsService worldEffectsService;

    public ClanProgressionService(ConfigService configService, LocalizationService localizationService,
                                  ClanService clanService, SqliteClanRepository repository) {
        this.configService = configService;
        this.localizationService = localizationService;
        this.clanService = clanService;
        this.repository = repository;
    }

    public void setHudService(HudService hudService) { this.hudService = hudService; }
    public void setWorldEffectsService(WorldEffectsService worldEffectsService) { this.worldEffectsService = worldEffectsService; }

    /**
     * Awards XP to a clan, handles progressive level-ups (granting Clan Points and expanding territory),
     * and persists changes asynchronously.
     */
    public void awardXp(Clan clan, long rawXp, String sourceReason) {
        if (clan == null || rawXp <= 0) return;
        int oldLevel = clan.getLevel();
        // Sync floor XP if pre-0.9.0 clan already had level > 1 with 0 XP
        long minXpForOld = ClanLevelCurve.xpRequiredForLevel(oldLevel);
        if (clan.getXp() < minXpForOld) {
            clan.setXp(minXpForOld);
        }

        long newXp = clan.addXp(rawXp);
        int newLevel = ClanLevelCurve.levelForXp(newXp);

        if (newLevel > oldLevel) {
            int gainedPoints = 0;
            for (int lvl = oldLevel + 1; lvl <= newLevel; lvl++) {
                gainedPoints += ClanLevelCurve.pointsRewardForLevel(lvl);
            }
            clan.setLevel(newLevel);
            clan.addPoints(gainedPoints);
            int newRadius = recalculateTerritoryRadius(clan);

            clanService.broadcastToClan(clan, "progression-level-up",
                    "{LEVEL}", String.valueOf(newLevel),
                    "{POINTS}", String.valueOf(gainedPoints),
                    "{RADIUS}", String.valueOf(newRadius));
            if (hudService != null) {
                hudService.onClanLevelUp(clan, newLevel, newRadius);
            }
            if (worldEffectsService != null) {
                worldEffectsService.updateHologram(clan);
            }
            if (clanService.getDynmapHook() != null) {
                clanService.getDynmapHook().updateTerritory(clan);
            }
        } else if (sourceReason != null && !sourceReason.isBlank()) {
            long nextReq = ClanLevelCurve.xpRequiredForLevel(Math.min(ClanLevelCurve.MAX_LEVEL, newLevel + 1));
            clanService.broadcastToClan(clan, "progression-xp-gained",
                    "{XP}", String.valueOf(rawXp),
                    "{REASON}", sourceReason,
                    "{TOTAL}", String.valueOf(newXp),
                    "{NEXT}", String.valueOf(nextReq));
        }

        repository.saveClan(clan);
    }

    /**
     * Deducts XP (e.g., on war defeat). If XP falls below current level threshold, levels down cleanly (min 1).
     */
    public void penalizeXp(Clan clan, long xpLoss) {
        if (clan == null || xpLoss <= 0) return;
        int oldLevel = clan.getLevel();
        long minXpForOld = ClanLevelCurve.xpRequiredForLevel(oldLevel);
        if (clan.getXp() < minXpForOld) {
            clan.setXp(minXpForOld);
        }

        long remaining = Math.max(0L, clan.getXp() - xpLoss);
        clan.setXp(remaining);
        int newLevel = Math.max(1, ClanLevelCurve.levelForXp(remaining));
        if (newLevel != oldLevel) {
            clan.setLevel(newLevel);
            recalculateTerritoryRadius(clan);
            if (worldEffectsService != null) worldEffectsService.updateHologram(clan);
            if (clanService.getDynmapHook() != null) clanService.getDynmapHook().updateTerritory(clan);
        }
        repository.saveClan(clan);
    }

    public boolean unlockUpgrade(Player actor, Clan clan, ClanUpgradeType type) {
        if (actor == null || clan == null || type == null) return false;
        if (!clan.hasPermission(actor.getUniqueId(), ClanPermission.MANAGE_UPGRADES)) {
            localizationService.sendMessage(actor, "no-permission");
            return false;
        }

        int currentLevel = clan.getUpgradeLevel(type);
        if (currentLevel >= type.getMaxLevel()) {
            localizationService.sendMessage(actor, "upgrade-maxed");
            return false;
        }

        if (type.getPrerequisite() != null) {
            int prereqLvl = clan.getUpgradeLevel(type.getPrerequisite());
            if (prereqLvl < type.getPrerequisiteLevel()) {
                localizationService.sendMessage(actor, "upgrade-prereq-missing",
                        "{PREREQ}", type.getPrerequisite().getName(isSpanish()),
                        "{LEVEL}", String.valueOf(type.getPrerequisiteLevel()));
                return false;
            }
        }

        int cost = type.getCostForNextLevel(currentLevel);
        if (cost < 0 || !clan.spendPoints(cost)) {
            localizationService.sendMessage(actor, "upgrade-not-enough-points",
                    "{COST}", String.valueOf(Math.max(0, cost)),
                    "{POINTS}", String.valueOf(clan.getPoints()));
            return false;
        }

        int nextLevel = currentLevel + 1;
        clan.setUpgradeLevel(type, nextLevel);
        repository.saveClan(clan);
        repository.saveUpgrade(clan.getId(), type, nextLevel);

        if (type == ClanUpgradeType.TERRITORY_EXPANSION) {
            recalculateTerritoryRadius(clan);
            if (clanService.getDynmapHook() != null) clanService.getDynmapHook().updateTerritory(clan);
        }

        clanService.broadcastToClan(clan, "upgrade-unlocked",
                "{UPGRADE}", type.getName(isSpanish()),
                "{LEVEL}", String.valueOf(nextLevel),
                "{PLAYER}", actor.getName());
        if (hudService != null) {
            hudService.playSound(actor, "level-up");
        }
        return true;
    }

    public int getEffectiveRadius(Clan clan) {
        if (clan == null) return configService.getRadiusForLevel(1);
        int base = configService.getRadiusForLevel(clan.getLevel());
        int bonus = ClanUpgradeType.TERRITORY_EXPANSION.bonusRadius(clan.getUpgradeLevel(ClanUpgradeType.TERRITORY_EXPANSION));
        return base + bonus;
    }

    public int recalculateTerritoryRadius(Clan clan) {
        int desired = getEffectiveRadius(clan);
        Territory t = clan.getTerritory();
        if (t == null) {
            return desired;
        }
        int previous = t.getRadius();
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
        if (applied != previous && worldEffectsService != null) {
            worldEffectsService.updateHologram(clan);
        }
        return applied;
    }

    public int getEffectiveMaxMembers(Clan clan) {
        int base = configService.getMaxMembers();
        if (clan == null) return base;
        return base + ClanUpgradeType.CLAN_CAPACITY.extraMembers(clan.getUpgradeLevel(ClanUpgradeType.CLAN_CAPACITY));
    }

    public int getEffectiveTpWarmupSeconds(Clan clan) {
        int base = configService.getTpWarmupSeconds();
        if (clan == null) return base;
        int reduction = ClanUpgradeType.FAST_TELEPORT.tpReductionSeconds(clan.getUpgradeLevel(ClanUpgradeType.FAST_TELEPORT));
        return Math.max(1, base - reduction);
    }

    public double getUpkeepDiscount(Clan clan) {
        if (clan == null) return 0.0;
        return ClanUpgradeType.UPKEEP_EFFICIENCY.upkeepDiscount(clan.getUpgradeLevel(ClanUpgradeType.UPKEEP_EFFICIENCY));
    }

    public double getTaxDiscount(Clan clan) {
        if (clan == null) return 0.0;
        return ClanUpgradeType.TAX_BREAK.taxDiscount(clan.getUpgradeLevel(ClanUpgradeType.TAX_BREAK));
    }

    public int getExtraTntFuseTicks(Clan clan) {
        if (clan == null) return 0;
        return ClanUpgradeType.FORTIFIED_WALLS.extraTntFuseTicks(clan.getUpgradeLevel(ClanUpgradeType.FORTIFIED_WALLS));
    }

    public int getExtraMiningFatigue(Clan clan) {
        if (clan == null) return 0;
        return ClanUpgradeType.FORTIFIED_WALLS.extraMiningFatigue(clan.getUpgradeLevel(ClanUpgradeType.FORTIFIED_WALLS));
    }

    public double getWarBonusMultiplier(Clan clan) {
        if (clan == null) return 1.0;
        return ClanUpgradeType.WAR_VETERANS.warBonusMultiplier(clan.getUpgradeLevel(ClanUpgradeType.WAR_VETERANS));
    }

    private boolean isSpanish() {
        return configService.getLanguage().toLowerCase().startsWith("es");
    }
}
