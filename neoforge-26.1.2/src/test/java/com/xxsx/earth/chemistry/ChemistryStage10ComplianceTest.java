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
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;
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
        assertEquals(11, facilityOutputs.size(), "All 11 chemistry products must come from dedicated facilities");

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
        assertEquals("0.9.5", EarthChemistry.VERSION);
        assertTrue(Files.readString(RES.resolve("META-INF/neoforge.mods.toml")).contains("version = \"0.9.5\""));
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

    @Test
    void v090ProactiveAuditRegressionGuards() throws Exception {
        // 1. Missing BER texture fixed -> chemistry_bubble_glow.png exists, 32x32, transparent perimeter
        Path glowPng = RES.resolve("assets/earth_chemistry/textures/misc/chemistry_bubble_glow.png");
        assertTrue(Files.exists(glowPng), "BER glow texture must exist: " + glowPng);
        BufferedImage glow = ImageIO.read(glowPng.toFile());
        assertEquals(32, glow.getWidth());
        assertEquals(32, glow.getHeight());
        for (int i = 0; i < 32; i++) {
            assertEquals(0, (glow.getRGB(i, 0) >>> 24), "Top edge must be transparent");
            assertEquals(0, (glow.getRGB(i, 31) >>> 24), "Bottom edge must be transparent");
            assertEquals(0, (glow.getRGB(0, i) >>> 24), "Left edge must be transparent");
            assertEquals(0, (glow.getRGB(31, i) >>> 24), "Right edge must be transparent");
        }
        String berSrc = Files.readString(MAIN_JAVA.resolve("client/ChemistryBlockEntityRenderer.java"));
        assertTrue(berSrc.contains("textures/misc/chemistry_bubble_glow.png"));
        assertFalse(berSrc.contains("leaching_vat_acid.png"), "Must not reference missing texture");

        // 2. All 3 new v0.9.0 items have 16x16 sprites + items/*.json + models/item/*.json
        for (String id : Set.of("thermite_charge", "superphosphate_fertilizer", "galvanic_cell")) {
            Path png = RES.resolve("assets/earth_chemistry/textures/item/" + id + ".png");
            assertTrue(Files.exists(png), "Missing item texture: " + id);
            BufferedImage img = ImageIO.read(png.toFile());
            assertEquals(16, img.getWidth(), "Item texture must be 16px: " + id);
            assertEquals(16, img.getHeight(), "Item texture must be 16px: " + id);
            assertTrue(Files.exists(RES.resolve("assets/earth_chemistry/items/" + id + ".json")));
            assertTrue(Files.exists(RES.resolve("assets/earth_chemistry/models/item/" + id + ".json")));
        }

        // 3. No idle EOU power drain + honest LIT/heat_level thermal checks
        String blocksSrc = Files.readString(MAIN_JAVA.resolve("ChemistryBlocks.java"));
        assertTrue(blocksSrc.contains("BlockStateProperties.LIT"), "Must check LIT on campfires/furnaces");
        assertTrue(blocksSrc.contains("heat_level"), "Must check heat_level on forge_hearth");
        assertTrue(blocksSrc.contains("hasAdjacentElectricPower(Level level, BlockPos pos, boolean consume)"));
        String beSrc = Files.readString(MAIN_JAVA.resolve("ChemistryBlockEntities.java"));
        assertTrue(beSrc.contains("hasAdjacentElectricPower(level, pos, false)"), "Idle probe must not drain power");
        assertTrue(beSrc.contains("hasAdjacentElectricPower(level, pos, true)"), "Active run must consume power");

        // 4. Item safety & tooltip honesty guards
        String itemsSrc = Files.readString(MAIN_JAVA.resolve("ChemistryItems.java"));
        assertTrue(itemsSrc.contains("isValidOffensiveTarget"));
        assertTrue(itemsSrc.contains("AbstractVillager"));
        assertTrue(itemsSrc.contains("TamableAnimal"));
        assertTrue(itemsSrc.contains("localizedPhClass"));
        assertFalse(itemsSrc.contains("cls.name(),"), "Must not leak raw enum name into chat/actionbar");

        // 5. Galvanic Cell accepted in Electrolysis Cell Slot 1 & all 7 new survival recipes exist
        assertTrue(ChemistryRecipeCatalog.acceptsSlot(MachineKind.ELECTROLYSIS_CELL, 1, ChemistryRecipeCatalog.GALVANIC_CELL_ID));
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LAB_BENCH, "earth_chemistry:purified_metal_powder", "minecraft:coal").isPresent());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LAB_BENCH, "earth_chemistry:acid_flask", "minecraft:bone_meal").isPresent());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LAB_BENCH, "earth_chemistry:catalyst_crystal", "minecraft:copper_ingot").isPresent());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.DISTILLATION_COLUMN, "minecraft:rotten_flesh", "").isPresent());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.DISTILLATION_COLUMN, "minecraft:sand", "").isPresent());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.ELECTROLYSIS_CELL, "minecraft:ancient_debris", "").isPresent());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LEACHING_VAT, "minecraft:gravel", "earth_chemistry:acid_flask").isPresent());

        // 6. GUI recipe guide, manual assist button, and empty-slot tooltips present
        String screenSrc = Files.readString(MAIN_JAVA.resolve("client/ChemistryMachineScreen.java"));
        assertTrue(screenSrc.contains("drawVisualRecipeBook"));
        assertTrue(screenSrc.contains("g.item("));
        assertTrue(screenSrc.contains("BTN_STIR_ASSIST"));
        assertTrue(screenSrc.contains("screen.earth_chemistry.slot.primary."));

        // 7. 100% EN/ZH lang key parity + all AcidityClass pH keys localized
        String zhCn = Files.readString(RES.resolve("assets/earth_chemistry/lang/zh_cn.json"));
        String enUs = Files.readString(RES.resolve("assets/earth_chemistry/lang/en_us.json"));
        Set<String> zhKeys = extractJsonKeys(zhCn);
        Set<String> enKeys = extractJsonKeys(enUs);
        assertEquals(enKeys, zhKeys, "zh_cn.json and en_us.json must have 100% identical key sets");
        for (ChemistryMath.AcidityClass cls : ChemistryMath.AcidityClass.values()) {
            String key = "ph.earth_chemistry." + cls.name().toLowerCase(Locale.ROOT);
            assertTrue(zhKeys.contains(key), "Missing zh_cn key: " + key);
            assertTrue(enKeys.contains(key), "Missing en_us key: " + key);
        }
    }

    private static Set<String> extractJsonKeys(String json) {
        Pattern p = Pattern.compile("\"([^\"]+)\"\s*:");
        Matcher m = p.matcher(json);
        Set<String> keys = new HashSet<>();
        while (m.find()) keys.add(m.group(1));
        return keys;
    }

    @Test
    void v095DesignFlowCompletenessGuards() throws Exception {
        // 1. WorldlyContainer directional hopper automation restored
        String beSrc = Files.readString(MAIN_JAVA.resolve("ChemistryBlockEntities.java"));
        assertTrue(beSrc.contains("implements WorldlyContainer"), "Chemistry machines must implement WorldlyContainer");
        assertTrue(beSrc.contains("getSlotsForFace"));
        assertTrue(beSrc.contains("DATA_COUNT = 7"));
        assertTrue(beSrc.contains("vaporPressure"));

        // 2. Redstone-torch free infinite electrolysis power exploit eliminated
        String blocksSrc = Files.readString(MAIN_JAVA.resolve("ChemistryBlocks.java"));
        assertFalse(blocksSrc.contains("hasNeighborSignal"), "Bare redstone signal must NOT give free infinite electrolysis power");
        assertTrue(blocksSrc.contains("tryDirectInsert"), "Leaching Vat must support physical in-world pouring/loading");
        assertTrue(blocksSrc.contains("DustParticleOptions"), "Litmus Strip must emit color-coded pH indicator particles");

        // 3. Real ThrownAcidFlask projectile entity + copper oxidation chemistry
        String mainSrc = Files.readString(MAIN_JAVA.resolve("EarthChemistry.java"));
        assertTrue(mainSrc.contains("THROWN_ACID_FLASK"));
        String clientSrc = Files.readString(MAIN_JAVA.resolve("client/EarthChemistryClient.java"));
        assertTrue(clientSrc.contains("ThrownItemRenderer"));
        String projSrc = Files.readString(MAIN_JAVA.resolve("ThrownAcidFlask.java"));
        assertTrue(projSrc.contains("WeatheringCopper"));

        // 4. Day-1 Overworld starter acid (no Nether quartz gate!) + refined_flux real in-mod economy
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LAB_BENCH, "minecraft:coal", "minecraft:water_bucket").isPresent());
        long fluxConsumers = ChemistryRecipeCatalog.all().stream()
                .filter(r -> "earth_chemistry:refined_flux".equals(r.primaryId()) || "earth_chemistry:refined_flux".equals(r.reagentId()))
                .count();
        assertTrue(fluxConsumers >= 3, "refined_flux must have >= 3 real consumption recipes inside earth_chemistry");

        // 5. Advancement progression order fixed (master_chemist requires thermite_charge, not starter acid_flask)
        String masterAdv = Files.readString(RES.resolve("data/earth_chemistry/advancement/chemistry/master_chemist.json"));
        assertTrue(masterAdv.contains("earth_chemistry:thermite_charge"));
        assertFalse(masterAdv.contains("earth_chemistry:acid_flask"));
    }
}
