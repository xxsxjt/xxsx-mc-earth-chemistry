package com.xxsx.earth.chemistry;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ChemistryMathAndIntegrityTest {

    @Test
    void stoichiometryAndPhClassificationAreSound() {
        assertEquals(ChemistryMath.AcidityClass.STRONG_ACID, ChemistryMath.classifyPh(1.5));
        assertEquals(ChemistryMath.AcidityClass.NEUTRAL, ChemistryMath.classifyPh(7.0));
        assertEquals(ChemistryMath.AcidityClass.STRONG_ALKALI, ChemistryMath.classifyPh(12.2));
        assertEquals(0.0, ChemistryMath.distillationEfficiency(80.0));
        assertEquals(1.0, ChemistryMath.distillationEfficiency(700.0));
        assertTrue(ChemistryMath.computeRefiningYield(true, 100.0, true) >= 5);
        assertEquals(57.3, ChemistryMath.neutralizationEnthalpyKj(1.0, 2.0), 0.01);
    }

    @Test
    void bridgeRegistersProcessesEnergyAndGuild() {
        ChemistryEnergyBridge.registerAll();
        assertTrue(EarthCoreApi.energies().findType(ChemistryEnergyBridge.CHEMICAL_ENTHALPY_ID).isPresent());
        assertTrue(EarthCoreApi.chemistry().find("earth_chemistry:sulfuric_leaching").isPresent());
        assertTrue(EarthCoreApi.sociology().findGuild("earth_chemistry:alchemical_refiners_guild").isPresent());
    }

    @Test
    void allBlockTexturesAreStrictly16x16() throws IOException {
        Path blockTexDir = Path.of("src/main/resources/assets/earth_chemistry/textures/block");
        try (var stream = Files.list(blockTexDir)) {
            var pngs = stream.filter(p -> p.toString().endsWith(".png")).toList();
            assertTrue(pngs.size() >= 10, "Expected at least 10 block PNGs");
            for (Path p : pngs) {
                var img = ImageIO.read(p.toFile());
                assertEquals(16, img.getWidth(), "Block texture must be 16px wide: " + p);
                assertEquals(16, img.getHeight(), "Block texture must be 16px tall: " + p);
            }
        }
    }
}
