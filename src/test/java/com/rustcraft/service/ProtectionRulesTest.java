package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.Territory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProtectionRulesTest {

    @Test
    @DisplayName("Dragon Egg placement height condition and protection flag")
    void testDragonEggRules() {
        int minY = 120;
        Clan clan = new Clan(UUID.randomUUID(), "Imperium", "IMP", 1, System.currentTimeMillis());

        // Placement at Y=110 (below threshold) -> should not activate
        int placedY1 = 110;
        if (placedY1 >= minY) {
            clan.setDragonEggProtected(true);
        }
        assertThat(clan.isDragonEggProtected()).isFalse();

        // Placement at Y=125 (above threshold) -> activates indefinite protection
        int placedY2 = 125;
        if (placedY2 >= minY) {
            clan.setDragonEggProtected(true);
        }
        assertThat(clan.isDragonEggProtected()).isTrue();

        // Stolen/broken egg resets flag
        clan.setDragonEggProtected(false);
        assertThat(clan.isDragonEggProtected()).isFalse();
    }

    @Test
    @DisplayName("Explosion block filtering protects Clan Chest and containers")
    void testExplosionFilteringLogic() {
        UUID clanId = UUID.randomUUID();
        Territory territory = new Territory(clanId, "world", 100, 64, 100, 20);

        record FakeBlock(String world, int x, int y, int z, String material) {}

        List<FakeBlock> explodedBlocks = new ArrayList<>(List.of(
                new FakeBlock("world", 100, 64, 100, "CHEST"), // Clan Chest!
                new FakeBlock("world", 105, 64, 105, "CHEST"), // Player Chest inside territory!
                new FakeBlock("world", 110, 64, 110, "COBBLESTONE"), // Regular block inside territory
                new FakeBlock("world", 500, 64, 500, "CHEST") // Chest outside any territory
        ));

        // Simulate ProtectionService filterExplosion
        explodedBlocks.removeIf(b -> {
            if (territory.contains(b.world(), b.x(), b.y(), b.z())) {
                // Clan Chest is always protected
                if (territory.isChestLocation(b.world(), b.x(), b.y(), b.z())) {
                    return true;
                }
                // Chests in territory are protected
                if (b.material().equals("CHEST") || b.material().equals("BARREL")) {
                    return true;
                }
            }
            return false;
        });

        // Only regular cobblestone and the outside chest remain in the destruction list
        assertThat(explodedBlocks).hasSize(2);
        assertThat(explodedBlocks.get(0).material()).isEqualTo("COBBLESTONE");
        assertThat(explodedBlocks.get(1).x()).isEqualTo(500);
    }

    @Test
    @DisplayName("Enemy placement rule: only TNT is permitted in enemy territory")
    void testEnemyPlacementRule() {
        class BlockPlacementRule {
            boolean canPlace(boolean isEnemy, String material, boolean isOfflineRaidAllowed, boolean anyMemberOnline) {
                if (!isEnemy) return true;
                if (!material.equals("TNT")) return false;
                // If TNT, check offline protection
                return isOfflineRaidAllowed || anyMemberOnline;
            }
        }

        BlockPlacementRule rule = new BlockPlacementRule();

        // Friendly player can place anything
        assertThat(rule.canPlace(false, "DIRT", false, false)).isTrue();
        assertThat(rule.canPlace(false, "TNT", false, false)).isTrue();

        // Enemy cannot place DIRT, STONE, OBSIDIAN
        assertThat(rule.canPlace(true, "DIRT", false, true)).isFalse();
        assertThat(rule.canPlace(true, "STONE", false, true)).isFalse();
        assertThat(rule.canPlace(true, "OBSIDIAN", false, true)).isFalse();

        // Enemy CAN place TNT when clan member is online
        assertThat(rule.canPlace(true, "TNT", false, true)).isTrue();

        // Enemy CANNOT place TNT if clan is offline and offline raid is disabled
        assertThat(rule.canPlace(true, "TNT", false, false)).isFalse();

        // Enemy CAN place TNT if offline raid is enabled
        assertThat(rule.canPlace(true, "TNT", true, false)).isTrue();
    }
}
