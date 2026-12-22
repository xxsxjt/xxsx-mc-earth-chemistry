package com.xxsx.earth.chemistry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

final class ChemistryV096QualityPassTest {
    private static final Pattern MC_FORMAT = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");

    private static Path moduleRoot() {
        Path p = Path.of("").toAbsolutePath();
        return Files.exists(p.resolve("src/main/java")) ? p : p.resolve("neoforge-26.1.2");
    }

    @Test
    void worldlyContainerRejectsBottomInsertionAndGuideButtonIs16x16() throws IOException {
        String be = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/chemistry/ChemistryBlockEntities.java"),
                StandardCharsets.UTF_8);
        assertTrue(be.contains("return dir != Direction.DOWN && canPlaceItem(slot, stack);"),
                "canPlaceItemThroughFace must reject Direction.DOWN");

        String scr = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/chemistry/client/ChemistryMachineScreen.java"),
                StandardCharsets.UTF_8);
        assertTrue(scr.contains(".bounds(this.leftPos + 154, this.topPos + 3, 16, 16)"),
                "ChemistryMachineScreen [?] button must be 16x16");
    }

    @Test
    void langFilesHaveValidMinecraftFormatSpecifiersAndPlaceholderParity() throws IOException {
        JsonObject en = JsonParser.parseString(Files.readString(
                moduleRoot().resolve("src/main/resources/assets/earth_chemistry/lang/en_us.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(Files.readString(
                moduleRoot().resolve("src/main/resources/assets/earth_chemistry/lang/zh_cn.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(en.keySet(), zh.keySet());
        for (Map.Entry<String, JsonElement> e : en.entrySet()) {
            String k = e.getKey();
            assertEquals(validateMcFormat(k, "en_us", e.getValue().getAsString()),
                    validateMcFormat(k, "zh_cn", zh.get(k).getAsString()),
                    "Placeholder count mismatch for " + k);
        }
    }

    private static int validateMcFormat(String key, String lang, String val) {
        Matcher m = MC_FORMAT.matcher(val);
        int idx = 0, max = 0;
        while (m.find()) {
            String pos = m.group(1);
            String spec = m.group(2);
            if ("%".equals(spec)) continue;
            assertEquals("s", spec, "Invalid MC specifier '" + m.group(0) + "' in " + lang + " " + key);
            if (pos != null) max = Math.max(max, Integer.parseInt(pos));
            else max = Math.max(max, ++idx);
        }
        return max;
    }
}
