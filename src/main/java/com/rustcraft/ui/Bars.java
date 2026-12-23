package com.rustcraft.ui;

/**
 * Reusable text progress bars with dynamic Rust palette coloring.
 * Pure Java with no Bukkit dependency.
 */
public final class Bars {
    public static final char FILLED = '█';
    public static final char EMPTY = '░';

    private Bars() {}

    public static double clampRatio(double ratio) {
        if (!Double.isFinite(ratio)) return 0.0;
        return Math.max(0.0, Math.min(1.0, ratio));
    }

    /**
     * Picks the semantic hex color for a completion/health ratio:
     * < 0.30 -> blood, < 0.70 -> warn, >= 0.70 -> rad.
     */
    public static String colorForRatio(double ratio) {
        double r = clampRatio(ratio);
        if (r < 0.30) return Theme.blood();
        if (r < 0.70) return Theme.warn();
        return Theme.rad();
    }

    /**
     * Returns a MiniMessage-formatted bar with percentage, e.g.:
     * "<#9BE15D>██████</#9BE15D><#8A8D91>░░░░</#8A8D91> <white>60%</white>"
     */
    public static String miniBar(double ratio, int length) {
        int safeLen = Math.max(1, length);
        double r = clampRatio(ratio);
        int filledCount = (int) Math.round(r * safeLen);
        int emptyCount = safeLen - filledCount;
        int pct = (int) Math.round(r * 100.0);

        String fillColor = colorForRatio(r);
        StringBuilder sb = new StringBuilder();
        if (filledCount > 0) {
            sb.append('<').append(fillColor).append('>')
              .append(String.valueOf(FILLED).repeat(filledCount))
              .append("</").append(fillColor).append('>');
        }
        if (emptyCount > 0) {
            sb.append('<').append(Theme.metal()).append('>')
              .append(String.valueOf(EMPTY).repeat(emptyCount))
              .append("</").append(Theme.metal()).append('>');
        }
        sb.append(" <white>").append(pct).append("%</white>");
        return sb.toString();
    }

    /**
     * Plain-text bar for PlaceholderAPI or console output: "██████░░░░ 60%"
     */
    public static String plainBar(double ratio, int length) {
        int safeLen = Math.max(1, length);
        double r = clampRatio(ratio);
        int filledCount = (int) Math.round(r * safeLen);
        int emptyCount = safeLen - filledCount;
        int pct = (int) Math.round(r * 100.0);
        return String.valueOf(FILLED).repeat(filledCount)
                + String.valueOf(EMPTY).repeat(emptyCount)
                + " " + pct + "%";
    }
}
