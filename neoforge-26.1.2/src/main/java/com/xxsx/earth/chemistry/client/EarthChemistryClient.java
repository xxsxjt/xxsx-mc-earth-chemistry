package com.xxsx.earth.chemistry.client;

import com.xxsx.earth.chemistry.ChemistryBlockEntities;
import com.xxsx.earth.chemistry.ChemistryItems;
import com.xxsx.earth.chemistry.EarthChemistry;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Client-side wiring for Earth: Chemistry v0.4.0:
 * registers the Vanilla+ ChemistryMachineScreen and rich discipline/facility tooltips.
 */
public final class EarthChemistryClient {
    private EarthChemistryClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(EarthChemistryClient::registerMenuScreens);
        modBus.addListener(EarthChemistryClient::registerBlockEntityRenderers);
        NeoForge.EVENT_BUS.addListener(EarthChemistryClient::onTooltip);
    }

    private static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ChemistryBlockEntities.LAB_BENCH_BE.get(), ChemistryBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ChemistryBlockEntities.DISTILLATION_COLUMN_BE.get(), ChemistryBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ChemistryBlockEntities.ELECTROLYSIS_CELL_BE.get(), ChemistryBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ChemistryBlockEntities.LEACHING_VAT_BE.get(), ChemistryBlockEntityRenderer::new);
    }

    private static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(EarthChemistry.CHEMISTRY_MACHINE_MENU.get(), ChemistryMachineScreen::new);
    }

    private static void onTooltip(ItemTooltipEvent event) {
        String key = event.getItemStack().getItem().getDescriptionId();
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
        } else if (event.getItemStack().is(ChemistryItems.ALKALI_SALT.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.alkali_salt").withStyle(ChatFormatting.GREEN));
        } else if (event.getItemStack().is(ChemistryItems.CATALYST_CRYSTAL.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.catalyst_crystal").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}
