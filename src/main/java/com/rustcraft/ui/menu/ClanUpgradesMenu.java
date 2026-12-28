package com.rustcraft.ui.menu;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanUpgradeType;
import com.rustcraft.domain.service.ClanLevelCurve;
import com.rustcraft.ui.Bars;
import com.rustcraft.ui.CustomModelIds;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * 54-slot Clan Upgrade Skill Tree GUI powered by Clan Points.
 */
public class ClanUpgradesMenu extends Menu {
    private final Clan clan;

    public ClanUpgradesMenu(MenuManager manager, Player viewer, Clan clan) {
        super(manager, viewer);
        this.clan = clan;
    }

    @Override
    public int getSize() {
        return MenuLayout.LIST_SIZE;
    }

    @Override
    public Component getTitle() {
        boolean es = manager.isSpanish();
        return manager.getLocalizationService().parse(
                Theme.clanTitle(clan.getTag(), es ? "Mejoras · " + clan.getPoints() + " ★" : "Upgrades · " + clan.getPoints() + " ★")
        );
    }

    @Override
    public void render() {
        boolean es = manager.isSpanish();
        fillIndustrialFrame();

        // Top summary: Level, XP progress & available Clan Points
        double xpRatio = ClanLevelCurve.progressToNextLevel(clan.getXp());
        long nextXp = ClanLevelCurve.xpRequiredForLevel(Math.min(ClanLevelCurve.MAX_LEVEL, clan.getLevel() + 1));
        setItem(4, ItemBuilder.of(Material.NETHER_STAR)
                .customModelData(CustomModelIds.UI_CLAN_UPGRADES)
                .name((es ? "<warn><bold>PUNTOS DE CLAN: " : "<warn><bold>CLAN POINTS: ") + clan.getPoints() + " ★</bold></warn>")
                .lore(
                        (es ? "<metal>Nivel:</metal> <warn>" : "<metal>Level:</metal> <warn>") + clan.getLevel() + "/" + ClanLevelCurve.MAX_LEVEL + "</warn>",
                        (es ? "<metal>XP:</metal> <white>" : "<metal>XP:</metal> <white>") + clan.getXp() + "/" + nextXp + "</white>",
                        Bars.miniBar(xpRatio, 10),
                        es ? "<metal>Gana XP en guerras, tareas y cofres militares.</metal>"
                           : "<metal>Earn XP from wars, tasks & military crates.</metal>"
                )
                .glow(clan.getPoints() > 0)
                .hideAll()
                .build());

        // Branch layout:
        // Territory branch: 11 -> 20 -> 29
        // War/Defense branch: 13 -> 22
        // Logistics branch: 15 -> 24
        placeNode(11, ClanUpgradeType.TERRITORY_EXPANSION, Material.FILLED_MAP, es);
        placeNode(20, ClanUpgradeType.UPKEEP_EFFICIENCY, Material.BARREL, es);
        placeNode(29, ClanUpgradeType.TAX_BREAK, Material.GOLD_INGOT, es);

        placeNode(13, ClanUpgradeType.FORTIFIED_WALLS, Material.OBSIDIAN, es);
        placeNode(22, ClanUpgradeType.WAR_VETERANS, Material.NETHERITE_SWORD, es);

        placeNode(15, ClanUpgradeType.CLAN_CAPACITY, Material.PLAYER_HEAD, es);
        placeNode(24, ClanUpgradeType.FAST_TELEPORT, Material.ENDER_PEARL, es);

        setFooterDock(() -> new ClanMainMenu(manager, viewer, clan).open(),
                es ? "<warn><bold>« Volver al Clan</bold></warn>" : "<warn><bold>« Back to Clan</bold></warn>",
                true, true);
    }

    private void placeNode(int slot, ClanUpgradeType type, Material icon, boolean es) {
        int current = clan.getUpgradeLevel(type);
        int max = type.getMaxLevel();
        boolean maxed = current >= max;
        int cost = type.getCostForNextLevel(current);

        boolean prereqMet = type.getPrerequisite() == null
                || clan.getUpgradeLevel(type.getPrerequisite()) >= type.getPrerequisiteLevel();
        boolean affordable = !maxed && prereqMet && clan.getPoints() >= cost;

        String titleColor = maxed ? "<rad>" : (affordable ? "<warn>" : "<metal>");
        String closeColor = maxed ? "</rad>" : (affordable ? "</warn>" : "</metal>");

        List<String> lore = new ArrayList<>();
        lore.add("<metal>" + type.getDescription(es) + "</metal>");
        lore.add((es ? "<metal>Nivel:</metal> <white>" : "<metal>Level:</metal> <white>") + current + "/" + max + "</white> "
                + Bars.miniBar((double) current / max, 6));
        lore.add("");

        if (maxed) {
            lore.add(es ? "<rad>✔ MEJORADO AL MÁXIMO</rad>" : "<rad>✔ MAX LEVEL REACHED</rad>");
        } else if (!prereqMet) {
            lore.add((es ? "<blood>✖ Requiere: " : "<blood>✖ Requires: ")
                    + type.getPrerequisite().getName(es) + " Nv " + type.getPrerequisiteLevel() + "</blood>");
        } else {
            lore.add((es ? "<metal>Coste siguiente nivel:</metal> <warn>" : "<metal>Next level cost:</metal> <warn>") + cost + " ★</warn>");
            lore.add(affordable
                    ? (es ? "<rad>▶ Clic para desbloquear</rad>" : "<rad>▶ Click to unlock</rad>")
                    : (es ? "<blood>✖ Puntos insuficientes</blood>" : "<blood>✖ Not enough points</blood>"));
        }

        setItem(slot, ItemBuilder.of(prereqMet ? icon : Material.GRAY_STAINED_GLASS_PANE)
                .name(titleColor + "<bold>" + type.getName(es) + "</bold>" + closeColor)
                .lore(lore)
                .glow(maxed || affordable)
                .hideAll()
                .build(), (p, click) -> {
            if (manager.getProgressionService().unlockUpgrade(p, clan, type)) {
                manager.playConfirmSound(p);
                refresh();
            } else {
                manager.playErrorSound(p);
            }
        });
    }
}
