package com.rustcraft.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BarsTest {

    @BeforeEach
    void setUp() {
        Theme.resetDefaults();
    }

    @Test
    void clampRatioHandlesEdgeCases() {
        assertThat(Bars.clampRatio(-0.5)).isEqualTo(0.0);
        assertThat(Bars.clampRatio(0.0)).isEqualTo(0.0);
        assertThat(Bars.clampRatio(0.5)).isEqualTo(0.5);
        assertThat(Bars.clampRatio(1.5)).isEqualTo(1.0);
        assertThat(Bars.clampRatio(Double.NaN)).isEqualTo(0.0);
        assertThat(Bars.clampRatio(Double.POSITIVE_INFINITY)).isEqualTo(0.0);
    }

    @Test
    void colorThresholdsMatchRustPalette() {
        assertThat(Bars.colorForRatio(0.0)).isEqualTo(Theme.blood());
        assertThat(Bars.colorForRatio(0.29)).isEqualTo(Theme.blood());
        assertThat(Bars.colorForRatio(0.30)).isEqualTo(Theme.warn());
        assertThat(Bars.colorForRatio(0.69)).isEqualTo(Theme.warn());
        assertThat(Bars.colorForRatio(0.70)).isEqualTo(Theme.rad());
        assertThat(Bars.colorForRatio(1.0)).isEqualTo(Theme.rad());
    }

    @Test
    void plainBarRendersExactFilledAndEmptyBlocks() {
        assertThat(Bars.plainBar(0.0, 10)).isEqualTo("░░░░░░░░░░ 0%");
        assertThat(Bars.plainBar(0.6, 10)).isEqualTo("██████░░░░ 60%");
        assertThat(Bars.plainBar(1.0, 10)).isEqualTo("██████████ 100%");
    }

    @Test
    void miniBarContainsColorTagsAndPercentage() {
        String low = Bars.miniBar(0.2, 10);
        assertThat(low).contains(Theme.blood()).contains("20%");

        String mid = Bars.miniBar(0.5, 10);
        assertThat(mid).contains(Theme.warn()).contains("50%");

        String high = Bars.miniBar(1.0, 10);
        assertThat(high).contains(Theme.rad()).contains("100%").doesNotContain(String.valueOf(Bars.EMPTY));
    }
}
