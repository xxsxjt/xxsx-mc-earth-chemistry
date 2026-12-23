package com.xxsx.earth.chemistry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class ChemistryV097RegressionTest {
    private static Path moduleRoot() {
        Path p = Path.of("").toAbsolutePath();
        return Files.exists(p.resolve("src/main/java")) ? p : p.resolve("neoforge-26.1.2");
    }

    @Test
    void electrolysisPowerValidationRejectsNonExtractableSinksAndUnderpoweredSources() {
        assertFalse(ChemistryMath.canSupplyElectrolysisPower(true, false, 2400L));
        assertFalse(ChemistryMath.canSupplyElectrolysisPower(false, true, 5000L));
        assertFalse(ChemistryMath.canSupplyElectrolysisPower(true, true, 0L));
        assertFalse(ChemistryMath.canSupplyElectrolysisPower(true, true, 3L));
        assertTrue(ChemistryMath.canSupplyElectrolysisPower(true, true, 4L));
        assertTrue(ChemistryMath.canSupplyElectrolysisPower(true, true, 20000L));
    }

    @Test
    void phClassificationDistillationAndEnthalpyBoundaryMath() {
        assertEquals(ChemistryMath.AcidityClass.STRONG_ACID, ChemistryMath.classifyPh(2.99));
        assertEquals(ChemistryMath.AcidityClass.WEAK_ACID, ChemistryMath.classifyPh(3.0));
        assertEquals(ChemistryMath.AcidityClass.WEAK_ACID, ChemistryMath.classifyPh(6.39));
        assertEquals(ChemistryMath.AcidityClass.NEUTRAL, ChemistryMath.classifyPh(6.4));
        assertEquals(ChemistryMath.AcidityClass.NEUTRAL, ChemistryMath.classifyPh(7.6));
        assertEquals(ChemistryMath.AcidityClass.WEAK_ALKALI, ChemistryMath.classifyPh(7.61));
        assertEquals(ChemistryMath.AcidityClass.WEAK_ALKALI, ChemistryMath.classifyPh(11.0));
        assertEquals(ChemistryMath.AcidityClass.STRONG_ALKALI, ChemistryMath.classifyPh(11.01));

        assertEquals(0.0, ChemistryMath.distillationEfficiency(99.9));
        assertEquals(0.0, ChemistryMath.distillationEfficiency(100.0));
        assertEquals(0.5, ChemistryMath.distillationEfficiency(350.0));
        assertEquals(1.0, ChemistryMath.distillationEfficiency(600.0));
        assertEquals(1.0, ChemistryMath.distillationEfficiency(1350.0));

        assertEquals(5, ChemistryMath.computeRefiningYield(true, 100.0, true));
        assertEquals(2, ChemistryMath.computeRefiningYield(false, 25.0, false));
        assertEquals(0.0, ChemistryMath.neutralizationEnthalpyKj(-1.0, 2.0));
        assertEquals(114.6, ChemistryMath.neutralizationEnthalpyKj(2.0, 5.0));
    }

    @Test
    void recipeCatalogSlotAcceptanceAndMatchingRulesAreStrict() {
        assertTrue(ChemistryRecipeCatalog.acceptsSlot(MachineKind.DISTILLATION_COLUMN, 0, "minecraft:water_bucket"));
        assertFalse(ChemistryRecipeCatalog.acceptsSlot(MachineKind.DISTILLATION_COLUMN, 1, "minecraft:copper_ingot"));
        assertFalse(ChemistryRecipeCatalog.acceptsSlot(MachineKind.DISTILLATION_COLUMN, 2, ChemistryRecipeCatalog.CATALYST_CRYSTAL_ID));

        assertTrue(ChemistryRecipeCatalog.acceptsSlot(MachineKind.ELECTROLYSIS_CELL, 1, ChemistryRecipeCatalog.GALVANIC_CELL_ID));
        assertTrue(ChemistryRecipeCatalog.acceptsSlot(MachineKind.ELECTROLYSIS_CELL, 1, ChemistryRecipeCatalog.ELECTRODE_COPPER_ID));
        assertFalse(ChemistryRecipeCatalog.acceptsSlot(MachineKind.ELECTROLYSIS_CELL, 2, ChemistryRecipeCatalog.CATALYST_CRYSTAL_ID));

        assertTrue(ChemistryRecipeCatalog.acceptsSlot(MachineKind.LEACHING_VAT, 2, ChemistryRecipeCatalog.CATALYST_CRYSTAL_ID));
        assertFalse(ChemistryRecipeCatalog.acceptsSlot(MachineKind.LAB_BENCH, 2, ChemistryRecipeCatalog.CATALYST_CRYSTAL_ID));
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LAB_BENCH, null, "").isEmpty());
        assertTrue(ChemistryRecipeCatalog.findMatch(MachineKind.LEACHING_VAT, "minecraft:raw_iron", "earth_chemistry:acid_flask").isPresent());
    }

    @Test
    void consumableItemsCacheCooldownItemBeforeShrinkingOrBreakingStack() throws IOException {
        String src = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/chemistry/ChemistryItems.java"),
                StandardCharsets.UTF_8);
        String[] lines = src.split("\\R");
        int cooldownCount = 0;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains(".addCooldown(")) {
                cooldownCount++;
                assertTrue(lines[i].contains("addCooldown(cooldownItem,"),
                        "Line " + (i + 1) + " must pass cached cooldownItem to addCooldown()");
                int windowStart = Math.max(0, i - 10);
                int cacheLine = -1;
                int consumeLine = -1;
                for (int j = windowStart; j < i; j++) {
                    if (lines[j].contains("ItemStack cooldownItem = ") && lines[j].contains(".copyWithCount(1);")) {
                        cacheLine = j;
                    }
                    if (lines[j].contains(".shrink(1)") || lines[j].contains(".hurtAndBreak(")) {
                        consumeLine = j;
                    }
                }
                assertTrue(cacheLine >= 0, "Missing cached cooldownItem before addCooldown at line " + (i + 1));
                assertTrue(consumeLine > cacheLine,
                        "cooldownItem must be cached before shrink/hurtAndBreak near line " + (i + 1));
            }
        }
        assertEquals(8, cooldownCount, "Expected all 8 consumable/breakable cooldown sites in ChemistryItems.java");
    }

    @Test
    void blocksAndBlockEntitiesCarryV097RegressionFixes() throws IOException {
        String blocks = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/chemistry/ChemistryBlocks.java"),
                StandardCharsets.UTF_8);
        assertTrue(blocks.contains("if (adjBe instanceof EnergyStorage es) {"),
                "EnergyStorage blocks must be handled in a dedicated branch");
        assertTrue(blocks.contains("ChemistryMath.canSupplyElectrolysisPower("),
                "hasAdjacentElectricPower must gate on ChemistryMath.canSupplyElectrolysisPower");
        assertTrue(blocks.contains("es.extract(ChemistryMath.ELECTROLYSIS_EOU_PER_TICK, false) >= ChemistryMath.ELECTROLYSIS_EOU_PER_TICK"),
                "hasAdjacentElectricPower must require full 4 EOU extraction when consume == true");
        int esStart = blocks.indexOf("if (adjBe instanceof EnergyStorage es) {");
        int fallbackStart = blocks.indexOf("adjId.contains(\"capacitor_cell\")");
        assertTrue(esStart > 0 && fallbackStart > esStart);
        String esBranch = blocks.substring(esStart, fallbackStart);
        assertTrue(esBranch.contains("continue;"),
                "EnergyStorage branch must continue; and never fall through to block-name fallback");

        String be = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/chemistry/ChemistryBlockEntities.java"),
                StandardCharsets.UTF_8);
        assertEquals(2, be.split("vaporPressure = Math\\.max\\(0, vaporPressure - 2\\);\\R\\s*dirty = true;", -1).length - 1,
                "Both idle and unheated vaporPressure decay branches must set dirty = true");
    }
}
