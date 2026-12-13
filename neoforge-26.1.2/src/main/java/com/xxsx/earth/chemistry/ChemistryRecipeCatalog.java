package com.xxsx.earth.chemistry;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Single source of truth for all Earth: Chemistry v0.9.5 machine recipes.
 * Pure Java (zero Minecraft runtime dependency) so runtime BlockEntities, GUI visual recipe book,
 * JEI categories, and JUnit 5 Stage 10 compliance tests all share the exact same catalog.
 */
public final class ChemistryRecipeCatalog {
    public static final String CATALYST_CRYSTAL_ID = "earth_chemistry:catalyst_crystal";
    public static final String ELECTRODE_COPPER_ID = "minecraft:copper_ingot";
    public static final String GALVANIC_CELL_ID = "earth_chemistry:galvanic_cell";

    public enum MachineKind {
        LAB_BENCH("earth_chemistry:lab_bench", "block.earth_chemistry.lab_bench", "jei.earth_chemistry.category.lab_bench", 50),
        DISTILLATION_COLUMN("earth_chemistry:distillation_column", "block.earth_chemistry.distillation_column", "jei.earth_chemistry.category.distillation_column", 80),
        ELECTROLYSIS_CELL("earth_chemistry:electrolysis_cell", "block.earth_chemistry.electrolysis_cell", "jei.earth_chemistry.category.electrolysis_cell", 90),
        LEACHING_VAT("earth_chemistry:leaching_vat", "block.earth_chemistry.leaching_vat", "jei.earth_chemistry.category.leaching_vat", 100);

        private final String blockId;
        private final String titleKey;
        private final String jeiCategoryKey;
        private final int defaultTicks;

        MachineKind(String blockId, String titleKey, String jeiCategoryKey, int defaultTicks) {
            this.blockId = blockId;
            this.titleKey = titleKey;
            this.jeiCategoryKey = jeiCategoryKey;
            this.defaultTicks = defaultTicks;
        }

        public String blockId() { return blockId; }
        public String titleKey() { return titleKey; }
        public String jeiCategoryKey() { return jeiCategoryKey; }
        public int defaultTicks() { return defaultTicks; }

        public static MachineKind byOrdinal(int ordinal) {
            MachineKind[] values = values();
            if (ordinal < 0 || ordinal >= values.length) return LAB_BENCH;
            return values[ordinal];
        }
    }

    public record ChemistryRecipe(
            String id,
            MachineKind kind,
            String primaryId,
            String reagentId,
            boolean reagentOptional,
            boolean supportsCatalystBoost,
            String out0Id,
            int out0Count,
            String out1Id,
            int out1Count,
            int processTicks,
            String loreNodeId,
            String noteKey
    ) {
        public boolean requiresReagent() {
            return reagentId != null && !reagentId.isEmpty() && !reagentOptional;
        }

        public boolean hasSecondaryOutput() {
            return out1Id != null && !out1Id.isEmpty() && out1Count > 0;
        }
    }

