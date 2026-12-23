package com.rustcraft.ui;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LocalizationParityTest {

    @Test
    void spanishAndEnglishHaveFullKeyParityAndNonEmptyValues() throws IOException {
        InputStream stream = getClass().getClassLoader().getResourceAsStream("languages.yml");
        assertThat(stream).as("languages.yml must be present on classpath").isNotNull();

        Map<String, Map<String, String>> sections = parseTopLevelYaml(stream);
        assertThat(sections).containsKeys("es", "en");

        Map<String, String> es = sections.get("es");
        Map<String, String> en = sections.get("en");

        assertThat(es).isNotEmpty();
        assertThat(en.keySet()).as("EN keys must match ES keys 1:1").containsExactlyInAnyOrderElementsOf(es.keySet());

        for (Map.Entry<String, String> entry : es.entrySet()) {
            assertThat(entry.getValue()).as("es.%s must not be blank", entry.getKey()).isNotBlank();
            assertThat(en.get(entry.getKey())).as("en.%s must not be blank", entry.getKey()).isNotBlank();
        }
    }

    private Map<String, Map<String, String>> parseTopLevelYaml(InputStream stream) throws IOException {
        Map<String, Map<String, String>> result = new LinkedHashMap<>();
        String currentLang = null;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;

                if (!line.startsWith(" ") && trimmed.endsWith(":")) {
                    currentLang = trimmed.substring(0, trimmed.length() - 1).trim();
                    result.computeIfAbsent(currentLang, k -> new LinkedHashMap<>());
                } else if (currentLang != null && line.startsWith("  ")) {
                    int colonIdx = trimmed.indexOf(':');
                    if (colonIdx > 0) {
                        String key = trimmed.substring(0, colonIdx).trim();
                        String val = trimmed.substring(colonIdx + 1).trim();
                        if (val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2) {
                            val = val.substring(1, val.length() - 1);
                        }
                        result.get(currentLang).put(key, val);
                    }
                }
            }
        }
        return result;
    }
}
