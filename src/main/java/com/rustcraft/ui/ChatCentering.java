package com.rustcraft.ui;

import java.util.Locale;

/**
 * Pure Java pixel-width calculator and auto-centering helper for Minecraft chat lines
 * formatted with Adventure MiniMessage (zero Bukkit dependency for easy unit testing).
 */
public final class ChatCentering {
    public static final int DEFAULT_CHAT_WIDTH_PX = 276;
    public static final String CENTER_PREFIX = "[center]";

    private ChatCentering() {}

    public static String applyPixelCentering(String miniLine, int chatWidthPx) {
        if (miniLine == null || miniLine.isEmpty()) return "";
        int px = measureMiniMessageWidthPx(miniLine);
        if (px <= 0 || px >= chatWidthPx) return miniLine;
        int spaces = Math.max(0, (chatWidthPx - px) / 2 / 4);
        if (spaces == 0) return miniLine;
        return " ".repeat(spaces) + miniLine;
    }

    /**
     * Computes visual pixel width of a MiniMessage string respecting nested tags inside
     * quoted arguments (e.g. {@code <hover:show_text:'<#F48C06>Tooltip'>}) and {@code <bold>/<b>}.
     */
    public static int measureMiniMessageWidthPx(String miniLine) {
        if (miniLine == null || miniLine.isEmpty()) return 0;
        int width = 0;
        boolean bold = false;
        int len = miniLine.length();
        int i = 0;
        while (i < len) {
            char c = miniLine.charAt(i);
            if (c == '<') {
                int end = findTagEnd(miniLine, i);
                if (end > i) {
                    String tag = miniLine.substring(i, end + 1).toLowerCase(Locale.ROOT);
                    if (tag.equals("<bold>") || tag.equals("<b>")) {
                        bold = true;
                    } else if (tag.equals("</bold>") || tag.equals("</b>") || tag.equals("<reset>")) {
                        bold = false;
                    }
                    i = end + 1;
                    continue;
                }
            }
            int cw = charPixelWidth(c);
            width += cw;
            if (bold && c != ' ' && cw < 9) {
                width += 1;
            }
            i++;
        }
        return width;
    }

    private static int findTagEnd(String s, int start) {
        boolean inSingle = false;
        boolean inDouble = false;
        for (int j = start + 1; j < s.length(); j++) {
            char ch = s.charAt(j);
            if (ch == '\\' && (inSingle || inDouble)) {
                j++;
                continue;
            }
            if (ch == '\'' && !inDouble) {
                inSingle = !inSingle;
            } else if (ch == '"' && !inSingle) {
                inDouble = !inDouble;
            } else if (ch == '>' && !inSingle && !inDouble) {
                return j;
            }
        }
        return -1;
    }

    private static int charPixelWidth(char c) {
        if (c >= '\uE000' && c <= '\uF8FF') return 11;
        return switch (c) {
            case 'i', '!', '.', ',', ':', ';', '|', '¡' -> 2;
            case 'l', '\'', '`', 'í', 'Í' -> 3;
            case ' ', 'I', 't', '[', ']', '"', '·', '▸' -> 4;
            case 'f', 'k', '(', ')', '{', '}', '<', '>', '*' -> 5;
            case '@', '~', '★', '✔', '⚑', '⛏', '⚡' -> 7;
            default -> 6;
        };
    }
}
