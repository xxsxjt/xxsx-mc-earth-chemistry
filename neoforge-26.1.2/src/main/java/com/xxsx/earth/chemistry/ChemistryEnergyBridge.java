package com.xxsx.earth.chemistry;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.chemistry.ChemicalProcessSpec;
import com.xxsx.earth.core.chemistry.ChemicalProcessType;
import com.xxsx.earth.core.compat.ThirdPartyCompatSpec;
import com.xxsx.earth.core.energy.EnergyConservationPolicy;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyTypeSpec;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixture;
import com.xxsx.earth.core.matter.SubstancePhase;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import com.xxsx.earth.core.sociology.CivicGuildSpec;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Connects earth_chemistry to earth_core SPIs (chemical processes, enthalpy energy domain,
 * item substance profiles for forging/fluid synergy, civic guild, and third-party soft compat).
 */
public final class ChemistryEnergyBridge {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);
    public static final String CHEMICAL_ENTHALPY_ID = "earth_chemistry:chemical_enthalpy";

    private ChemistryEnergyBridge() {}

    public static void registerAll() {
        if (!REGISTERED.compareAndSet(false, true)) return;

        EarthCoreApi.energies().registerType(new EnergyTypeSpec(
                CHEMICAL_ENTHALPY_ID,
                EnergyDomain.CHEMICAL,
                "kJ",
                EnergyConservationPolicy.STRICT_CONSERVED,
                0x4FD1C5,
                "energy.earth_chemistry.chemical_enthalpy",
                Set.of("stoichiometric", "enthalpy", "chemistry")
        ));

        EarthCoreApi.chemistry().register(new ChemicalProcessSpec(
                "earth_chemistry:sulfuric_leaching",
                "earth_chemistry",
                ChemicalProcessType.LEACHING,
                List.of("earth_core:iron", SubstanceRegistry.SLAG_OXIDE),
                List.of("earth_core:iron"),
                65.0, 1.5, -74.0,
                "Acid vat hydrometallurgical leaching separating oxide slag from metal ores"
        ));
        EarthCoreApi.chemistry().register(new ChemicalProcessSpec(
                "earth_chemistry:flux_synthesis",
                "earth_chemistry",
                ChemicalProcessType.SYNTHESIS,
                List.of(SubstanceRegistry.SALT, SubstanceRegistry.WATER),
                List.of(SubstanceRegistry.SALT),
                90.0, 9.2, -32.0,
                "Alkaline flux refining producing slag-purging flux for Earth: Forging"
        ));
        EarthCoreApi.chemistry().register(new ChemicalProcessSpec(
                "earth_chemistry:resonant_catalysis",
                "earth_chemistry",
                ChemicalProcessType.PRECIPITATION,
                List.of("earth_core:redstone", "earth_core:glowstone"),
                List.of(SubstanceRegistry.RESONANT_FLUX),
                120.0, 7.0, -95.0,
                "Cross-discipline synthesis of resonant catalyst crystals for magic and cultivation"
        ));

        // Register chemistry items into earth_core ItemSubstanceRegistry for forging & world fluid synergy
        EarthCoreApi.itemSubstances().register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_chemistry:refined_flux",
                new MatterMixture(SubstancePhase.SOLID,
                        Map.of("earth_core:carbon", 350_000L, "earth_core:manganese", 250_000L, SubstanceRegistry.SALT, 400_000L), 293),
                SubstanceRegistry.SALT, 120_000, false, 40, false
        ));
        EarthCoreApi.itemSubstances().register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_chemistry:purified_metal_powder",
                new MatterMixture(SubstancePhase.SOLID,
                        Map.of("earth_core:iron", 920_000L, "earth_core:manganese", 80_000L), 293),
                null, 0, true, 120, false
        ));
        EarthCoreApi.itemSubstances().register(new ItemSubstanceRegistry.ItemSubstanceProfile(
                "earth_chemistry:alkali_salt",
                new MatterMixture(SubstancePhase.SOLID, Map.of(SubstanceRegistry.SALT, 1_000_000L), 293),
                SubstanceRegistry.SALT, 180_000, false, 20, false
        ));

        EarthCoreApi.sociology().registerGuild(new CivicGuildSpec(
                "earth_chemistry:alchemical_refiners_guild",
                "earth_chemistry",
                "Refiners & Chemists Guild",
                "CHM",
                1.20,
                "Civic guild governing reagent purity, hydrometallurgical assay, and industrial distillation"
        ));

        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                "earth_chemistry:create_compat", "create", "earth_chemistry",
                "chemistry_mixing", "compat.earth_chemistry.create",
                Set.of("basin_mixing", "heated_distillation")
        ));
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                "earth_chemistry:gregtech_compat", "gtceu", "earth_chemistry",
                "hydrometallurgy", "compat.earth_chemistry.gtceu",
                Set.of("ore_leaching", "electrolytic_refining")
        ));
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                "earth_chemistry:mekanism_compat", "mekanism", "earth_chemistry",
                "chemical_enrichment", "compat.earth_chemistry.mekanism",
                Set.of("brine_electrolysis", "purified_powder")
        ));
    }
}
