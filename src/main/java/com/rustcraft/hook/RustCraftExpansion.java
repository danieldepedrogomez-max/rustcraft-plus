package com.rustcraft.hook;

import com.rustcraft.RustCraftPlugin;
import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanWar;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

        switch (params.toLowerCase()) {
            case "clan" -> {
                return clan != null ? clan.getName() : "Sin Clan";
            }
            case "clan_tag" -> {
                return clan != null ? clan.getTag() : "";
            }
            case "clan_level", "level" -> {
                return clan != null ? String.valueOf(clan.getLevel()) : "0";
            }
            case "clan_kills", "kills" -> {
                return clan != null ? String.valueOf(clan.getKills()) : "0";
            }
            case "clan_wins", "wins" -> {
                return clan != null ? String.valueOf(clan.getWarWins()) : "0";
            }
            case "clan_role" -> {
                if (clan == null) return "Ninguno";
                ClanMember member = clan.getMember(player.getUniqueId());
                return member != null ? member.getRole().name() : "Ninguno";
            }
            case "clan_balance" -> {
                return clan != null ? String.format("%.2f", clan.getBalance()) : "0.00";
            }
            case "clan_value" -> {
                if (clan == null) return "0.00";
                return clan.getCachedTerritoryValue().toPlainString();
            }
            case "war_status" -> {
                if (clan == null) return "En Paz";
                ClanWar war = plugin.getWarService().getActiveWar(clan.getId());
                if (war == null) {
                    return "En Paz";
                }
                UUID enemyId = war.getAttackerClanId().equals(clan.getId()) ? war.getDefenderClanId() : war.getAttackerClanId();
                Clan enemy = plugin.getClanService().getClanById(enemyId);
                return "En Guerra (" + (enemy != null ? enemy.getName() : "Enemigo") + ")";
            }
            default -> {
                return null;
            }
        }
    }
}
