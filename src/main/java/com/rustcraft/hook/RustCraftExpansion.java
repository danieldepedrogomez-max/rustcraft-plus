package com.rustcraft.hook;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanWar;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.Theme;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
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
        String key = params.toLowerCase(Locale.ROOT);
        if (key.startsWith("top_clan_")) {
            return resolveTopClan(key.substring("top_clan_".length()));
        }

        if (player == null) {
            return "";
        }

        Clan clan = plugin.getClanService().getClanByPlayer(player.getUniqueId());
        boolean es = plugin.getConfigService().getLanguage().toLowerCase(Locale.ROOT).startsWith("es");

        return switch (key) {
            case "top_badge" -> resolveTopBadge(player, false);
            case "top_badge_mini" -> resolveTopBadge(player, true);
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
                yield String.valueOf(plugin.getResupplyService().getCachedFullCycles(clan.getId()));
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
                if (online == null) yield "Neutral";
                Clan atLoc = plugin.getClanService().getClanAtLocation(online.getLocation());
                yield atLoc != null ? "[" + atLoc.getTag() + "] " + atLoc.getName() : "Neutral";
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

    /**
     * Resolves global Top Clans placeholders:
     * {@code %rustcraft_top_clan_<rank>_<field>%} where rank is 1-based and field is
     * {@code name|tag|display|level|xp|wins|kills|members|line}.
     */
    private String resolveTopClan(String suffix) {
        int sep = suffix.indexOf('_');
        if (sep <= 0 || sep >= suffix.length() - 1) return "";
        int rank;
        try {
            rank = Integer.parseInt(suffix.substring(0, sep));
        } catch (NumberFormatException e) {
            return "";
        }
        if (rank < 1 || rank > 50) return "";
        String field = suffix.substring(sep + 1);

        List<Clan> sorted = sortedClans(plugin.getClanService());

        if (rank > sorted.size()) {
            return switch (field) {
                case "name", "display", "line" -> "&8---";
                case "tag" -> "";
                case "level", "xp", "wins", "kills", "members" -> "0";
                default -> "";
            };
        }

        Clan c = sorted.get(rank - 1);
        return switch (field) {
            case "name" -> c.getName();
            case "tag" -> c.getTag();
            case "display" -> "[" + c.getTag() + "] " + c.getName();
            case "level" -> String.valueOf(c.getLevel());
            case "xp" -> String.valueOf(c.getXp());
            case "wins" -> String.valueOf(c.getWarWins());
            case "kills" -> String.valueOf(c.getKills());
            case "members" -> String.valueOf(c.getMembers().size());
            case "line" -> "&f[" + c.getTag() + "] " + c.getName() + " &8- &bNv." + c.getLevel() + " &8(&e" + c.getWarWins() + "W&8)";
            default -> "";
        };
    }

    /** Returns true if a player should be excluded from all Top leaderboards (e.g. owner F3RNAL or currently banned). */
    public static boolean isExcludedFromTop(OfflinePlayer player) {
        if (player == null) return true;
        String name = player.getName();
        if (name != null && name.equalsIgnoreCase("F3RNAL")) return true;
        return player.isBanned();
    }

    /** Returns clans sorted consistently for Top 5 leaderboards and the Top 1 upkeep discount, skipping excluded leaders. */
    public static List<Clan> sortedClans(ClanService clanService) {
        return clanService.getAllClans().stream()
                .filter(c -> {
                    ClanMember leader = c.getLeader().orElse(null);
                    if (leader == null) return true;
                    return !isExcludedFromTop(Bukkit.getOfflinePlayer(leader.getUniqueId()));
                })
                .sorted(Comparator
                        .comparingInt(Clan::getLevel).reversed()
                        .thenComparingLong(Clan::getXp).reversed()
                        .thenComparingInt(Clan::getWarWins).reversed()
                        .thenComparingInt(Clan::getKills).reversed()
                        .thenComparing(Clan::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Returns the 1-based global rank of a clan, or {@code 0} if not found. */
    public static int getClanRank(ClanService clanService, UUID clanId) {
        if (clanService == null || clanId == null) return 0;
        List<Clan> sorted = sortedClans(clanService);
        for (int i = 0; i < sorted.size(); i++) {
            if (sorted.get(i).getId().equals(clanId)) return i + 1;
        }
        return 0;
    }

    /**
     * Resolves a player's best Top 1-5 suffix across PvP Kills, Clanes, and Chatarra ($).
     * Shows medal color for "TOP X" plus a category symbol in the category's color.
     */
    private String resolveTopBadge(OfflinePlayer player, boolean miniMessage) {
        if (isExcludedFromTop(player)) {
            return "";
        }
        int bestRank = Integer.MAX_VALUE;
        String bestSymbol = null;
        String bestSymbolColor = null;

        // 1. PvP Kills (only if player has > 0 kills)
        int pvpKills = parsePositiveInt(PlaceholderAPI.setPlaceholders(player, "%statistic_player_kills%"));
        if (pvpKills > 0) {
            int pvpRank = parseTopRank(PlaceholderAPI.setPlaceholders(player, "%ajlb_position_statistic_player_kills_alltime%"));
            if (pvpRank >= 1 && pvpRank <= 5 && pvpRank < bestRank) {
                bestRank = pvpRank;
                bestSymbol = "⚔";
                bestSymbolColor = "#EF4444";
            }
        }

        // 2. Top Clanes (player's clan rank)
        Clan clan = plugin.getClanService().getClanByPlayer(player.getUniqueId());
        if (clan != null) {
            int clanRank = getClanRank(plugin.getClanService(), clan.getId());
            if (clanRank >= 1 && clanRank <= 5 && clanRank < bestRank) {
                bestRank = clanRank;
                bestSymbol = "⚑";
                bestSymbolColor = "#06B6D4";
            }
        }

        // 3. Top Chatarra / Balance (only if player has > 0 balance)
        double balance = parseDouble(PlaceholderAPI.setPlaceholders(player, "%vault_eco_balance_fixed%"));
        if (balance > 0.0) {
            int moneyRank = parseTopRank(PlaceholderAPI.setPlaceholders(player, "%ajlb_position_vault_eco_balance_fixed_alltime%"));
            if (moneyRank >= 1 && moneyRank <= 5 && moneyRank < bestRank) {
                bestRank = moneyRank;
                bestSymbol = "$";
                bestSymbolColor = "#F59E0B";
            }
        }

        if (bestRank == Integer.MAX_VALUE || bestSymbol == null) {
            return "";
        }

        String medalHex = switch (bestRank) {
            case 1 -> "#F59E0B"; // Oro
            case 2 -> "#CBD5E1"; // Plata
            case 3 -> "#CD7F32"; // Bronce
            default -> "#94A3B8"; // Top 4-5
        };

        if (miniMessage) {
            return " <color:" + medalHex + "><b>TOP " + bestRank + "</b></color> <color:" + bestSymbolColor + ">" + bestSymbol + "</color>";
        }
        return " &" + medalHex + "&lTOP " + bestRank + " &" + bestSymbolColor + bestSymbol;
    }

    private static int parseTopRank(String raw) {
        int val = parsePositiveInt(raw);
        return val > 0 ? val : Integer.MAX_VALUE;
    }

    private static int parsePositiveInt(String raw) {
        if (raw == null) return 0;
        String clean = raw.replaceAll("[^0-9]", "");
        if (clean.isEmpty()) return 0;
        try {
            return Integer.parseInt(clean);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static double parseDouble(String raw) {
        if (raw == null) return 0.0;
        String clean = raw.replace(",", "").replaceAll("[^0-9.]", "");
        if (clean.isEmpty()) return 0.0;
        try {
            return Double.parseDouble(clean);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}
