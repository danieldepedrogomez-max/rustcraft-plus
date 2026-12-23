package com.rustcraft.hook;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.Theme;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;

public class RustCraftExpansion extends PlaceholderExpansion {
    private final RustCraftPlugin plugin;

    public RustCraftExpansion(RustCraftPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rustcraft";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Daniel";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }

        Clan clan = plugin.getClanService().getClanByPlayer(player.getUniqueId());
        boolean es = plugin.getConfigService().getLanguage().toLowerCase(Locale.ROOT).startsWith("es");

        return switch (params.toLowerCase(Locale.ROOT)) {
            case "clan" -> clan != null ? clan.getName() : (es ? "Sin Clan" : "No Clan");
            case "clan_tag" -> clan != null ? clan.getTag() : "";
            case "clan_level", "level" -> clan != null ? String.valueOf(clan.getLevel()) : "0";
            case "clan_xp", "xp" -> clan != null ? String.valueOf(clan.getXp()) : "0";
            case "clan_next_xp" -> clan != null
                    ? String.valueOf(ClanLevelCurve.xpRequiredForLevel(Math.min(ClanLevelCurve.MAX_LEVEL, clan.getLevel() + 1)))
                    : "0";
            case "clan_points", "points" -> clan != null ? String.valueOf(clan.getPoints()) : "0";
            case "clan_kills", "kills" -> clan != null ? String.valueOf(clan.getKills()) : "0";
            case "clan_wins", "wins" -> clan != null ? String.valueOf(clan.getWarWins()) : "0";
            case "clan_role" -> {
                if (clan == null) yield es ? "Ninguno" : "None";
                ClanMember member = clan.getMember(player.getUniqueId());
                yield member != null ? clan.getMemberRoleDisplayName(member) : (es ? "Ninguno" : "None");
            }
            case "clan_upkeep_cycles" -> {
                if (clan == null || plugin.getResupplyService() == null) yield "0";
                if (clan.isDragonEggProtected()) yield "∞";
                yield String.valueOf(plugin.getResupplyService().getNeedsReport(clan).fullCyclesCovered());
            }
            case "clan_base_blocks" -> {
                if (clan == null || plugin.getResupplyService() == null) yield "0";
                yield String.valueOf(plugin.getResupplyService().getOrScanFootprint(clan, false).totalBuildingBlocks());
            }
            case "clan_balance" -> clan != null ? plugin.getLocalizationService().formatMoney(clan.getBalance()) : "$0.00";
            case "clan_value" -> clan != null ? plugin.getLocalizationService().formatMoney(clan.getCachedTerritoryValue()) : "$0.00";
            case "clan_color" -> clan != null ? Theme.clanColorHex(clan.getTag()) : Theme.metal();
            case "clan_online" -> {
                if (clan == null) yield "0";
                long online = clan.getMembers().values().stream()
                        .filter(m -> {
                            Player p = Bukkit.getPlayer(m.getUniqueId());
                            return p != null && p.isOnline();
                        }).count();
                yield String.valueOf(online);
            }
            case "war_status" -> {
                if (clan == null) yield es ? "En Paz" : "At Peace";
                ClanWar war = plugin.getWarService().getActiveWar(clan.getId());
                if (war == null) yield es ? "En Paz" : "At Peace";
                UUID enemyId = war.getAttackerClanId().equals(clan.getId()) ? war.getDefenderClanId() : war.getAttackerClanId();
                Clan enemy = plugin.getClanService().getClanById(enemyId);
                yield (es ? "En Guerra (" : "At War (") + (enemy != null ? enemy.getName() : "Enemy") + ")";
            }
            case "war_time_left" -> {
                if (clan == null) yield "0s";
                ClanWar war = plugin.getWarService().getActiveWar(clan.getId());
                yield war != null ? ResupplyService.formatRemainingTime(war.getRemainingMillis(System.currentTimeMillis())) : "0s";
            }
            case "war_score" -> {
                if (clan == null) yield "0 - 0";
                ClanWar war = plugin.getWarService().getActiveWar(clan.getId());
                if (war == null) yield "0 - 0";
                yield war.getAttackerKills() + " - " + war.getDefenderKills();
            }
            case "territory_here" -> {
                Player online = player.getPlayer();
                if (online == null) yield es ? "Tierra salvaje" : "Wilderness";
                Clan atLoc = plugin.getClanService().getClanAtLocation(online.getLocation());
                yield atLoc != null ? "[" + atLoc.getTag() + "] " + atLoc.getName() : (es ? "Tierra salvaje" : "Wilderness");
            }
            case "upkeep_time_left" -> {
                if (clan == null) yield "—";
                if (clan.isDragonEggProtected()) yield "∞";
                long rem = clan.getResupplyExpiresAt() - System.currentTimeMillis();
                yield rem > 0 ? ResupplyService.formatRemainingTime(rem) : (es ? "Vencido" : "Expired");
            }
            case "upkeep_bar" -> {
                if (clan == null) yield Bars.plainBar(0.0, 10);
                if (clan.isDragonEggProtected()) yield Bars.plainBar(1.0, 10);
                long cycle = plugin.getConfigService().getResupplyCycleSeconds() * 1000L;
                long rem = Math.max(0L, clan.getResupplyExpiresAt() - System.currentTimeMillis());
                double ratio = cycle > 0 ? Math.min(1.0, (double) rem / cycle) : 0.0;
                yield Bars.plainBar(ratio, 10);
            }
            default -> null;
        };
    }
}
