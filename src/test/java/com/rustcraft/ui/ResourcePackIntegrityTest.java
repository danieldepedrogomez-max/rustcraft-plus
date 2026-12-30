package com.rustcraft.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies integrity of the bundled Minecraft 26.2 resourcepack/ source tree:
 * - pack.mcmeta & pack.png present and valid
 * - Every CustomModelData ID in CustomModelIds has a dispatch threshold
 * - Every referenced rustcraft model, PNG texture, font bitmap, and Ogg Vorbis sound exists with valid magic bytes
 */
class ResourcePackIntegrityTest {
    private static final Path RP_ROOT = Path.of("resourcepack");
    private static final Path ASSETS_MC_ITEMS = RP_ROOT.resolve("assets/minecraft/items");
    private static final Path ASSETS_RC = RP_ROOT.resolve("assets/rustcraft");

    @Test
    void packMetadataAndIconExistAndAreValid() throws IOException {
        Path mcmeta = RP_ROOT.resolve("pack.mcmeta");
        Path icon = RP_ROOT.resolve("pack.png");

        assertThat(mcmeta).exists();
        assertThat(icon).exists();
        assertPngHeader(icon);

        String content = Files.readString(mcmeta, StandardCharsets.UTF_8);
        assertThat(content).contains("\"pack_format\": 88");
        assertThat(content).contains("\"min_format\"");
        assertThat(content).contains("\"max_format\"");
        assertBalancedJson(mcmeta, content);
    }

    @Test
    void allCustomModelIdsAreDispatchedAndModelsExist() throws IOException {
        Set<Integer> dispatchedThresholds = new HashSet<>();
        Set<String> referencedModels = new HashSet<>();

        Pattern thresholdPat = Pattern.compile("\"threshold\"\\s*:\\s*(\\d+)(?:\\.0)?");
        Pattern modelPat = Pattern.compile("\"model\"\\s*:\\s*\"rustcraft:([^\"]+)\"");

        try (Stream<Path> files = Files.list(ASSETS_MC_ITEMS)) {
            List<Path> jsonFiles = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertThat(jsonFiles.size()).isGreaterThanOrEqualTo(6);

            for (Path file : jsonFiles) {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                assertBalancedJson(file, content);

                Matcher tm = thresholdPat.matcher(content);
                while (tm.find()) {
                    dispatchedThresholds.add(Integer.parseInt(tm.group(1)));
                }
                Matcher mm = modelPat.matcher(content);
                while (mm.find()) {
                    referencedModels.add(mm.group(1));
                }
            }
        }

        // Every CustomModelId defined in Java must be dispatched in assets/minecraft/items/
        for (int cmd : CustomModelIds.allModelIds()) {
            assertThat(dispatchedThresholds).as("CMD %d must be dispatched in items/*.json", cmd).contains(cmd);
        }

        // Every referenced rustcraft model must exist and its textures must be valid PNGs
        Pattern texPat = Pattern.compile("\"rustcraft:((?:item|block)/[^\"]+)\"");
        for (String modelRef : referencedModels) {
            Path modelFile = ASSETS_RC.resolve("models").resolve(modelRef + ".json");
            assertThat(modelFile).as("Model file must exist for rustcraft:%s", modelRef).exists();
            String content = Files.readString(modelFile, StandardCharsets.UTF_8);
            assertBalancedJson(modelFile, content);

            Matcher tx = texPat.matcher(content);
            int texCount = 0;
            while (tx.find()) {
                texCount++;
                Path png = ASSETS_RC.resolve("textures").resolve(tx.group(1) + ".png");
                assertThat(png).as("Texture must exist for rustcraft:%s", tx.group(1)).exists();
                assertPngHeader(png);
            }
            assertThat(texCount).as("Model %s must reference at least 1 rustcraft texture", modelRef).isGreaterThan(0);
        }
    }

