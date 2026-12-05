package com.xxsx.earth.chemistry.client;

import com.xxsx.earth.chemistry.EarthChemistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = EarthChemistry.MODID, value = Dist.CLIENT)
public final class EarthChemistryClient {
    private EarthChemistryClient() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        String key = event.getItemStack().getItem().getDescriptionId();
        if (key.startsWith("item.earth_chemistry.") || key.startsWith("block.earth_chemistry.")) {
            event.getToolTip().add(Component.translatable("tooltip.earth_chemistry.discipline").withStyle(ChatFormatting.AQUA));
        }
    }
}
