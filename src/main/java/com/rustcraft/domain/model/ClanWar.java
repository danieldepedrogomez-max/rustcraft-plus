package com.rustcraft.domain.model;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClanWar {
    private final UUID id;
    private final UUID attackerClanId;
    private final UUID defenderClanId;
    private final long startedAt;
    private final long durationMillis;
    private int attackerKills;
    private int defenderKills;
    private boolean active;

    // Anti-abuse: killerUuid_victimUuid -> timestamp of last counted kill
    private final Map<String, Long> lastKillTimes = new ConcurrentHashMap<>();

    public ClanWar(UUID id, UUID attackerClanId, UUID defenderClanId, long startedAt, long durationMillis) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.attackerClanId = Objects.requireNonNull(attackerClanId, "attackerClanId cannot be null");
        this.defenderClanId = Objects.requireNonNull(defenderClanId, "defenderClanId cannot be null");
        this.startedAt = startedAt;
        this.durationMillis = durationMillis;
        this.attackerKills = 0;
        this.defenderKills = 0;
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAttackerClanId() {
        return attackerClanId;
    }

    public UUID getDefenderClanId() {
        return defenderClanId;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    public int getAttackerKills() {
        return attackerKills;
    }

    public void setAttackerKills(int attackerKills) {
        this.attackerKills = attackerKills;
    }

    public int getDefenderKills() {
        return defenderKills;
    }

    public void setDefenderKills(int defenderKills) {
        this.defenderKills = defenderKills;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isExpired(long currentTimeMillis) {
        return currentTimeMillis >= (startedAt + durationMillis);
    }

    public long getRemainingMillis(long currentTimeMillis) {
        return Math.max(0, (startedAt + durationMillis) - currentTimeMillis);
    }

    public boolean involvesClan(UUID clanId) {
        return attackerClanId.equals(clanId) || defenderClanId.equals(clanId);
    }

    /**
     * Registers a kill during war with anti-abuse cooldown per victim.
     * Returns true if the kill was valid and counted, false if rejected due to cooldown or friendly fire.
     */
    public boolean registerKill(UUID killerClanId, UUID killerUuid, UUID victimClanId, UUID victimUuid, long currentTimeMillis, long cooldownMillis) {
        if (!active || isExpired(currentTimeMillis)) {
            return false;
        }

        // 1. Anti-abuse: No friendly fire
        if (killerClanId.equals(victimClanId)) {
            return false;
        }

        // 2. Both clans must be participants in this war
        if (!involvesClan(killerClanId) || !involvesClan(victimClanId)) {
            return false;
        }

        // 3. Anti-abuse: Repeated victim cooldown
        String killKey = killerUuid + "_" + victimUuid;
        Long lastTime = lastKillTimes.get(killKey);
        if (lastTime != null && (currentTimeMillis - lastTime) < cooldownMillis) {
            return false; // In cooldown
        }

        lastKillTimes.put(killKey, currentTimeMillis);

        if (killerClanId.equals(attackerClanId)) {
            attackerKills++;
        } else if (killerClanId.equals(defenderClanId)) {
            defenderKills++;
        }
        return true;
    }

    public UUID determineWinnerClanId() {
        if (attackerKills > defenderKills) {
            return attackerClanId;
        } else if (defenderKills > attackerKills) {
            return defenderClanId;
        }
        return null; // Tie
    }
}
