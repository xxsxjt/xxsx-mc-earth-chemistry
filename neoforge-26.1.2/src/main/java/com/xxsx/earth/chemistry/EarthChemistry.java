package com.xxsx.earth.chemistry;

import com.mojang.brigadier.Command;
import com.mojang.logging.LogUtils;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

@Mod(EarthChemistry.MODID)
public final class EarthChemistry {
    public static final String MODID = "earth_chemistry";
    public static final String VERSION = "0.1.0";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EarthChemistry(IEventBus modBus) {
        ChemistryBlocks.BLOCKS.register(modBus);
        ChemistryItems.ITEMS.register(modBus);
        ChemistryItems.TABS.register(modBus);
        ChemistryEnergyBridge.registerAll();

        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);

        LOGGER.info("[earth_chemistry] loaded v{} ({} core chemical processes, {} substances)",
                VERSION,
                EarthCoreApi.chemistry().all().size(),
                EarthCoreApi.substances().all().size());
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("chemistry")
                        .then(Commands.literal("assay").executes(ctx -> {
                            int processes = EarthCoreApi.chemistry().all().size();
                            int substances = EarthCoreApi.substances().all().size();
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "[Earth: Chemistry v" + VERSION + "] Registered processes=" + processes
                                            + ", substances=" + substances
                                            + " | Active labs: lab_bench, distillation_column, electrolysis_cell, leaching_vat"), false);
                            return Command.SINGLE_SUCCESS;
                        }))
        );
    }
}
