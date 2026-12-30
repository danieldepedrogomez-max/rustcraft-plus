package com.rustcraft.service;

import com.rustcraft.ui.ChatCentering;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnnouncementServiceTest {

    @Test
    void pixelCenteringIgnoresMiniMessageTagsAndAccountsForBold() {
        String plain = "<#F48C06>NORMAS</#F48C06>";
        String bold = "<#F48C06><bold>NORMAS</bold></#F48C06>";

        int plainW = ChatCentering.measureMiniMessageWidthPx(plain);
        int boldW = ChatCentering.measureMiniMessageWidthPx(bold);

        assertThat(plainW).isEqualTo(36);
        assertThat(boldW).isEqualTo(42);

        String centered = ChatCentering.applyPixelCentering(bold, ChatCentering.DEFAULT_CHAT_WIDTH_PX);
        assertThat(centered).startsWith(" ".repeat((ChatCentering.DEFAULT_CHAT_WIDTH_PX - 42) / 2 / 4));
        assertThat(centered.trim()).isEqualTo(bold);

        String withHover = "<hover:show_text:'<#F48C06>Click aquí'><#F48C06>MENU</#F48C06></hover>";
        assertThat(ChatCentering.measureMiniMessageWidthPx(withHover)).isEqualTo(24);
    }

    @Test
    void bundledAnnouncementsYamlHasAllSectionsAndCenteredLinesFitChatWidth() throws IOException {
        Path ymlPath = Path.of("src/main/resources/announcements.yml");
        assertThat(ymlPath).exists();
        List<String> lines = Files.readAllLines(ymlPath, StandardCharsets.UTF_8);
        String full = String.join("\n", lines);

        for (String expected : List.of("welcome:", "periodic:", "normas:", "trabajos:", "clanes:", "tops:", "comercio:", "voz:", "ayuda:", "redes:", "store-purchase:", "custom-event:", "server-links:", "discord:", "tienda:", "guia:", "mods:", "soporte:")) {
            assertThat(full).contains(expected);
        }

        int centeredCount = 0;
        for (String raw : lines) {
            String trimmed = raw.trim();
            if (trimmed.startsWith("- \"[center]")) {
                centeredCount++;
                String inner = trimmed.substring("- \"[center]".length(), trimmed.length() - 1);
                int w = ChatCentering.measureMiniMessageWidthPx(inner);
                assertThat(w)
                        .as("Centered announcement line must fit in 312px chat width: %s", inner)
                        .isLessThanOrEqualTo(ChatCentering.DEFAULT_CHAT_WIDTH_PX);
            }
        }
        assertThat(centeredCount).isGreaterThanOrEqualTo(25);
    }
}
