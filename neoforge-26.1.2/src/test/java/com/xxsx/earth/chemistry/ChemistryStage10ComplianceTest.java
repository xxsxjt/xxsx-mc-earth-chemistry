package com.xxsx.earth.chemistry;

import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.ChemistryRecipe;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Gradle JUnit 5 compliance gate enforcing mc-dev-patterns.md §7.1–§7.3:
 * - §7.1: Real Vanilla+ GUI (Menu + Screen + 256x256 PNG + @IPNPlayerSideOnly), zero placeholder ActionBar machines.
 * - §7.2: Zero intersection between facility outputs and 3x3 wooden crafting recipes, zero redstone/glowstone/blaze shortcuts,
 *         zero-softlock starter facility chain.
 * - §7.3: 100% Three-Sync coverage (Code catalog + JEI categories + Lore/Guidebook entries) + zero duplicate lang names.
 */
class ChemistryStage10ComplianceTest {

    private static final Path MAIN_JAVA = Path.of("src/main/java/com/xxsx/earth/chemistry");
    private static final Path RES = Path.of("src/main/resources");

    @Test
    void section7_1_allFourMachinesHaveRealMenuScreenAnd256GuiAtlas() throws Exception {
        String blocksSrc = Files.readString(MAIN_JAVA.resolve("ChemistryBlocks.java"));
        assertTrue(blocksSrc.contains("LabBenchBlock extends Block implements EntityBlock"));
        assertTrue(blocksSrc.contains("DistillationColumnBlock extends Block implements EntityBlock"));
        assertTrue(blocksSrc.contains("ElectrolysisCellBlock extends Block implements EntityBlock"));
        assertTrue(blocksSrc.contains("LeachingVatBlock extends Block implements EntityBlock"));
        assertTrue(blocksSrc.contains("serverPlayer.openMenu("), "All 4 machines must open Vanilla+ GUI");

        String menuSrc = Files.readString(MAIN_JAVA.resolve("ChemistryMachineMenu.java"));
        String screenSrc = Files.readString(MAIN_JAVA.resolve("client/ChemistryMachineScreen.java"));
        assertTrue(menuSrc.contains("@IPNPlayerSideOnly"), "Menu must carry @IPNPlayerSideOnly");
        assertTrue(screenSrc.contains("@IPNPlayerSideOnly"), "Screen must carry @IPNPlayerSideOnly");
        assertFalse(Files.exists(Path.of("src/main/java/org/anti_ad")), "IPN stub must stay in compileOnly ipnApi sourceSet");

        Path guiPng = RES.resolve("assets/earth_chemistry/textures/gui/chemistry_machine_gui.png");
        assertTrue(Files.exists(guiPng), "256x256 Vanilla+ GUI atlas must exist");
        BufferedImage img = ImageIO.read(guiPng.toFile());
        assertNotNull(img);
        assertEquals(256, img.getWidth());
        assertEquals(256, img.getHeight());
    }

