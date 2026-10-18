package com.rustcraft.domain.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DomainModelTest {

    @Test
    @DisplayName("ClanRole hierarchy and management permissions")
    void testClanRoles() {
        assertThat(ClanRole.LEADER.isAtLeast(ClanRole.OFFICER)).isTrue();
        assertThat(ClanRole.OFFICER.isAtLeast(ClanRole.MEMBER)).isTrue();
        assertThat(ClanRole.MEMBER.isAtLeast(ClanRole.OFFICER)).isFalse();

        assertThat(ClanRole.LEADER.canManage(ClanRole.OFFICER)).isTrue();
        assertThat(ClanRole.LEADER.canManage(ClanRole.MEMBER)).isTrue();
        assertThat(ClanRole.OFFICER.canManage(ClanRole.MEMBER)).isTrue();
        assertThat(ClanRole.OFFICER.canManage(ClanRole.OFFICER)).isFalse();
        assertThat(ClanRole.MEMBER.canManage(ClanRole.MEMBER)).isFalse();
    }

    @Test
    @DisplayName("Territory containment and overlap detection")
    void testTerritoryCalculations() {
        UUID clanId1 = UUID.randomUUID();
        Territory t1 = new Territory(clanId1, "world", 100, 64, 100, 20);

        // Inside boundary
        assertThat(t1.contains("world", 100, 64, 100)).isTrue();
        assertThat(t1.contains("world", 120, 10, 120)).isTrue();
        assertThat(t1.contains("world", 80, 200, 80)).isTrue();

        // Outside boundary
        assertThat(t1.contains("world", 121, 64, 100)).isFalse();
        assertThat(t1.contains("world", 100, 64, 79)).isFalse();
        assertThat(t1.contains("world_nether", 100, 64, 100)).isFalse();

        // Overlap detection
        UUID clanId2 = UUID.randomUUID();
        // Distance between centers: dx = 30, dz = 0. Radius sum: 20 + 20 = 40. Overlaps!
        Territory t2 = new Territory(clanId2, "world", 130, 64, 100, 20);
        assertThat(t1.overlapsWith(t2)).isTrue();

        // No overlap: dx = 50. Radius sum: 20 + 20 = 40.
        Territory t3 = new Territory(UUID.randomUUID(), "world", 150, 64, 100, 20);
        assertThat(t1.overlapsWith(t3)).isFalse();

        // Different world does not overlap
        Territory tOtherWorld = new Territory(UUID.randomUUID(), "world_the_end", 100, 64, 100, 20);
        assertThat(t1.overlapsWith(tOtherWorld)).isFalse();
    }

    @Test
    @DisplayName("Clan member management and leadership transfer")
    void testClanMembershipAndLeadership() {
        UUID clanId = UUID.randomUUID();
        Clan clan = new Clan(clanId, "Spartans", "SPAR", 1, System.currentTimeMillis());

        UUID leaderUuid = UUID.randomUUID();
        ClanMember leader = new ClanMember(leaderUuid, "Dani", clanId, ClanRole.LEADER, System.currentTimeMillis(), System.currentTimeMillis());
        clan.addMember(leader);

        UUID memberUuid = UUID.randomUUID();
        ClanMember member = new ClanMember(memberUuid, "Alex", clanId, ClanRole.MEMBER, System.currentTimeMillis(), System.currentTimeMillis());
        clan.addMember(member);

        assertThat(clan.getMemberCount()).isEqualTo(2);
        assertThat(clan.getLeader()).isPresent();
        assertThat(clan.getLeader().get().getUniqueId()).isEqualTo(leaderUuid);

        // Transfer leadership
        boolean transferred = clan.transferLeadership(memberUuid);
        assertThat(transferred).isTrue();
        assertThat(clan.getLeader().get().getUniqueId()).isEqualTo(memberUuid);
        assertThat(clan.getMember(leaderUuid).getRole()).isEqualTo(ClanRole.OFFICER);
    }

    @Test
    @DisplayName("ClanInvitation expiration logic")
    void testClanInvitationExpiration() {
        long now = 100000L;
        ClanInvitation invite = new ClanInvitation(UUID.randomUUID(), "Spartans", UUID.randomUUID(), UUID.randomUUID(), now, now + 30000L);

        assertThat(invite.isExpired(now + 10000L)).isFalse();
        assertThat(invite.isExpired(now + 30000L)).isTrue();
        assertThat(invite.isExpired(now + 35000L)).isTrue();
    }
}
