package com.xxsx.earth.chemistry;

import com.xxsx.earth.chemistry.ChemistryBlockEntities.ChemistryMachineBlockEntity;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * All 4 Earth: Chemistry v0.4.0 machines implement EntityBlock + Vanilla+ MenuProvider GUI.
 * Zero right-click-ActionBar-only placeholder blocks!
 */
public final class ChemistryBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EarthChemistry.MODID);

    public static final DeferredBlock<Block> LAB_BENCH = BLOCKS.registerBlock(
            "lab_bench",
            LabBenchBlock::new,
            () -> BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD)
    );

    public static final DeferredBlock<Block> DISTILLATION_COLUMN = BLOCKS.registerBlock(
            "distillation_column",
            DistillationColumnBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.METAL)
    );

    public static final DeferredBlock<Block> ELECTROLYSIS_CELL = BLOCKS.registerBlock(
            "electrolysis_cell",
            ElectrolysisCellBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.METAL)
    );

    public static final DeferredBlock<Block> LEACHING_VAT = BLOCKS.registerBlock(
            "leaching_vat",
            LeachingVatBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.2f).requiresCorrectToolForDrops().sound(SoundType.STONE)
    );

    private ChemistryBlocks() {}

    static double detectHeatBelow(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        String id = BuiltInRegistries.BLOCK.getKey(below.getBlock()).toString();
        var spec = EarthCoreApi.engineering().findHeatSource(id);
        if (spec.isPresent()) return spec.get().maxTempCelsius();
        if (below.is(Blocks.LAVA)) return 1050.0;
        if (below.is(Blocks.FIRE) || below.is(Blocks.SOUL_FIRE) || below.is(Blocks.CAMPFIRE) || below.is(Blocks.MAGMA_BLOCK)) {
            return 680.0;
        }
        if (id.contains("forge_hearth")) return 1350.0;
        return 25.0;
    }

    static boolean hasAdjacentElectricPower(Level level, BlockPos pos) {
        if (level.hasNeighborSignal(pos)) return true;
        for (Direction dir : Direction.values()) {
            String adjId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.relative(dir)).getBlock()).toString();
            if (adjId.contains("steam_turbine") || adjId.contains("capacitor_cell") || adjId.contains("generator")) {
                return true;
            }
        }
        return false;
    }

    private static InteractionResult openMachineMenu(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be) {
            serverPlayer.openMenu(be, buf -> buf.writeBlockPos(pos));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private static void dropMachineContents(Level level, BlockPos pos, Block block) {
        if (level.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be) {
            Containers.dropContents(level, pos, (Container) be);
            level.updateNeighbourForOutputSignal(pos, block);
        }
    }

    public static final class LabBenchBlock extends Block implements EntityBlock {
        public LabBenchBlock(Properties props) {
            super(props);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ChemistryMachineBlockEntity(
                    ChemistryBlockEntities.LAB_BENCH_BE.get(), pos, state, ChemistryRecipeCatalog.MachineKind.LAB_BENCH);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide()) return null;
            return type == ChemistryBlockEntities.LAB_BENCH_BE.get()
                    ? (lvl, p, st, be) -> ChemistryMachineBlockEntity.serverTick(lvl, p, st, (ChemistryMachineBlockEntity) be)
                    : null;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }
    }

    public static final class DistillationColumnBlock extends Block implements EntityBlock {
        public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

        public DistillationColumnBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(ACTIVE);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ChemistryMachineBlockEntity(
                    ChemistryBlockEntities.DISTILLATION_COLUMN_BE.get(), pos, state, ChemistryRecipeCatalog.MachineKind.DISTILLATION_COLUMN);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide()) return null;
            return type == ChemistryBlockEntities.DISTILLATION_COLUMN_BE.get()
                    ? (lvl, p, st, be) -> ChemistryMachineBlockEntity.serverTick(lvl, p, st, (ChemistryMachineBlockEntity) be)
                    : null;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }
    }

    public static final class ElectrolysisCellBlock extends Block implements EntityBlock {
        public ElectrolysisCellBlock(Properties props) {
            super(props);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ChemistryMachineBlockEntity(
                    ChemistryBlockEntities.ELECTROLYSIS_CELL_BE.get(), pos, state, ChemistryRecipeCatalog.MachineKind.ELECTROLYSIS_CELL);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide()) return null;
            return type == ChemistryBlockEntities.ELECTROLYSIS_CELL_BE.get()
                    ? (lvl, p, st, be) -> ChemistryMachineBlockEntity.serverTick(lvl, p, st, (ChemistryMachineBlockEntity) be)
                    : null;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }
    }

    public static final class LeachingVatBlock extends Block implements EntityBlock {
        public static final BooleanProperty FILLED = BooleanProperty.create("filled");

        public LeachingVatBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(FILLED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FILLED);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ChemistryMachineBlockEntity(
                    ChemistryBlockEntities.LEACHING_VAT_BE.get(), pos, state, ChemistryRecipeCatalog.MachineKind.LEACHING_VAT);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide()) return null;
            return type == ChemistryBlockEntities.LEACHING_VAT_BE.get()
                    ? (lvl, p, st, be) -> ChemistryMachineBlockEntity.serverTick(lvl, p, st, (ChemistryMachineBlockEntity) be)
                    : null;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            // Preserve tactile pH assay when right-clicking a Leaching Vat with a Litmus Strip
            if (stack.is(ChemistryItems.LITMUS_STRIP.get())) {
                if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be) {
                    if (be.hasAcidInside()) {
                        player.sendOverlayMessage(Component.translatable("message.earth_chemistry.litmus_vat_acid"));
                    } else {
                        player.sendOverlayMessage(Component.translatable("message.earth_chemistry.litmus_vat_neutral"));
                    }
                    level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.3f);
                }
                return InteractionResult.SUCCESS;
            }
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }
    }
}
