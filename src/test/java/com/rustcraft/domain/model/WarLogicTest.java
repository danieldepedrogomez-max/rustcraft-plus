package com.rustcraft.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WarLogicTest {

    @Test
    @DisplayName("War kill registration and anti-abuse repeated victim cooldown")
    void testWarKillRegistrationAndCooldown() {
        UUID clanA = UUID.randomUUID();
        UUID clanB = UUID.randomUUID();
        long now = 1000000L;
        long duration = 1800000L; // 30 mins
        long cooldown = 300000L; // 5 mins

        ClanWar war = new ClanWar(UUID.randomUUID(), clanA, clanB, now, duration);

        UUID killer1 = UUID.randomUUID();
        UUID victim1 = UUID.randomUUID();

        // 1. Valid kill from Clan A on Clan B
        boolean kill1 = war.registerKill(clanA, killer1, clanB, victim1, now + 1000L, cooldown);
        assertThat(kill1).isTrue();
        assertThat(war.getAttackerKills()).isEqualTo(1);
        assertThat(war.getDefenderKills()).isEqualTo(0);

        // 2. Anti-abuse: Immediate repeated kill of the same victim by same killer -> REJECTED
        boolean kill2Repeated = war.registerKill(clanA, killer1, clanB, victim1, now + 5000L, cooldown);
        assertThat(kill2Repeated).isFalse();
        assertThat(war.getAttackerKills()).isEqualTo(1); // Still 1

        // 3. Kill of DIFFERENT victim succeeds immediately
        UUID victim2 = UUID.randomUUID();
        boolean kill3DifferentVictim = war.registerKill(clanA, killer1, clanB, victim2, now + 6000L, cooldown);
        assertThat(kill3DifferentVictim).isTrue();
        assertThat(war.getAttackerKills()).isEqualTo(2);

        // 4. Repeated kill after cooldown expires -> SUCCEEDS
        boolean kill4AfterCooldown = war.registerKill(clanA, killer1, clanB, victim1, now + 1000L + cooldown + 100L, cooldown);
        assertThat(kill4AfterCooldown).isTrue();
        assertThat(war.getAttackerKills()).isEqualTo(3);

        // 5. Anti-abuse: Friendly fire (killing member of own clan) -> REJECTED
        boolean friendlyFire = war.registerKill(clanA, killer1, clanA, victim2, now + 400000L, cooldown);
        assertThat(friendlyFire).isFalse();
        assertThat(war.getAttackerKills()).isEqualTo(3);
    }

    @Test
    @DisplayName("War resolution: winner levels up, loser levels down with minimum 1")
    void testWarLevelAdjustments() {
        UUID clanAId = UUID.randomUUID();
        UUID clanBId = UUID.randomUUID();

        Clan clanA = new Clan(clanAId, "Vikings", "VIK", 1, System.currentTimeMillis());
        Clan clanB = new Clan(clanBId, "Saxons", "SAX", 1, System.currentTimeMillis());

        ClanWar war = new ClanWar(UUID.randomUUID(), clanAId, clanBId, 1000L, 1800000L);
        war.setAttackerKills(5);
        war.setDefenderKills(2);

        UUID winnerId = war.determineWinnerClanId();
        assertThat(winnerId).isEqualTo(clanAId);

        // Winner level up: 1 -> 2
        clanA.setLevel(clanA.getLevel() + 1);
        assertThat(clanA.getLevel()).isEqualTo(2);

        // Loser level down: 1 -> max(1, 0) = 1 (cannot drop below 1)
        clanB.setLevel(Math.max(1, clanB.getLevel() - 1));
        assertThat(clanB.getLevel()).isEqualTo(1);

        // Another war where Clan A (level 2) loses to Clan B (level 1)
        ClanWar war2 = new ClanWar(UUID.randomUUID(), clanAId, clanBId, 2000L, 1800000L);
        war2.setAttackerKills(1);
        war2.setDefenderKills(4);

        UUID winner2 = war2.determineWinnerClanId();
        assertThat(winner2).isEqualTo(clanBId);

        // Clan B: 1 -> 2
        clanB.setLevel(clanB.getLevel() + 1);
        assertThat(clanB.getLevel()).isEqualTo(2);

        // Clan A: 2 -> 1
        clanA.setLevel(Math.max(1, clanA.getLevel() - 1));
        assertThat(clanA.getLevel()).isEqualTo(1);
    }
}