    private static final List<ChemistryRecipe> RECIPES = List.of(
            // === Lab Bench: Day-1 Overworld starter acid, flux economy, catalysts & tactical chemicals ===
            new ChemistryRecipe(
                    "lab_acid_coal_water", MachineKind.LAB_BENCH,
                    "minecraft:coal", "minecraft:water_bucket", false, false,
                    "earth_chemistry:acid_flask", 1, "minecraft:bucket", 1, 50,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_acid_starter"),
            new ChemistryRecipe(
                    "lab_acid_quartz", MachineKind.LAB_BENCH,
                    "minecraft:charcoal", "minecraft:quartz", false, false,
                    "earth_chemistry:acid_flask", 2, "", 0, 40,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_acid_quartz"),
            new ChemistryRecipe(
                    "lab_flux_bone", MachineKind.LAB_BENCH,
                    "earth_chemistry:alkali_salt", "minecraft:bone_meal", false, false,
                    "earth_chemistry:refined_flux", 2, "", 0, 50,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_flux"),
            new ChemistryRecipe(
                    "lab_flux_clay", MachineKind.LAB_BENCH,
                    "earth_chemistry:alkali_salt", "minecraft:clay_ball", false, false,
                    "earth_chemistry:refined_flux", 2, "", 0, 50,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_flux"),
            new ChemistryRecipe(
                    "lab_catalyst_flux", MachineKind.LAB_BENCH,
                    "earth_chemistry:acid_flask", "earth_chemistry:refined_flux", false, false,
                    "earth_chemistry:catalyst_crystal", 2, "", 0, 50,
                    "earth_chemistry:chm_resonant_catalysis", "jei.earth_chemistry.note.lab_catalyst_flux"),
            new ChemistryRecipe(
                    "lab_catalyst_copper", MachineKind.LAB_BENCH,
                    "earth_chemistry:acid_flask", "minecraft:copper_ingot", false, false,
                    "earth_chemistry:catalyst_crystal", 2, "", 0, 60,
                    "earth_chemistry:chm_resonant_catalysis", "jei.earth_chemistry.note.lab_catalyst"),
            new ChemistryRecipe(
                    "lab_catalyst_iron", MachineKind.LAB_BENCH,
                    "earth_chemistry:acid_flask", "minecraft:iron_ingot", false, false,
                    "earth_chemistry:catalyst_crystal", 2, "", 0, 60,
                    "earth_chemistry:chm_resonant_catalysis", "jei.earth_chemistry.note.lab_catalyst"),
            new ChemistryRecipe(
                    "lab_salve_honey", MachineKind.LAB_BENCH,
                    "earth_chemistry:alkali_salt", "minecraft:honey_bottle", false, false,
                    "earth_chemistry:neutralizing_salve", 2, "minecraft:glass_bottle", 1, 50,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_salve"),
            new ChemistryRecipe(
                    "lab_salve_sugar", MachineKind.LAB_BENCH,
                    "earth_chemistry:alkali_salt", "minecraft:sugar", false, false,
                    "earth_chemistry:neutralizing_salve", 1, "", 0, 50,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_salve"),
            new ChemistryRecipe(
                    "lab_thermite_charge", MachineKind.LAB_BENCH,
                    "earth_chemistry:purified_metal_powder", "minecraft:coal", false, false,
                    "earth_chemistry:thermite_charge", 2, "", 0, 70,
                    "earth_chemistry:chm_hydrometallurgy", "jei.earth_chemistry.note.lab_thermite"),
            new ChemistryRecipe(
                    "lab_thermite_flux", MachineKind.LAB_BENCH,
                    "earth_chemistry:purified_metal_powder", "earth_chemistry:refined_flux", false, false,
                    "earth_chemistry:thermite_charge", 2, "", 0, 60,
                    "earth_chemistry:chm_hydrometallurgy", "jei.earth_chemistry.note.lab_thermite"),
            new ChemistryRecipe(
                    "lab_flux_glass", MachineKind.LAB_BENCH,
                    "earth_chemistry:refined_flux", "minecraft:sand", false, false,
                    "minecraft:glass", 4, "", 0, 45,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_flux_glass"),
            new ChemistryRecipe(
                    "lab_superphosphate", MachineKind.LAB_BENCH,
                    "earth_chemistry:acid_flask", "minecraft:bone_meal", false, false,
                    "earth_chemistry:superphosphate_fertilizer", 3, "", 0, 50,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.lab_superphosphate"),
            new ChemistryRecipe(
                    "lab_galvanic_cell", MachineKind.LAB_BENCH,
                    "earth_chemistry:catalyst_crystal", "minecraft:copper_ingot", false, false,
                    "earth_chemistry:galvanic_cell", 1, "", 0, 70,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.lab_galvanic"),

            // === Fractional Distillation Column: requires LIT thermal source >= 100C below (vapor pressure sweet-spot = bonus yield!) ===
            new ChemistryRecipe(
                    "distill_brine", MachineKind.DISTILLATION_COLUMN,
                    "minecraft:water_bucket", "", true, false,
                    "earth_chemistry:alkali_salt", 2, "minecraft:bucket", 1, 80,
                    "earth_chemistry:chm_distillation", "jei.earth_chemistry.note.distill_brine"),
            new ChemistryRecipe(
                    "distill_coal", MachineKind.DISTILLATION_COLUMN,
                    "minecraft:coal", "", true, false,
                    "earth_chemistry:acid_flask", 1, "earth_chemistry:refined_flux", 1, 90,
                    "earth_chemistry:chm_distillation", "jei.earth_chemistry.note.distill_coal"),
            new ChemistryRecipe(
                    "distill_charcoal", MachineKind.DISTILLATION_COLUMN,
                    "minecraft:charcoal", "", true, false,
                    "earth_chemistry:acid_flask", 1, "earth_chemistry:refined_flux", 1, 90,
                    "earth_chemistry:chm_distillation", "jei.earth_chemistry.note.distill_coal"),
            new ChemistryRecipe(
                    "distill_tanning", MachineKind.DISTILLATION_COLUMN,
                    "minecraft:rotten_flesh", "", true, false,
                    "minecraft:leather", 1, "earth_chemistry:alkali_salt", 1, 70,
                    "earth_chemistry:chm_distillation", "jei.earth_chemistry.note.distill_tanning"),
            new ChemistryRecipe(
                    "distill_silica", MachineKind.DISTILLATION_COLUMN,
                    "minecraft:sand", "", true, false,
                    "minecraft:glass", 1, "earth_chemistry:refined_flux", 1, 70,
                    "earth_chemistry:chm_distillation", "jei.earth_chemistry.note.distill_silica"),

            // === Electrolysis Cell: requires real EOU grid (1.5x) OR Galvanic Cell (1.25x) OR Copper Ingot (1.0x) ===
            new ChemistryRecipe(
                    "electrolysis_chlor_alkali", MachineKind.ELECTROLYSIS_CELL,
                    "minecraft:water_bucket", ELECTRODE_COPPER_ID, true, false,
                    "earth_chemistry:acid_flask", 2, "minecraft:bucket", 1, 90,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.electrolysis_brine"),
            new ChemistryRecipe(
                    "electrolysis_alkali_acid", MachineKind.ELECTROLYSIS_CELL,
                    "earth_chemistry:alkali_salt", ELECTRODE_COPPER_ID, true, false,
                    "earth_chemistry:acid_flask", 2, "earth_chemistry:refined_flux", 1, 90,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.electrolysis_alkali"),
            new ChemistryRecipe(
                    "electrolysis_raw_iron", MachineKind.ELECTROLYSIS_CELL,
                    "minecraft:raw_iron", ELECTRODE_COPPER_ID, true, false,
                    "earth_chemistry:purified_metal_powder", 2, "", 0, 90,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.electrolysis_ore"),
            new ChemistryRecipe(
                    "electrolysis_raw_copper", MachineKind.ELECTROLYSIS_CELL,
                    "minecraft:raw_copper", ELECTRODE_COPPER_ID, true, false,
                    "earth_chemistry:purified_copper_powder", 2, "", 0, 90,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.electrolysis_ore"),
            new ChemistryRecipe(
                    "electrolysis_raw_gold", MachineKind.ELECTROLYSIS_CELL,
                    "minecraft:raw_gold", ELECTRODE_COPPER_ID, true, false,
                    "earth_chemistry:purified_gold_powder", 2, "", 0, 90,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.electrolysis_ore"),
            new ChemistryRecipe(
                    "electrolysis_ancient_debris", MachineKind.ELECTROLYSIS_CELL,
                    "minecraft:ancient_debris", ELECTRODE_COPPER_ID, true, false,
                    "minecraft:netherite_scrap", 2, "", 0, 160,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.electrolysis_debris"),
            new ChemistryRecipe(
                    "electrolysis_gunpowder", MachineKind.ELECTROLYSIS_CELL,
                    "minecraft:flint", ELECTRODE_COPPER_ID, true, false,
                    "minecraft:gunpowder", 2, "earth_chemistry:refined_flux", 1, 80,
                    "earth_chemistry:chm_electrolysis", "jei.earth_chemistry.note.electrolysis_gunpowder"),

            // === Hydrometallurgical Leaching Vat: acid leaching (+ optional Catalyst Crystal for 3x yield!) ===
            new ChemistryRecipe(
                    "leach_raw_iron", MachineKind.LEACHING_VAT,
                    "minecraft:raw_iron", "earth_chemistry:acid_flask", false, true,
                    "earth_chemistry:purified_metal_powder", 2, "", 0, 100,
                    "earth_chemistry:chm_hydrometallurgy", "jei.earth_chemistry.note.leach_ore"),
            new ChemistryRecipe(
                    "leach_raw_copper", MachineKind.LEACHING_VAT,
                    "minecraft:raw_copper", "earth_chemistry:acid_flask", false, true,
                    "earth_chemistry:purified_copper_powder", 2, "", 0, 100,
                    "earth_chemistry:chm_hydrometallurgy", "jei.earth_chemistry.note.leach_ore"),
            new ChemistryRecipe(
                    "leach_raw_gold", MachineKind.LEACHING_VAT,
                    "minecraft:raw_gold", "earth_chemistry:acid_flask", false, true,
                    "earth_chemistry:purified_gold_powder", 2, "", 0, 100,
                    "earth_chemistry:chm_hydrometallurgy", "jei.earth_chemistry.note.leach_ore"),
            new ChemistryRecipe(
                    "leach_gravel", MachineKind.LEACHING_VAT,
                    "minecraft:gravel", "earth_chemistry:acid_flask", false, true,
                    "minecraft:flint", 2, "earth_chemistry:purified_metal_powder", 1, 80,
                    "earth_chemistry:chm_hydrometallurgy", "jei.earth_chemistry.note.leach_gravel"),
            new ChemistryRecipe(
                    "leach_neutralization", MachineKind.LEACHING_VAT,
                    "earth_chemistry:acid_flask", "earth_chemistry:alkali_salt", false, false,
                    "earth_chemistry:refined_flux", 2, "earth_chemistry:catalyst_crystal", 1, 80,
                    "earth_chemistry:chm_ph_titration", "jei.earth_chemistry.note.leach_neutralization")
    );

    private ChemistryRecipeCatalog() {}

    public static List<ChemistryRecipe> all() {
        return RECIPES;
    }

    public static List<ChemistryRecipe> recipesFor(MachineKind kind) {
        return RECIPES.stream().filter(r -> r.kind() == kind).toList();
    }

    public static Optional<ChemistryRecipe> findMatch(MachineKind kind, String primaryId, String reagentId) {
        if (primaryId == null || primaryId.isEmpty()) {
            return Optional.empty();
        }
        String rId = reagentId == null ? "" : reagentId;
        for (ChemistryRecipe recipe : RECIPES) {
            if (recipe.kind() != kind) continue;
            if (!recipe.primaryId().equals(primaryId)) continue;
            if (recipe.requiresReagent()) {
                if (!recipe.reagentId().equals(rId)) continue;
            }
            return Optional.of(recipe);
        }
        return Optional.empty();
    }

    public static boolean acceptsSlot(MachineKind kind, int slot, String itemId) {
        if (itemId == null || itemId.isEmpty()) return false;
        if (slot == 2) {
            return kind == MachineKind.LEACHING_VAT && CATALYST_CRYSTAL_ID.equals(itemId);
        }
        if (slot == 1) {
            if (kind == MachineKind.ELECTROLYSIS_CELL) {
                return ELECTRODE_COPPER_ID.equals(itemId) || GALVANIC_CELL_ID.equals(itemId);
            }
            return RECIPES.stream().anyMatch(r -> r.kind() == kind && itemId.equals(r.reagentId()));
        }
        if (slot == 0) {
            return RECIPES.stream().anyMatch(r -> r.kind() == kind && itemId.equals(r.primaryId()));
        }
        return false;
    }

    public static Set<String> allModOutputItemIds() {
        Set<String> out = new LinkedHashSet<>();
        for (ChemistryRecipe r : RECIPES) {
            if (r.out0Id().startsWith("earth_chemistry:")) out.add(r.out0Id());
            if (r.hasSecondaryOutput() && r.out1Id().startsWith("earth_chemistry:")) out.add(r.out1Id());
        }
        return out;
    }

    public static Map<String, String> loreNodeByOutput() {
        Map<String, String> map = new LinkedHashMap<>();
        for (ChemistryRecipe r : RECIPES) {
            if (r.out0Id().startsWith("earth_chemistry:")) {
                map.putIfAbsent(r.out0Id(), r.loreNodeId());
            }
            if (r.hasSecondaryOutput() && r.out1Id().startsWith("earth_chemistry:")) {
                map.putIfAbsent(r.out1Id(), r.loreNodeId());
            }
        }
        return map;
    }
}
