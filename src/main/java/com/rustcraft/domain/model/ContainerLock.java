package com.rustcraft.domain.model;

import java.util.Objects;
import java.util.UUID;

public record ContainerLock(String world, int x, int y, int z, UUID clanId, UUID ownerUuid, long createdAt) {
    public ContainerLock {
        Objects.requireNonNull(world, "world cannot be null");
        Objects.requireNonNull(clanId, "clanId cannot be null");
        Objects.requireNonNull(ownerUuid, "ownerUuid cannot be null");
    }

    public String key() {
        return keyFor(world, x, y, z);
    }

    public static String keyFor(String world, int x, int y, int z) {
        return world.toLowerCase() + ":" + x + ":" + y + ":" + z;
    }
}
