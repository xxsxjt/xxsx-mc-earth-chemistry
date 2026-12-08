package com.xxsx.earth.chemistry.integration.jei;

import com.xxsx.earth.chemistry.ChemistryBlockEntities;
import com.xxsx.earth.chemistry.ChemistryItems;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.ChemistryRecipe;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import com.xxsx.earth.chemistry.EarthChemistry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * Optional JEI recipe category directly powered by ChemistryRecipeCatalog (single source of truth).
 */
public final class ChemistryMachineJeiCategory implements IRecipeCategory<ChemistryRecipe> {
    public static final IRecipeType<ChemistryRecipe> LAB_BENCH_TYPE =
            IRecipeType.create(EarthChemistry.MODID, "lab_bench", ChemistryRecipe.class);
    public static final IRecipeType<ChemistryRecipe> DISTILLATION_TYPE =
            IRecipeType.create(EarthChemistry.MODID, "distillation_column", ChemistryRecipe.class);
    public static final IRecipeType<ChemistryRecipe> ELECTROLYSIS_TYPE =
            IRecipeType.create(EarthChemistry.MODID, "electrolysis_cell", ChemistryRecipe.class);
    public static final IRecipeType<ChemistryRecipe> LEACHING_TYPE =
            IRecipeType.create(EarthChemistry.MODID, "leaching_vat", ChemistryRecipe.class);

    private final MachineKind kind;
    private final IRecipeType<ChemistryRecipe> recipeType;
    private final IDrawableStatic background;
    private final IDrawable icon;
    private final ItemStack stationStack;

    public ChemistryMachineJeiCategory(IGuiHelper guiHelper, MachineKind kind, ItemLike stationBlock) {
        this.kind = kind;
        this.recipeType = typeFor(kind);
        this.background = guiHelper.createBlankDrawable(168, 66);
        this.icon = guiHelper.createDrawableItemLike(stationBlock);
        this.stationStack = new ItemStack(stationBlock);
    }

    public static IRecipeType<ChemistryRecipe> typeFor(MachineKind kind) {
        return switch (kind) {
            case LAB_BENCH -> LAB_BENCH_TYPE;
            case DISTILLATION_COLUMN -> DISTILLATION_TYPE;
            case ELECTROLYSIS_CELL -> ELECTROLYSIS_TYPE;
            case LEACHING_VAT -> LEACHING_TYPE;
        };
    }

    @Override
    public IRecipeType<ChemistryRecipe> getRecipeType() {
        return recipeType;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(kind.jeiCategoryKey());
    }

    @Override
    public int getWidth() {
        return background.getWidth();
    }

    @Override
    public int getHeight() {
        return background.getHeight();
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ChemistryRecipe recipe, IFocusGroup focuses) {
        ItemStack primary = ChemistryBlockEntities.stackForId(recipe.primaryId(), 1);
        builder.addSlot(RecipeIngredientRole.INPUT, 6, 18)
                .add(primary)
                .setStandardSlotBackground();

        if (recipe.reagentId() != null && !recipe.reagentId().isEmpty()) {
            ItemStack reagent = ChemistryBlockEntities.stackForId(recipe.reagentId(), 1);
            builder.addSlot(RecipeIngredientRole.INPUT, 34, 18)
                    .add(reagent)
                    .setStandardSlotBackground();
        }

        if (recipe.supportsCatalystBoost()) {
            builder.addSlot(RecipeIngredientRole.INPUT, 20, 42)
                    .add(new ItemStack(ChemistryItems.CATALYST_CRYSTAL.get()))
                    .setStandardSlotBackground();
        }

        builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, 68, 18)
                .add(stationStack)
                .setStandardSlotBackground();

        ItemStack out0 = ChemistryBlockEntities.stackForId(recipe.out0Id(), recipe.out0Count());
        builder.addSlot(RecipeIngredientRole.OUTPUT, 114, 18)
                .add(out0)
                .setOutputSlotBackground();

        if (recipe.hasSecondaryOutput()) {
            ItemStack out1 = ChemistryBlockEntities.stackForId(recipe.out1Id(), recipe.out1Count());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 142, 18)
                    .add(out1)
                    .setStandardSlotBackground();
        }
    }

    @Override
    public void draw(ChemistryRecipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor g, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        String header = Component.translatable(kind.titleKey()).getString()
                + " · " + String.format("%.1fs", recipe.processTicks() / 20.0);
        g.text(font, header, 4, 3, 0xFF7AD7F0);
        if (recipe.reagentId() != null && !recipe.reagentId().isEmpty()) {
            g.text(font, "+", 25, 23, 0xFFE8DFAF);
        }
        g.text(font, "@", 56, 23, 0xFFAAD8FF);
        g.text(font, "->", 94, 23, 0xFFFFD98A);

        int noteX = recipe.supportsCatalystBoost() ? 44 : 4;
        int maxW = recipe.supportsCatalystBoost() ? 120 : 160;
        String note = Component.translatable(recipe.noteKey()).getString();
        if (font.width(note) > maxW) {
            note = font.plainSubstrByWidth(note, maxW - 4) + "...";
        }
        g.text(font, note, noteX, 48, 0xFFE2EAEF);
    }
}
