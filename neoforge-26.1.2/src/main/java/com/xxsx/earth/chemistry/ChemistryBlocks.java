package com.xxsx.earth.chemistry;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ChemistryBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EarthChemistry.MODID);

    public static final DeferredBlock<Block> LAB_BENCH = BLOCKS.registerBlock(
            "lab_bench", LabBenchBlock::new,
            () -> BlockBehaviour.Properties.of().strength(2.5f, 5.0f).sound(SoundType.WOOD).requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> DISTILLATION_COLUMN = BLOCKS.registerBlock(
            "distillation_column", DistillationColumnBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.5f, 6.0f).sound(SoundType.COPPER).requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> ELECTROLYSIS_CELL = BLOCKS.registerBlock(
            "electrolysis_cell", ElectrolysisCellBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.5f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> LEACHING_VAT = BLOCKS.registerBlock(
            "leaching_vat", LeachingVatBlock::new,
            () -> BlockBehaviour.Properties.of().strength(3.2f, 6.0f).sound(SoundType.STONE).requiresCorrectToolForDrops());

    private ChemistryBlocks() {}

    static boolean isRawOre(ItemStack stack) {
        return stack.is(Items.RAW_IRON) || stack.is(Items.RAW_COPPER) || stack.is(Items.RAW_GOLD);
    }

    static double detectHeatBelow(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        String id = BuiltInRegistries.BLOCK.getKey(below.getBlock()).toString();
        var spec = EarthCoreApi.engineering().findHeatSource(id);
        if (spec.isPresent()) return spec.get().maxTempCelsius();
        if (below.is(Blocks.FIRE) || below.is(Blocks.SOUL_FIRE) || below.is(Blocks.CAMPFIRE) || below.is(Blocks.MAGMA_BLOCK)) return 680.0;
        if (id.contains("forge_hearth")) return 1350.0;
        return 25.0;
    }

    public static final class LabBenchBlock extends Block {
        public LabBenchBlock(Properties props) { super(props); }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            ItemStack offhand = player.getOffhandItem();
            // Acid + Raw Ore -> 3x metal-specific Purified Metal Powder
            if (isRawOre(stack) && offhand.is(ChemistryItems.ACID_FLASK.get())) {
                Item purified = ChemistryBlockEntities.purifiedPowderForOre(stack.getItem());
                stack.shrink(1);
                offhand.shrink(1);
                giveOrDrop(player, new ItemStack(purified, 3));
                playEffect(level, pos, SoundEvents.BREWING_STAND_BREW, ParticleTypes.HAPPY_VILLAGER);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_refined", 3));
                return InteractionResult.SUCCESS;
            }
            // Alkali Salt + Bone Meal / Clay -> 2x Refined Flux
            if (stack.is(ChemistryItems.ALKALI_SALT.get()) && (offhand.is(Items.BONE_MEAL) || offhand.is(Items.CLAY_BALL))) {
                stack.shrink(1);
                offhand.shrink(1);
                giveOrDrop(player, new ItemStack(ChemistryItems.REFINED_FLUX.get(), 2));
                playEffect(level, pos, SoundEvents.BREWING_STAND_BREW, ParticleTypes.ENCHANT);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_flux"));
                return InteractionResult.SUCCESS;
            }
            // Redstone + Glowstone -> Catalyst Crystal
            if (stack.is(Items.REDSTONE) && offhand.is(Items.GLOWSTONE_DUST)) {
                stack.shrink(1);
                offhand.shrink(1);
                giveOrDrop(player, new ItemStack(ChemistryItems.CATALYST_CRYSTAL.get(), 1));
                playEffect(level, pos, SoundEvents.AMETHYST_BLOCK_CHIME, ParticleTypes.ENCHANT);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_catalyst"));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_hint"));
            return InteractionResult.CONSUME;
        }
    }

    public static final class DistillationColumnBlock extends Block implements EntityBlock {
        public DistillationColumnBlock(Properties props) { super(props); }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ChemistryBlockEntities.DistillationColumnBlockEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide()) return null;
            return type == ChemistryBlockEntities.DISTILLATION_COLUMN_BE.get()
                    ? (lvl, p, st, be) -> ChemistryBlockEntities.DistillationColumnBlockEntity.serverTick(
                            lvl, p, st, (ChemistryBlockEntities.DistillationColumnBlockEntity) be)
                    : null;
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (!(level.getBlockEntity(pos) instanceof ChemistryBlockEntities.DistillationColumnBlockEntity be)) {
                return InteractionResult.PASS;
            }
            if (!be.outputStack().isEmpty()) {
                ItemStack out = be.takeOutput();
                giveOrDrop(player, out);
                playEffect(level, pos, SoundEvents.ITEM_PICKUP, ParticleTypes.HAPPY_VILLAGER);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.distill_collected", out.getCount()));
                return InteractionResult.SUCCESS;
            }
            if (stack.is(Items.WATER_BUCKET)) {
                if (be.addWaterBatch()) {
                    if (!player.isCreative()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                    double heat = detectHeatBelow(level, pos);
                    playEffect(level, pos, SoundEvents.BUCKET_EMPTY, ParticleTypes.SPLASH);
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.distill_loaded", be.waterBatches(), (int) heat));
                    return InteractionResult.SUCCESS;
                }
            }
            double heat = detectHeatBelow(level, pos);
            int pct = (be.progressTicks() * 100) / ChemistryBlockEntities.DISTILL_PROCESS_TICKS;
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.distill_status", be.waterBatches(), pct, (int) heat));
            return InteractionResult.CONSUME;
        }
    }

    public static final class ElectrolysisCellBlock extends Block {
        public ElectrolysisCellBlock(Properties props) { super(props); }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            boolean powered = level.hasNeighborSignal(pos);
            if (!powered) {
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_need_power"));
                return InteractionResult.CONSUME;
            }
            if (stack.is(Items.WATER_BUCKET)) {
                if (!player.isCreative()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                giveOrDrop(player, new ItemStack(ChemistryItems.ACID_FLASK.get(), 2));
                giveOrDrop(player, new ItemStack(ChemistryItems.ALKALI_SALT.get(), 1));
                playEffect(level, pos, SoundEvents.BREWING_STAND_BREW, ParticleTypes.ELECTRIC_SPARK);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_done"));
                return InteractionResult.SUCCESS;
            }
            if (stack.is(ChemistryItems.ALKALI_SALT.get())) {
                stack.shrink(1);
                giveOrDrop(player, new ItemStack(ChemistryItems.ACID_FLASK.get(), 1));
                playEffect(level, pos, SoundEvents.BREWING_STAND_BREW, ParticleTypes.ELECTRIC_SPARK);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_acid"));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_hint"));
            return InteractionResult.CONSUME;
        }
    }

    public static final class LeachingVatBlock extends Block implements EntityBlock {
        public LeachingVatBlock(Properties props) { super(props); }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new ChemistryBlockEntities.LeachingVatBlockEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide()) return null;
            return type == ChemistryBlockEntities.LEACHING_VAT_BE.get()
                    ? (lvl, p, st, be) -> ChemistryBlockEntities.LeachingVatBlockEntity.serverTick(
                            lvl, p, st, (ChemistryBlockEntities.LeachingVatBlockEntity) be)
                    : null;
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (!(level.getBlockEntity(pos) instanceof ChemistryBlockEntities.LeachingVatBlockEntity be)) {
                return InteractionResult.PASS;
            }
            if (!be.outputStack().isEmpty()) {
                ItemStack out = be.takeOutput();
                giveOrDrop(player, out);
                playEffect(level, pos, SoundEvents.ITEM_PICKUP, ParticleTypes.HAPPY_VILLAGER);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_collected", out.getCount()));
                return InteractionResult.SUCCESS;
            }
            if (stack.is(ChemistryItems.ACID_FLASK.get())) {
                if (!player.isCreative()) stack.shrink(1);
                be.addAcidCharges(4);
                playEffect(level, pos, SoundEvents.BUCKET_EMPTY, ParticleTypes.ITEM_SLIME);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_charged", be.acidCharges()));
                return InteractionResult.SUCCESS;
            }
            if (isRawOre(stack)) {
                if (be.insertOre(stack)) {
                    if (!player.isCreative()) stack.shrink(1);
                    playEffect(level, pos, SoundEvents.BREWING_STAND_BREW, ParticleTypes.BUBBLE_POP);
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_started", be.acidCharges()));
                    return InteractionResult.SUCCESS;
                }
            }
            int pct = (be.progressTicks() * 100) / ChemistryBlockEntities.LEACH_PROCESS_TICKS;
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_status", be.acidCharges(), pct));
            return InteractionResult.CONSUME;
        }
    }

    static void giveOrDrop(Player player, ItemStack reward) {
        if (!player.getInventory().add(reward)) {
            player.drop(reward, false);
        }
    }

    static void playEffect(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent sound,
                           net.minecraft.core.particles.SimpleParticleType particle) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8f, 1.05f);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(particle, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 10, 0.25, 0.15, 0.25, 0.02);
        }
    }
}
