package com.rustcraft.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ThemeColorTest {

    @BeforeEach
    void setUp() {
        Theme.resetDefaults();
    }

    @Test
    void clanColorHashIsDeterministicAndValidHex() {
        String c1 = Theme.clanColorHex("RUST");
        String c2 = Theme.clanColorHex("rust");
        String c3 = Theme.clanColorHex("  RUST ");

        assertThat(c1).matches("^#[0-9A-F]{6}$");
        assertThat(c1).isEqualTo(c2).isEqualTo(c3);
        assertThat(Theme.clanColorRgb("RUST")).isEqualTo(Theme.clanColorRgb("rust"));
    }

    @Test
    void differentClanTagsProduceDistinctColors() {
        String a = Theme.clanColorHex("ALPHA");
        String b = Theme.clanColorHex("OMEGA");
        String c = Theme.clanColorHex("RAID");
        assertThat(a).isNotEqualTo(b);
        assertThat(b).isNotEqualTo(c);
    }

    @Test
    void paletteOverridesValidateHexFormat() {
        Theme.setColor("rust", "#123456");
        assertThat(Theme.rust()).isEqualTo("#123456");

        Theme.setColor("rust", "not-a-hex");
        assertThat(Theme.rust()).isEqualTo("#123456");
    }

    @Test
    void formatMoneyRespectsLanguageLocale() {
        assertThat(Theme.formatMoney(1234.5, "es")).isEqualTo("$1.234,50");
        assertThat(Theme.formatMoney(1234.5, "en")).isEqualTo("$1,234.50");
        assertThat(Theme.formatMoney(new BigDecimal("0"), "es")).isEqualTo("$0,00");
        assertThat(Theme.formatMoney(Double.NaN, "en")).isEqualTo("$0.00");
    }
}
