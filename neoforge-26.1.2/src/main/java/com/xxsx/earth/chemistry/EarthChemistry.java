package com.xxsx.earth.chemistry;

import com.mojang.brigadier.Command;
import com.mojang.logging.LogUtils;
import com.xxsx.earth.chemistry.client.EarthChemistryClient;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(EarthChemistry.MODID)
public final class EarthChemistry {
    public static final String MODID = "earth_chemistry";
    public static final String VERSION = "0.9.7";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ChemistryMachineMenu>> CHEMISTRY_MACHINE_MENU =
            MENUS.register("chemistry_machine", () -> IMenuTypeExtension.create(ChemistryMachineMenu::new));

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownAcidFlask>> THROWN_ACID_FLASK =
            ENTITIES.register("thrown_acid_flask", () -> EntityType.Builder.<ThrownAcidFlask>of(ThrownAcidFlask::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id("thrown_acid_flask"))));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public EarthChemistry(IEventBus modBus) {
        ChemistryBlocks.BLOCKS.register(modBus);
        ChemistryBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ChemistryItems.ITEMS.register(modBus);
        ChemistryItems.TABS.register(modBus);
        MENUS.register(modBus);
        ENTITIES.register(modBus);

        ChemistryEnergyBridge.registerAll();

        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            EarthChemistryClient.register(modBus);
        }

        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);

        LOGGER.info("[earth_chemistry] loaded v{} ({} catalog recipes, {} core processes, {} substances)",
                VERSION,
                ChemistryRecipeCatalog.all().size(),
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
                                    "[Earth: Chemistry v" + VERSION + "] Catalog recipes=" + ChemistryRecipeCatalog.all().size()
                                            + ", core processes=" + processes
                                            + ", substances=" + substances
                                            + " | Vanilla+ GUI machines: lab_bench, distillation_column, electrolysis_cell, leaching_vat"), false);
                            return Command.SINGLE_SUCCESS;
                        }))
        );
    }
}
