package com.xxsx.earth.chemistry;

import com.xxsx.earth.chemistry.ChemistryBlockEntities.ChemistryMachineBlockEntity;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Locale;

/**
 * All 4 Earth: Chemistry v0.9.5 laboratory stations:
 * - Honest heat detection (strict LIT & forge_hearth heat_level verification)
 * - Honest electrical power (NO redstone-torch free-power exploit; real EnergyStorage / generator only, zero idle drain)
 * - Physical in-world Leaching Vat acid pouring & ore/catalyst loading
 * - Litmus Strip color-coded pH particle indicator + live reaction titration calibration
 */
public final class ChemistryBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EarthChemistry.MODID);

    public static final DeferredBlock<Block> LAB_BENCH = BLOCKS.registerBlock(
            "lab_bench",
            LabBenchBlock::new,
            () -> BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredBlock<Block> DISTILLATION_COLUMN = BLOCKS.registerBlock(
            "distillation_column",
            DistillationColumnBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.COPPER).noOcclusion()
                    .lightLevel(s -> s.getValue(DistillationColumnBlock.ACTIVE) ? 10 : 0)
    );
    public static final DeferredBlock<Block> ELECTROLYSIS_CELL = BLOCKS.registerBlock(
            "electrolysis_cell",
            ElectrolysisCellBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()
                    .lightLevel(s -> 4)
    );
    public static final DeferredBlock<Block> LEACHING_VAT = BLOCKS.registerBlock(
            "leaching_vat",
            LeachingVatBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.STONE).noOcclusion()
                    .lightLevel(s -> s.getValue(LeachingVatBlock.FILLED) ? 6 : 0)
    );

    private ChemistryBlocks() {}

    static double detectHeatBelow(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        String id = BuiltInRegistries.BLOCK.getKey(below.getBlock()).toString();

        if (below.hasProperty(BlockStateProperties.LIT) && !below.getValue(BlockStateProperties.LIT)) {
            return 25.0;
        }

        if (id.contains("forge_hearth")) {
            for (Property<?> prop : below.getProperties()) {
                if ("heat_level".equals(prop.getName()) && prop instanceof IntegerProperty intProp) {
                    int lvl = below.getValue(intProp);
                    return switch (lvl) {
                        case 0 -> 25.0;
                        case 1 -> 380.0;
                        case 2 -> 820.0;
                        default -> 1350.0;
                    };
                }
            }
            return 1350.0;
        }

        var spec = EarthCoreApi.engineering().findHeatSource(id);
        if (spec.isPresent()) return spec.get().maxTempCelsius();

        if (below.is(Blocks.LAVA)) return 1050.0;
        if (below.is(Blocks.SOUL_CAMPFIRE) || below.is(Blocks.SOUL_FIRE)) return 850.0;
        if (below.is(Blocks.FURNACE) || below.is(Blocks.BLAST_FURNACE) || below.is(Blocks.SMOKER)) return 720.0;
        if (below.is(Blocks.FIRE) || below.is(Blocks.CAMPFIRE) || below.is(Blocks.MAGMA_BLOCK)) return 680.0;
        return 25.0;
    }

    static boolean hasAdjacentElectricPower(Level level, BlockPos pos) {
        return hasAdjacentElectricPower(level, pos, false);
    }

    /**
     * Checks for genuine adjacent electrical power (EnergyStorage EOU grid or generator/capacitor block).
     * Never accepts bare Vanilla redstone torches/levers, and ONLY extracts EOU when consume == true.
     */
    static boolean hasAdjacentElectricPower(Level level, BlockPos pos, boolean consume) {
        for (Direction dir : Direction.values()) {
            BlockPos adjPos = pos.relative(dir);
            BlockEntity adjBe = level.getBlockEntity(adjPos);
            if (adjBe instanceof EnergyStorage es) {
                if (ChemistryMath.canSupplyElectrolysisPower(
                        EnergyRegistry.ELECTRICAL_CHARGE_ID.equals(es.energyTypeId()),
                        es.canExtract(),
                        es.stored())) {
                    if (!consume || es.extract(ChemistryMath.ELECTROLYSIS_EOU_PER_TICK, false) >= ChemistryMath.ELECTROLYSIS_EOU_PER_TICK) {
                        return true;
                    }
                }
                continue;
            }
            String adjId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(adjPos).getBlock()).toString();
            if (adjId.contains("capacitor_cell") || adjId.contains("generator")) {
                return true;
            }
        }
        return false;
    }

    private static boolean tryLitmusCalibrate(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (!stack.is(ChemistryItems.LITMUS_STRIP.get())) return false;
        if (!level.isClientSide() && level instanceof ServerLevel sl && sl.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be) {
            double ph = be.livePhTenths() / 10.0;
            var cls = ChemistryMath.classifyPh(ph);
            DustParticleOptions dust = new DustParticleOptions(ChemistryItems.phIndicatorColor(cls), 1.2F);
            sl.sendParticles(dust, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 16, 0.3, 0.2, 0.3, 0.02);
            boolean calibrated = be.calibrateWithLitmus();
            if (calibrated) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 8, 0.25, 0.2, 0.25, 0.02);
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.4f);
            } else {
                sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.25f);
            }
            int pct = (be.progress() * 100) / be.maxProgress();
            player.sendOverlayMessage(Component.translatable(
                    calibrated ? "message.earth_chemistry.litmus_calibrated" : "message.earth_chemistry.litmus_station",
                    Component.translatable(be.kind().titleKey()),
                    String.format(Locale.ROOT, "%.1f", ph),
                    ChemistryItems.localizedPhClass(cls),
                    pct));
        }
        return true;
    }

    private static boolean tryCatalystOverdrive(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (!stack.is(ChemistryItems.CATALYST_CRYSTAL.get()) || !player.isShiftKeyDown()) return false;
        if (!(level.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be)) return false;
        if (be.statusCode() != ChemistryBlockEntities.STATUS_RUNNING) return false;
        if (!level.isClientSide() && level instanceof ServerLevel sl && be.injectCatalystBoost()) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            sl.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.85F, 1.45F);
            sl.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D, 16, 0.3D, 0.25D, 0.3D, 0.05D);
        }
        return true;
    }

    private static InteractionResult openMachineMenu(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be) {
            serverPlayer.openMenu(be, buf -> buf.writeBlockPos(pos));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private static void dropMachineContents(Level level, BlockPos pos, Block block) {
        level.updateNeighbourForOutputSignal(pos, block);
    }

    public static final class LabBenchBlock extends Block implements EntityBlock {
        public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
        private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 14.0D, 16.0D);

        public LabBenchBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()); }
        @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
        @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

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
            if (tryLitmusCalibrate(stack, level, pos, player)) return InteractionResult.SUCCESS;
            if (tryCatalystOverdrive(stack, level, pos, player)) return InteractionResult.SUCCESS;
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }

        @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
        @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
        }
    }

    public static final class DistillationColumnBlock extends Block implements EntityBlock {
        public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
        public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
        private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 16.0D, 15.0D);

        public DistillationColumnBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, ACTIVE); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(ACTIVE, false); }
        @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
        @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (!state.getValue(ACTIVE)) return;
            double cx = pos.getX() + 0.5D;
            double cz = pos.getZ() + 0.5D;
            level.addParticle(ParticleTypes.CLOUD, cx + (random.nextDouble() - 0.5D) * 0.25D, pos.getY() + 1.05D, cz + (random.nextDouble() - 0.5D) * 0.25D, 0.0D, 0.03D, 0.0D);
            if (random.nextFloat() < 0.35F) {
                level.addParticle(ParticleTypes.FLAME, cx + (random.nextDouble() - 0.5D) * 0.3D, pos.getY() + 0.16D, cz + (random.nextDouble() - 0.5D) * 0.3D, 0.0D, 0.01D, 0.0D);
            }
            if (random.nextFloat() < 0.12F) {
                level.playLocalSound(cx, pos.getY() + 0.5D, cz, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.35F, 1.15F, false);
            }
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
            if (tryLitmusCalibrate(stack, level, pos, player)) return InteractionResult.SUCCESS;
            if (tryCatalystOverdrive(stack, level, pos, player)) return InteractionResult.SUCCESS;
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }

        @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
        @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
        }
    }

    public static final class ElectrolysisCellBlock extends Block implements EntityBlock {
        public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
        private static final VoxelShape SHAPE = Block.box(0.5D, 0.0D, 0.5D, 15.5D, 15.0D, 15.5D);

        public ElectrolysisCellBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()); }
        @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
        @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (level.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be
                    && be.statusCode() == ChemistryBlockEntities.STATUS_RUNNING
                    && random.nextFloat() < 0.35F) {
                double x = pos.getX() + 0.3D + random.nextDouble() * 0.4D;
                double z = pos.getZ() + 0.3D + random.nextDouble() * 0.4D;
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, pos.getY() + 0.92D, z, 0.0D, 0.02D, 0.0D);
            }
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
            if (tryLitmusCalibrate(stack, level, pos, player)) return InteractionResult.SUCCESS;
            if (tryCatalystOverdrive(stack, level, pos, player)) return InteractionResult.SUCCESS;
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }

        @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
        @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
        }
    }

    public static final class LeachingVatBlock extends Block implements EntityBlock {
        public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
        public static final BooleanProperty FILLED = BooleanProperty.create("filled");
        private static final VoxelShape SHAPE = Block.box(0.5D, 0.0D, 0.5D, 15.5D, 15.5D, 15.5D);

        public LeachingVatBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILLED, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, FILLED); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(FILLED, false); }
        @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
        @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (!state.getValue(FILLED)) return;
            if (random.nextFloat() < 0.35F) {
                double x = pos.getX() + 0.25D + random.nextDouble() * 0.5D;
                double z = pos.getZ() + 0.25D + random.nextDouble() * 0.5D;
                level.addParticle(ParticleTypes.ITEM_SLIME, x, pos.getY() + 0.82D, z, 0.0D, 0.04D, 0.0D);
                level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 0.88D, z, 0.0D, 0.02D, 0.0D);
            }
        }

        @Override
        public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
            if (!level.isClientSide() && state.getValue(FILLED) && entity instanceof LivingEntity living && !entity.isSteppingCarefully()) {
                if (level instanceof ServerLevel sl && level.getGameTime() % 20 == 0) {
                    living.hurtServer(sl, sl.damageSources().magic(), 1.5F);
                    sl.sendParticles(ParticleTypes.ITEM_SLIME, entity.getX(), pos.getY() + 0.95D, entity.getZ(), 5, 0.2D, 0.1D, 0.2D, 0.03D);
                    sl.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.5F);
                }
            }
            super.stepOn(level, pos, state, entity);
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
            if (tryLitmusCalibrate(stack, level, pos, player)) return InteractionResult.SUCCESS;
            if (tryCatalystOverdrive(stack, level, pos, player)) return InteractionResult.SUCCESS;

            // Physical in-world vat pouring & loading (not sneaking): pour Acid Flask, drop Raw Ore, or load Catalyst Crystal directly!
            if (!player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof ChemistryMachineBlockEntity be) {
                if (stack.is(ChemistryItems.ACID_FLASK.get()) && be.canDirectInsert(ChemistryBlockEntities.SLOT_REAGENT, stack)) {
                    if (level instanceof ServerLevel sl && be.tryDirectInsert(ChemistryBlockEntities.SLOT_REAGENT, stack, player)) {
                        sl.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.85F, 0.95F);
                        sl.sendParticles(ParticleTypes.ITEM_SLIME, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 14, 0.25, 0.12, 0.25, 0.04);
                    }
                    return InteractionResult.SUCCESS;
                }
                if (stack.is(ChemistryItems.CATALYST_CRYSTAL.get()) && be.canDirectInsert(ChemistryBlockEntities.SLOT_CATALYST, stack)) {
                    if (level instanceof ServerLevel sl && be.tryDirectInsert(ChemistryBlockEntities.SLOT_CATALYST, stack, player)) {
                        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.8F, 1.3F);
                        sl.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 10, 0.22, 0.12, 0.22, 0.03);
                    }
                    return InteractionResult.SUCCESS;
                }
                if (be.hasAcidInside()
                        && ChemistryRecipeCatalog.acceptsSlot(ChemistryRecipeCatalog.MachineKind.LEACHING_VAT, ChemistryBlockEntities.SLOT_PRIMARY, ChemistryBlockEntities.idOf(stack))
                        && be.canDirectInsert(ChemistryBlockEntities.SLOT_PRIMARY, stack)) {
                    if (level instanceof ServerLevel sl && be.tryDirectInsert(ChemistryBlockEntities.SLOT_PRIMARY, stack, player)) {
                        sl.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.65F, 1.15F);
                        sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 10, 0.22, 0.1, 0.22, 0.04);
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return openMachineMenu(level, pos, player);
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            dropMachineContents(level, pos, this);
            super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        }

        @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
        @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
        }
    }
}