    @Test
    void fontIconsAndSoundsExistWithValidBinaryHeaders() throws IOException {
        // Font icons
        Path fontJson = ASSETS_RC.resolve("font/icons.json");
        assertThat(fontJson).exists();
        String fontContent = Files.readString(fontJson, StandardCharsets.UTF_8);
        assertBalancedJson(fontJson, fontContent);

        Matcher fontTex = Pattern.compile("\"rustcraft:(font/[^\"]+\\.png)\"").matcher(fontContent);
        int iconCount = 0;
        while (fontTex.find()) {
            iconCount++;
            Path png = ASSETS_RC.resolve("textures").resolve(fontTex.group(1));
            assertThat(png).exists();
            assertPngHeader(png);
        }
        assertThat(iconCount).isEqualTo(6);

        // Sounds
        Path soundsJson = ASSETS_RC.resolve("sounds.json");
        assertThat(soundsJson).exists();
        String soundsContent = Files.readString(soundsJson, StandardCharsets.UTF_8);
        assertBalancedJson(soundsJson, soundsContent);

        Matcher soundName = Pattern.compile("\"name\"\\s*:\\s*\"rustcraft:([^\"]+)\"").matcher(soundsContent);
        int soundCount = 0;
        while (soundName.find()) {
            soundCount++;
            Path ogg = ASSETS_RC.resolve("sounds").resolve(soundName.group(1) + ".ogg");
            assertThat(ogg).as("OGG audio must exist for rustcraft:%s", soundName.group(1)).exists();
            byte[] bytes = Files.readAllBytes(ogg);
            assertThat(bytes.length).isGreaterThan(100);
            assertThat(new String(bytes, 0, 4, StandardCharsets.US_ASCII))
                    .as("Sound %s must be valid Ogg Vorbis (OggS header)", ogg.getFileName())
                    .isEqualTo("OggS");
        }
        assertThat(soundCount).isEqualTo(6);
    }

    @Test
    void customArmorEquipmentAndLayersExistAndAreValid() throws IOException {
        for (String setName : List.of("hazmat", "scrap", "power_t60", "vault_suit", "outlaw", "arctic_suit", "roadsign")) {
            Path eqJson = ASSETS_RC.resolve("equipment").resolve(setName + ".json");
            assertThat(eqJson).as("Equipment JSON for %s", setName).exists();
            String content = Files.readString(eqJson, StandardCharsets.UTF_8);
            assertBalancedJson(eqJson, content);
            assertThat(content).contains("\"rustcraft:" + setName + "\"");

            for (String layer : List.of("humanoid", "humanoid_leggings")) {
                Path png = ASSETS_RC.resolve("textures/entity/equipment").resolve(layer).resolve(setName + ".png");
                assertThat(png).as("Armor layer %s/%s.png", layer, setName).exists();
                assertPngHeader(png);
            }
        }
    }

    private void assertPngHeader(Path png) throws IOException {
        byte[] bytes = Files.readAllBytes(png);
        assertThat(bytes.length).isGreaterThan(24);
        assertThat(bytes[0]).isEqualTo((byte) 0x89);
        assertThat(bytes[1]).isEqualTo((byte) 'P');
        assertThat(bytes[2]).isEqualTo((byte) 'N');
        assertThat(bytes[3]).isEqualTo((byte) 'G');
    }

    private void assertBalancedJson(Path path, String content) {
        int braces = 0;
        int brackets = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\' && inString) {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (!inString) {
                if (c == '{') braces++;
                else if (c == '}') braces--;
                else if (c == '[') brackets++;
                else if (c == ']') brackets--;
            }
        }
        assertThat(inString).as("Unclosed string in %s", path).isFalse();
        assertThat(braces).as("Unbalanced braces in %s", path).isZero();
        assertThat(brackets).as("Unbalanced brackets in %s", path).isZero();
        assertThat(content).as("No trailing comma before closing brace/bracket in %s", path)
                .doesNotContainPattern(",\\s*[}\\]]");
    }
}