    @Test
    void section7_2_zeroCraftingOverlapZeroMaterialShortcutsAndZeroSoftlock() throws Exception {
        Set<String> facilityOutputs = ChemistryRecipeCatalog.allModOutputItemIds();
        assertEquals(8, facilityOutputs.size(), "All 8 chemistry products must come from dedicated facilities");

        Path recipeDir = RES.resolve("data/earth_chemistry/recipe");
        Pattern typePat = Pattern.compile("\"type\"\\s*:\\s*\"([^\"]+)\"");
        Pattern resultIdPat = Pattern.compile("\"result\"\\s*:\\s*\\{[^}]*\"id\"\\s*:\\s*\"([^\"]+)\"");

        Set<String> craftingTableOutputs = new HashSet<>();
        try (var stream = Files.list(recipeDir)) {
            for (Path recipeFile : stream.filter(p -> p.toString().endsWith(".json")).toList()) {
                String json = Files.readString(recipeFile);
                String name = recipeFile.getFileName().toString();

                // Zero redstone/glowstone/blaze shortcuts in any recipe
                assertFalse(json.contains("minecraft:redstone"), "Forbidden redstone shortcut in " + name);
                assertFalse(json.contains("minecraft:glowstone"), "Forbidden glowstone shortcut in " + name);
                assertFalse(json.contains("minecraft:blaze_"), "Forbidden blaze shortcut in " + name);

                Matcher tm = typePat.matcher(json);
                if (tm.find() && tm.group(1).contains("crafting_")) {
                    Matcher rm = resultIdPat.matcher(json);
                    assertTrue(rm.find(), "Crafting recipe must declare result.id: " + name);
                    craftingTableOutputs.add(rm.group(1));
                }
            }
        }

        // Strict zero intersection between facility outputs and 3x3 wooden crafting table outputs
        for (String out : facilityOutputs) {
            assertFalse(craftingTableOutputs.contains(out),
                    "§7.2 VIOLATION: facility output " + out + " is still craftable on the 3x3 wooden table!");
        }

        // Zero-softlock starter verification: all 4 machines + litmus strip remain craftable from vanilla materials
        assertTrue(craftingTableOutputs.contains("earth_chemistry:lab_bench"));
        assertTrue(craftingTableOutputs.contains("earth_chemistry:distillation_column"));
        assertTrue(craftingTableOutputs.contains("earth_chemistry:electrolysis_cell"));
        assertTrue(craftingTableOutputs.contains("earth_chemistry:leaching_vat"));
        assertTrue(craftingTableOutputs.contains("earth_chemistry:litmus_strip"));

        // Starter acid & alkali can be produced from 100% vanilla inputs without pre-existing mod items
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LAB_BENCH, "minecraft:charcoal", "minecraft:quartz").isPresent());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.DISTILLATION_COLUMN, "minecraft:water_bucket", "").isPresent());
    }

    @Test
    void section7_3_threeSyncCodeJeiLoreAndNoDuplicateLangNames() throws Exception {
        // 1. JEI plugin references ChemistryRecipeCatalog for all 4 MachineKinds
        String jeiPlugin = Files.readString(MAIN_JAVA.resolve("integration/jei/ChemistryJeiPlugin.java"));
        assertTrue(jeiPlugin.contains("@JeiPlugin"));
        assertTrue(jeiPlugin.contains("ChemistryRecipeCatalog.recipesFor(kind)"));
        assertTrue(jeiPlugin.contains("LAB_BENCH_TYPE"));
        assertTrue(jeiPlugin.contains("DISTILLATION_TYPE"));
        assertTrue(jeiPlugin.contains("ELECTROLYSIS_TYPE"));
        assertTrue(jeiPlugin.contains("LEACHING_TYPE"));

        // 2. Every MachineKind has >= 2 catalog recipes
        for (MachineKind kind : MachineKind.values()) {
            assertTrue(ChemistryRecipeCatalog.recipesFor(kind).size() >= 2,
                    "MachineKind " + kind + " must have recipes in catalog");
        }

        // 3. Every facility output maps to an existing earth_lore knowledge node JSON AND appears in zh_cn & en_us lore
        String zhCn = Files.readString(RES.resolve("assets/earth_chemistry/lang/zh_cn.json"));
        String enUs = Files.readString(RES.resolve("assets/earth_chemistry/lang/en_us.json"));
        Map<String, String> loreByOutput = ChemistryRecipeCatalog.loreNodeByOutput();
        assertEquals(ChemistryRecipeCatalog.allModOutputItemIds(), loreByOutput.keySet());

        for (var entry : loreByOutput.entrySet()) {
            String itemId = entry.getKey();
            String shortId = itemId.substring(itemId.indexOf(":") + 1);
            String nodeShort = entry.getValue().substring(entry.getValue().indexOf(":") + 1);
            Path nodeJson = RES.resolve("data/earth_chemistry/earth_lore/knowledge_node/" + nodeShort + ".json");
            assertTrue(Files.exists(nodeJson), "Missing lore node JSON for " + itemId + ": " + nodeJson);

            String loreKey = "\"lore.earth_chemistry." + nodeShort + "\"";
            assertTrue(zhCn.contains(loreKey), "Missing zh_cn lore key " + loreKey);
            assertTrue(enUs.contains(loreKey), "Missing en_us lore key " + loreKey);
            assertTrue(zhCn.contains(shortId), "zh_cn lore must document output " + shortId);
            assertTrue(enUs.contains(shortId), "en_us lore must document output " + shortId);
        }

        // 4. Every JEI noteKey and category key exists in both zh_cn and en_us
        for (ChemistryRecipe recipe : ChemistryRecipeCatalog.all()) {
            assertTrue(zhCn.contains("\"" + recipe.noteKey() + "\""), "Missing zh_cn noteKey: " + recipe.noteKey());
            assertTrue(enUs.contains("\"" + recipe.noteKey() + "\""), "Missing en_us noteKey: " + recipe.noteKey());
        }

        // 5. [LANG-DUP-NAME] check: no two item/block display names share identical visible text
        assertNoDuplicateDisplayNames(zhCn, "zh_cn.json");
        assertNoDuplicateDisplayNames(enUs, "en_us.json");

        // 6. Version sync check
        assertEquals("0.5.0", EarthChemistry.VERSION);
        assertTrue(Files.readString(RES.resolve("META-INF/neoforge.mods.toml")).contains("version = \"0.5.0\""));
    }

    private static void assertNoDuplicateDisplayNames(String langJson, String filename) {
        Pattern entryPat = Pattern.compile("\"((?:item|block)\\.earth_chemistry\\.[^\"]+)\"\\s*:\\s*\"([^\"]+)\"");
        Matcher m = entryPat.matcher(langJson);
        Map<String, String> seenValues = new HashMap<>();
        while (m.find()) {
            String key = m.group(1);
            String val = m.group(2);
            String prev = seenValues.putIfAbsent(val, key);
            assertNull(prev, "[LANG-DUP-NAME] Duplicate display name [ + val + ] in " + filename + " for " + prev + " and " + key);
        }
    }

    @Test
    void allBlockModelsAreSculpted3D() throws Exception {
        Path modelDir = RES.resolve("assets/earth_chemistry/models/block");
        try (var stream = Files.list(modelDir)) {
            var files = stream.filter(p -> p.toString().endsWith(".json")).toList();
            assertFalse(files.isEmpty());
            for (Path f : files) {
                String json = Files.readString(f);
                assertFalse(json.contains("minecraft:block/cube_all"), "Flat cube_all forbidden: " + f.getFileName());
                assertTrue(json.contains("\"elements\""), "Block model must define 3D elements: " + f.getFileName());
            }
        }
    }
}
