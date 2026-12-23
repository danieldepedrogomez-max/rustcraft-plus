package com.rustcraft.ui;

import com.rustcraft.domain.model.Territory;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TerritoryIndexTest {

    @Test
    void findsTerritoryInsideBoundsAndReturnsNullOutside() {
        TerritoryIndex index = new TerritoryIndex();
        UUID clanId = UUID.randomUUID();
        Territory t = new Territory(clanId, "world", 100, 64, -50, 20);
        index.add(t);

        // Center and exact corners
        assertThat(index.findAt("world", 100, 64, -50)).isSameAs(t);
        assertThat(index.findAt("world", 120, 120, -30)).isSameAs(t);
        assertThat(index.findAt("world", 80, 10, -70)).isSameAs(t);

        // Just outside borders
        assertThat(index.findAt("world", 121, 64, -50)).isNull();
        assertThat(index.findAt("world", 79, 64, -50)).isNull();
        assertThat(index.findAt("world", 100, 64, -29)).isNull();
        assertThat(index.findAt("world", 100, 64, -71)).isNull();

        // Wrong world
        assertThat(index.findAt("world_nether", 100, 64, -50)).isNull();
    }

    @Test
    void handlesNegativeChunkCoordinatesCorrectly() {
        TerritoryIndex index = new TerritoryIndex();
        UUID clanId = UUID.randomUUID();
        Territory t = new Territory(clanId, "world", -10, 70, -10, 15);
        index.add(t);

        assertThat(index.findAt("world", -25, 70, -25)).isSameAs(t);
        assertThat(index.findAt("world", 5, 70, 5)).isSameAs(t);
        assertThat(index.findAt("world", -26, 70, -10)).isNull();
    }

    @Test
    void removeByClanIdCleansAllChunks() {
        TerritoryIndex index = new TerritoryIndex();
        UUID clanA = UUID.randomUUID();
        UUID clanB = UUID.randomUUID();
        Territory ta = new Territory(clanA, "world", 0, 64, 0, 30);
        Territory tb = new Territory(clanB, "world", 100, 64, 100, 20);
        index.add(ta);
        index.add(tb);

        index.removeByClanId(clanA);

        assertThat(index.findAt("world", 0, 64, 0)).isNull();
        assertThat(index.findAt("world", 25, 64, -25)).isNull();
        assertThat(index.findAt("world", 100, 64, 100)).isSameAs(tb);
    }
}
