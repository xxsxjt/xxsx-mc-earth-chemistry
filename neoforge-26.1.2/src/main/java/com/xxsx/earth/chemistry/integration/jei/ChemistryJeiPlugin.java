package com.xxsx.earth.chemistry.integration.jei;

import com.xxsx.earth.chemistry.ChemistryBlocks;
import com.xxsx.earth.chemistry.ChemistryItems;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import com.xxsx.earth.chemistry.EarthChemistry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class ChemistryJeiPlugin implements IModPlugin {
    private static final Identifier UID = EarthChemistry.id("jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ChemistryMachineJeiCategory(guiHelper, MachineKind.LAB_BENCH, ChemistryBlocks.LAB_BENCH.get()),
                new ChemistryMachineJeiCategory(guiHelper, MachineKind.DISTILLATION_COLUMN, ChemistryBlocks.DISTILLATION_COLUMN.get()),
                new ChemistryMachineJeiCategory(guiHelper, MachineKind.ELECTROLYSIS_CELL, ChemistryBlocks.ELECTROLYSIS_CELL.get()),
                new ChemistryMachineJeiCategory(guiHelper, MachineKind.LEACHING_VAT, ChemistryBlocks.LEACHING_VAT.get())
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (MachineKind kind : MachineKind.values()) {
            registration.addRecipes(
                    ChemistryMachineJeiCategory.typeFor(kind),
                    ChemistryRecipeCatalog.recipesFor(kind)
            );
        }
        registration.addItemStackInfo(
                new ItemStack(ChemistryItems.LITMUS_STRIP.get()),
                Component.translatable("jei.earth_chemistry.info.litmus_strip").withStyle(ChatFormatting.AQUA)
        );
        registration.addItemStackInfo(
                new ItemStack(ChemistryItems.ACID_FLASK.get()),
                Component.translatable("jei.earth_chemistry.info.acid_flask").withStyle(ChatFormatting.YELLOW)
        );
        registration.addItemStackInfo(
                new ItemStack(ChemistryItems.NEUTRALIZING_SALVE.get()),
                Component.translatable("jei.earth_chemistry.info.neutralizing_salve").withStyle(ChatFormatting.GREEN)
        );
        registration.addItemStackInfo(
                new ItemStack(ChemistryItems.THERMITE_CHARGE.get()),
                Component.translatable("jei.earth_chemistry.info.thermite_charge").withStyle(ChatFormatting.GOLD)
        );
        registration.addItemStackInfo(
                new ItemStack(ChemistryItems.SUPERPHOSPHATE_FERTILIZER.get()),
                Component.translatable("jei.earth_chemistry.info.superphosphate_fertilizer").withStyle(ChatFormatting.GREEN)
        );
        registration.addItemStackInfo(
                new ItemStack(ChemistryItems.GALVANIC_CELL.get()),
                Component.translatable("jei.earth_chemistry.info.galvanic_cell").withStyle(ChatFormatting.AQUA)
        );
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(ChemistryMachineJeiCategory.LAB_BENCH_TYPE, ChemistryBlocks.LAB_BENCH.get());
        registration.addCraftingStation(ChemistryMachineJeiCategory.DISTILLATION_TYPE, ChemistryBlocks.DISTILLATION_COLUMN.get());
        registration.addCraftingStation(ChemistryMachineJeiCategory.ELECTROLYSIS_TYPE, ChemistryBlocks.ELECTROLYSIS_CELL.get());
        registration.addCraftingStation(ChemistryMachineJeiCategory.LEACHING_TYPE, ChemistryBlocks.LEACHING_VAT.get());
    }
}
