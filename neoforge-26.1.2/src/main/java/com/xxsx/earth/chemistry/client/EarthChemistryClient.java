package com.xxsx.earth.chemistry.client;

import com.xxsx.earth.chemistry.ChemistryBlockEntities;
import com.xxsx.earth.chemistry.ChemistryItems;
import com.xxsx.earth.chemistry.EarthChemistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class EarthChemistryClient {
    private EarthChemistryClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(EarthChemistryClient::onRegisterScreens);
        modBus.addListener(EarthChemistryClient::onRegisterRenderers);
        NeoForge.EVENT_BUS.addListener(EarthChemistryClient::onTooltip);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ChemistryBlockEntities.LAB_BENCH_BE.get(), ChemistryBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ChemistryBlockEntities.DISTILLATION_COLUMN_BE.get(), ChemistryBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ChemistryBlockEntities.ELECTROLYSIS_CELL_BE.get(), ChemistryBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ChemistryBlockEntities.LEACHING_VAT_BE.get(), ChemistryBlockEntityRenderer::new);
        event.registerEntityRenderer(EarthChemistry.THROWN_ACID_FLASK.get(), ThrownItemRenderer::new);
    }

    private static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(EarthChemistry.CHEMISTRY_MACHINE_MENU.get(), ChemistryMachineScreen::new);
    }

    private static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        String key = stack.getItem().getDescriptionId();
        if (key.startsWith("item.earth_chemistry.") || key.startsWith("block.earth_chemistry.")) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.discipline").withStyle(ChatFormatting.AQUA));
        }
        if (key.equals("block.earth_chemistry.lab_bench")) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.lab_bench").withStyle(ChatFormatting.GRAY));
        } else if (key.equals("block.earth_chemistry.distillation_column")) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.distillation_column").withStyle(ChatFormatting.GRAY));
        } else if (key.equals("block.earth_chemistry.electrolysis_cell")) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.electrolysis_cell").withStyle(ChatFormatting.GRAY));
        } else if (key.equals("block.earth_chemistry.leaching_vat")) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.leaching_vat").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(ChemistryItems.LITMUS_STRIP.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.litmus_strip").withStyle(ChatFormatting.AQUA));
        } else if (stack.is(ChemistryItems.ACID_FLASK.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.acid_flask").withStyle(ChatFormatting.YELLOW));
        } else if (stack.is(ChemistryItems.ALKALI_SALT.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.alkali_salt").withStyle(ChatFormatting.GREEN));
        } else if (stack.is(ChemistryItems.REFINED_FLUX.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.refined_flux").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(ChemistryItems.NEUTRALIZING_SALVE.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.neutralizing_salve").withStyle(ChatFormatting.GREEN));
        } else if (stack.is(ChemistryItems.CATALYST_CRYSTAL.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.catalyst_crystal").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (stack.is(ChemistryItems.THERMITE_CHARGE.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.thermite_charge").withStyle(ChatFormatting.GOLD));
        } else if (stack.is(ChemistryItems.SUPERPHOSPHATE_FERTILIZER.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.superphosphate_fertilizer").withStyle(ChatFormatting.GREEN));
        } else if (stack.is(ChemistryItems.GALVANIC_CELL.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.galvanic_cell").withStyle(ChatFormatting.AQUA));
        } else if (stack.is(ChemistryItems.PURIFIED_METAL_POWDER.get())
                || stack.is(ChemistryItems.PURIFIED_COPPER_POWDER.get())
                || stack.is(ChemistryItems.PURIFIED_GOLD_POWDER.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.purified_powder").withStyle(ChatFormatting.GRAY));
        }
    }
}
