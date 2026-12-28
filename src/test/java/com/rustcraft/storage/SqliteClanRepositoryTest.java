package com.rustcraft.storage;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.domain.model.ClanRole;
import com.rustcraft.domain.model.Territory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

class SqliteClanRepositoryTest {

    @TempDir
    File tempDir;

    private DatabaseManager databaseManager;
    private SqliteClanRepository repository;
    private final Logger logger = Logger.getLogger("SqliteTest");

    @BeforeEach
    void setUp() {
        databaseManager = new DatabaseManager(tempDir, logger);
        repository = new SqliteClanRepository(databaseManager, logger);
    }

    @AfterEach
    void tearDown() {
        if (databaseManager != null) {
            databaseManager.close();
        }
    }

    @Test
    @DisplayName("Clan, members, and territory survive simulated server restart")
    void testPersistenceAcrossRestarts() {
        UUID clanId = UUID.randomUUID();
        Clan clan = new Clan(clanId, "Valhalla", "VAL", 2, System.currentTimeMillis());
        clan.setBalance(1500.50);

        UUID leaderUuid = UUID.randomUUID();
        ClanMember leader = new ClanMember(leaderUuid, "Ragnar", clanId, ClanRole.LEADER, System.currentTimeMillis(), System.currentTimeMillis());
        clan.addMember(leader);

        UUID memberUuid = UUID.randomUUID();
        ClanMember member = new ClanMember(memberUuid, "Floki", clanId, ClanRole.MEMBER, System.currentTimeMillis(), System.currentTimeMillis());
        clan.addMember(member);

        Territory territory = new Territory(clanId, "world", 200, 70, 200, 30);
        clan.setTerritory(territory);

        // Save
        repository.saveClan(clan).join();
        repository.saveMember(leader).join();
        repository.saveMember(member).join();
        repository.saveTerritory(territory).join();

        // Simulate server shutdown
        databaseManager.close();

        // Simulate server start with fresh connection pool
        DatabaseManager newDbManager = new DatabaseManager(tempDir, logger);
        SqliteClanRepository newRepo = new SqliteClanRepository(newDbManager, logger);

        try {
            Map<UUID, Clan> loadedClans = newRepo.loadAllClans().join();
            assertThat(loadedClans).containsKey(clanId);

            Clan loaded = loadedClans.get(clanId);
            assertThat(loaded.getName()).isEqualTo("Valhalla");
            assertThat(loaded.getTag()).isEqualTo("VAL");
            assertThat(loaded.getLevel()).isEqualTo(2);
            assertThat(loaded.getBalance()).isEqualTo(1500.50);
            assertThat(loaded.getMemberCount()).isEqualTo(2);
            assertThat(loaded.getLeader()).isPresent();
            assertThat(loaded.getLeader().get().getName()).isEqualTo("Ragnar");

            Territory loadedTerritory = loaded.getTerritory();
            assertThat(loadedTerritory).isNotNull();
            assertThat(loadedTerritory.getWorld()).isEqualTo("world");
            assertThat(loadedTerritory.getCenterX()).isEqualTo(200);
            assertThat(loadedTerritory.getCenterY()).isEqualTo(70);
            assertThat(loadedTerritory.getCenterZ()).isEqualTo(200);
            assertThat(loadedTerritory.getRadius()).isEqualTo(30);

            // Test moving chest / updating territory
            loadedTerritory.setCenter("world", 350, 75, 450);
            newRepo.saveTerritory(loadedTerritory).join();

            // Reload and check moved location
            Map<UUID, Clan> reloaded = newRepo.loadAllClans().join();
            assertThat(reloaded.get(clanId).getTerritory().getCenterX()).isEqualTo(350);
            assertThat(reloaded.get(clanId).getTerritory().getCenterY()).isEqualTo(75);
            assertThat(reloaded.get(clanId).getTerritory().getCenterZ()).isEqualTo(450);

            // Test delete clan
            newRepo.deleteClan(clanId).join();
            Map<UUID, Clan> afterDelete = newRepo.loadAllClans().join();
            assertThat(afterDelete).isEmpty();

            // Test structure chunk persistence across restarts
            newRepo.saveGeneratedStructure("world", 12, -8, "BUNKER").join();
            newRepo.saveGeneratedStructure("world", 45, 20, "WATCHTOWER").join();
            var structChunks = newRepo.loadGeneratedStructures().join();
            assertThat(structChunks).containsKey("world");
            assertThat(structChunks.get("world")).hasSize(2);

            // Test full structure instance persistence (coords, rotation, bounds, WG region, undo file)
            var inst = new com.rustcraft.domain.model.StructureInstance(
                    0L, "world", com.rustcraft.domain.model.StructureCategory.MONUMENT,
                    "MILITARY_BASE", "v1", 1500, 68, -900, 93, -57, 90,
                    1460, 60, -940, 1540, 95, -860, "rc_monument_1_military_base", "undo_1.schem", System.currentTimeMillis()
            );
            long instId = newRepo.saveStructureInstance(inst).join();
            assertThat(instId).isPositive();
            var loadedInsts = newRepo.loadAllStructureInstances().join();
            assertThat(loadedInsts).hasSize(1);
            assertThat(loadedInsts.get(0).rotation()).isEqualTo(90);
            assertThat(loadedInsts.get(0).wgRegion()).isEqualTo("rc_monument_1_military_base");
            newRepo.saveStructureLootSlots(instId, java.util.List.of(
                    new SqliteClanRepository.LootSlotRecord(instId, "world", 1501, 69, -899),
                    new SqliteClanRepository.LootSlotRecord(instId, "world", 1505, 69, -895)
            )).join();
            assertThat(newRepo.loadAllStructureLootSlots().join().get(instId)).hasSize(2);
            newRepo.deleteStructureLootSlots(instId).join();
            assertThat(newRepo.loadAllStructureLootSlots().join()).doesNotContainKey(instId);
            newRepo.deleteStructureInstance(instId).join();
            assertThat(newRepo.loadAllStructureInstances().join()).isEmpty();

            // Test bounties, landmines, and dynamic market state persistence across restarts
            UUID bountyTarget = UUID.randomUUID();
            newRepo.saveBounty(bountyTarget, 750.0).join();
            assertThat(newRepo.loadAllBounties().join()).containsEntry(bountyTarget, 750.0);
            newRepo.deleteBounty(bountyTarget).join();
            assertThat(newRepo.loadAllBounties().join()).doesNotContainKey(bountyTarget);

            UUID clan2Id = UUID.randomUUID();
            Clan clan2 = new Clan(clan2Id, "Ironhold", "IRN", 1, System.currentTimeMillis());
            newRepo.saveClan(clan2).join();
            UUID mineId = UUID.randomUUID();
            newRepo.saveLandmine(new SqliteClanRepository.LandmineRecord(
                    mineId, "world", 10, 65, -20, clan2Id, leaderUuid, System.currentTimeMillis())).join();
            assertThat(newRepo.loadAllLandmines().join()).hasSize(1);
            newRepo.deleteLandmine(mineId).join();
            assertThat(newRepo.loadAllLandmines().join()).isEmpty();

            newRepo.saveMarketState("DIAMOND", 14, 3).join();
            var mState = newRepo.loadMarketState().join();
            assertThat(mState).containsKey("DIAMOND");
            assertThat(mState.get("DIAMOND").buys()).isEqualTo(14);
            assertThat(mState.get("DIAMOND").sells()).isEqualTo(3);

        } finally {
            newDbManager.close();
        }
    }
}
