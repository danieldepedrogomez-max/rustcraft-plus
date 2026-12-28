package com.rustcraft.ui;

import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Centralized "Rust & Neon" visual palette, deterministic clan colors,
 * and locale-aware currency formatting.
 * Pure Java / Adventure API (no Bukkit runtime dependency) for easy unit testing.
 */
public final class Theme {
    public static final String DEFAULT_RUST  = "#E85D04";
    public static final String DEFAULT_METAL = "#94A3B8";
    public static final String DEFAULT_RAD   = "#22C55E";
    public static final String DEFAULT_WARN  = "#F48C06";
    public static final String DEFAULT_BLOOD = "#EF4444";
    public static final String DEFAULT_RELIC = "#A855F7";
    public static final String DEFAULT_MONEY = "#FACC15";

    private static final Map<String, String> palette = new ConcurrentHashMap<>();
    private static volatile TagResolver cachedResolver;

    static {
        resetDefaults();
    }

    private Theme() {}

    public static void resetDefaults() {
        palette.clear();
        palette.put("rust", DEFAULT_RUST);
        palette.put("metal", DEFAULT_METAL);
        palette.put("rad", DEFAULT_RAD);
        palette.put("warn", DEFAULT_WARN);
        palette.put("blood", DEFAULT_BLOOD);
        palette.put("relic", DEFAULT_RELIC);
        palette.put("money", DEFAULT_MONEY);
        cachedResolver = null;
    }

    public static void setColor(String token, String hex) {
        if (token == null || hex == null) return;
        String clean = hex.trim();
        if (clean.matches("^#[0-9a-fA-F]{6}$")) {
            palette.put(token.toLowerCase(Locale.ROOT), clean.toUpperCase(Locale.ROOT));
            cachedResolver = null;
        }
    }

    private static void rebuildResolver() {
        TagResolver.Builder builder = TagResolver.builder();
        for (Map.Entry<String, String> entry : palette.entrySet()) {
            TextColor tc = TextColor.fromHexString(entry.getValue());
            if (tc != null) {
                builder.tag(entry.getKey(), Tag.styling(tc));
            }
        }
        cachedResolver = builder.build();
    }

    public static String hex(String token) {
        return palette.getOrDefault(token.toLowerCase(Locale.ROOT), DEFAULT_METAL);
    }

    public static TextColor color(String token) {
        TextColor c = TextColor.fromHexString(hex(token));
        return c != null ? c : TextColor.color(0x8A8D91);
    }

    public static String rust()  { return hex("rust"); }
    public static String metal() { return hex("metal"); }
    public static String rad()   { return hex("rad"); }
    public static String warn()  { return hex("warn"); }
    public static String blood() { return hex("blood"); }
    public static String relic() { return hex("relic"); }
    public static String money() { return hex("money"); }

    /**
     * Builds a MiniMessage TagResolver exposing semantic color tags:
     * <rust>, <metal>, <rad>, <warn>, <blood>, <relic>, <money>.
     */
    public static TagResolver paletteResolver() {
        TagResolver r = cachedResolver;
        if (r == null) {
            rebuildResolver();
            r = cachedResolver;
        }
        return r;
    }

    /**
     * Deterministic, vibrant RGB color (0x00RRGGBB) derived from a clan's tag.
     * Uses HSL with fixed saturation (0.68) and lightness (0.55) to ensure
     * strong contrast on Dynmap, particles, and chat tags.
     */
    public static int clanColorRgb(String tag) {
        String normalized = (tag == null || tag.isBlank()) ? "CLAN" : tag.trim().toUpperCase(Locale.ROOT);
        // FNV-1a 32-bit hash for stable cross-JVM distribution
        int hash = 0x811c9dc5;
        for (int i = 0; i < normalized.length(); i++) {
            hash ^= normalized.charAt(i);
            hash *= 0x01000193;
        }
        float hue = (Math.floorMod(hash, 360)) / 360.0f;
        return hslToRgb(hue, 0.68f, 0.55f);
    }

    public static String clanColorHex(String tag) {
        return String.format("#%06X", clanColorRgb(tag) & 0xFFFFFF);
    }

    private static int hslToRgb(float h, float s, float l) {
        float c = (1.0f - Math.abs(2.0f * l - 1.0f)) * s;
        float x = c * (1.0f - Math.abs((h * 6.0f) % 2.0f - 1.0f));
        float m = l - c / 2.0f;
        float r, g, b;
        float sector = h * 6.0f;
        if (sector < 1f) { r = c; g = x; b = 0; }
        else if (sector < 2f) { r = x; g = c; b = 0; }
        else if (sector < 3f) { r = 0; g = c; b = x; }
        else if (sector < 4f) { r = 0; g = x; b = c; }
        else if (sector < 5f) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }

        int ri = Math.min(255, Math.max(0, Math.round((r + m) * 255f)));
        int gi = Math.min(255, Math.max(0, Math.round((g + m) * 255f)));
        int bi = Math.min(255, Math.max(0, Math.round((b + m) * 255f)));
        return (ri << 16) | (gi << 8) | bi;
    }

    /**
     * Locale-aware money formatting:
     * - "es": $1.234,50
     * - other ("en"): $1,234.50
     */
    public static String formatMoney(double amount, String language) {
        if (!Double.isFinite(amount)) {
            amount = 0.0;
        }
        return formatMoney(BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP), language);
    }

    public static String formatMoney(BigDecimal amount, String language) {
        BigDecimal safe = (amount == null) ? BigDecimal.ZERO : amount.setScale(2, RoundingMode.HALF_UP);
        Locale locale = (language != null && language.toLowerCase(Locale.ROOT).startsWith("es"))
                ? Locale.of("es", "ES")
                : Locale.US;
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(locale);
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
        return "$" + df.format(safe);
    }

    public static String separator() {
        return "<gradient:" + rust() + ":" + metal() + ">▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬</gradient>";
    }

    /**
     * Standardized PipirodMC inventory header:
     * #E85D04 PIPIRODMC | #F48C06 <section>
     */
    public static String menuTitle(String section) {
        return "<rust><bold>PIPIRODMC</bold></rust> <dark_gray>|</dark_gray> <warn>" + section + "</warn>";
    }

    /**
     * Standardized PipirodMC clan inventory header:
     * #E85D04 CLAN | #F48C06 <section> · [TAG]
     */
    public static String clanTitle(String tag, String section) {
        String safeTag = (tag == null || tag.isBlank()) ? "" : " <dark_gray>·</dark_gray> <metal>[" + tag + "]</metal>";
        return "<rust><bold>PIPIRODMC</bold></rust> <dark_gray>|</dark_gray> <warn>" + section + "</warn>" + safeTag;
    }
}
