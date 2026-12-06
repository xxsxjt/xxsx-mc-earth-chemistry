package com.xxsx.earth.chemistry;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChemistryStage8MachineTest {
    @Test
    void leachingYieldRequiresAcidAndBoostsWithCatalyst() {
        assertEquals(0, ChemistryMath.computeLeachingYield(false, false));
        assertEquals(2, ChemistryMath.computeLeachingYield(true, false));
        assertEquals(3, ChemistryMath.computeLeachingYield(true, true));
    }

    @Test
    void metalSpecificSmeltingAndSalveRecipesExist() throws Exception {
        Path res = Path.of("src/main/resources");
        assertTrue(Files.readString(res.resolve("data/earth_chemistry/recipe/smelt_purified_copper.json")).contains("minecraft:copper_ingot"));
        assertTrue(Files.readString(res.resolve("data/earth_chemistry/recipe/smelt_purified_gold.json")).contains("minecraft:gold_ingot"));
        assertTrue(Files.readString(res.resolve("data/earth_chemistry/recipe/neutralizing_salve.json")).contains("earth_chemistry:alkali_salt"));
    }
}
