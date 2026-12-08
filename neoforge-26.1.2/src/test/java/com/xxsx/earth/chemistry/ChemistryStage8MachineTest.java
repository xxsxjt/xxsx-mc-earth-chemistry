package com.xxsx.earth.chemistry;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChemistryStage8MachineTest {

    @Test
    void leachingYieldRequiresAcidAndCatalystBoost() {
        assertEquals(0, ChemistryMath.computeLeachingYield(false, false));
        assertEquals(0, ChemistryMath.computeLeachingYield(false, true));
        assertEquals(2, ChemistryMath.computeLeachingYield(true, false));
        assertEquals(3, ChemistryMath.computeLeachingYield(true, true));
    }

    @Test
    void metalSpecificSmeltingAndBlastingRecipesExistAndNoShortcutRecipes() throws Exception {
        Path res = Path.of("src/main/resources");
        assertTrue(Files.exists(res.resolve("data/earth_chemistry/recipe/smelt_purified_copper.json")));
        assertTrue(Files.exists(res.resolve("data/earth_chemistry/recipe/blast_purified_copper.json")));
        assertTrue(Files.exists(res.resolve("data/earth_chemistry/recipe/smelt_purified_gold.json")));
        assertTrue(Files.exists(res.resolve("data/earth_chemistry/recipe/blast_purified_gold.json")));
        assertTrue(Files.exists(res.resolve("data/earth_chemistry/recipe/smelt_purified_iron.json")));
        assertTrue(Files.exists(res.resolve("data/earth_chemistry/recipe/blast_purified_iron.json")));

        // Stage 10 §7.2: neutralizing_salve moved out of 3x3 wooden table into Lab Bench GUI
        assertFalse(Files.exists(res.resolve("data/earth_chemistry/recipe/neutralizing_salve.json")));
        assertTrue(ChemistryRecipeCatalog.findMatch(
                ChemistryRecipeCatalog.MachineKind.LAB_BENCH,
                "earth_chemistry:alkali_salt",
                "minecraft:honey_bottle").isPresent());

        assertFalse(Files.exists(res.resolve("data/earth_chemistry/recipe/catalyst_glowstone.json")));
        String litmus = Files.readString(res.resolve("data/earth_chemistry/recipe/litmus_strip.json"));
        assertTrue(litmus.contains("beetroot"));
        assertFalse(litmus.contains("redstone"));
    }
}
