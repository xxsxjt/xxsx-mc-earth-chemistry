package com.xxsx.earth.chemistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import net.minecraft.core.registries.BuiltInRegistries;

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
        if (below.is(Blocks.FIRE) || below.is(Blocks.SOUL_FIRE)) return 680.0;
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

            // Acid + Raw Ore -> 3x Purified Metal Powder
            if (isRawOre(stack) && offhand.is(ChemistryItems.ACID_FLASK.get())) {
                stack.shrink(1);
                offhand.shrink(1);
                giveOrDrop(player, new ItemStack(ChemistryItems.PURIFIED_METAL_POWDER.get(), 3));
                playEffect(level, pos, SoundEvents.BREWING_STAND_BREW, ParticleTypes.HAPPY_VILLAGER);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_refined", 3));
                return InteractionResult.SUCCESS;
            }
            // Alkali Salt + Bone Meal / Clay -> 2x Refined Flux (synergy with earth_forging!)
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
                playEffect(level, pos, SoundEvents.AMETHYST_BLOCK_CHIME, ParticleTypes.END_ROD);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_catalyst"));
                return InteractionResult.SUCCESS;
            }
            // Glass Bottle + Blaze Powder / Gunpowder / Redstone -> Acid Flask
            if (stack.is(Items.GLASS_BOTTLE) && (offhand.is(Items.GUNPOWDER) || offhand.is(Items.BLAZE_POWDER) || offhand.is(Items.REDSTONE))) {
                stack.shrink(1);
                offhand.shrink(1);
                giveOrDrop(player, new ItemStack(ChemistryItems.ACID_FLASK.get(), 1));
                playEffect(level, pos, SoundEvents.BOTTLE_FILL, ParticleTypes.BUBBLE_POP);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_acid"));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.lab_hint"));
            return InteractionResult.CONSUME;
        }
    }

    public static final class DistillationColumnBlock extends Block {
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
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            double temp = detectHeatBelow(level, pos);
            double eff = ChemistryMath.distillationEfficiency(temp);
            if (eff <= 0.0) {
                level.setBlock(pos, state.setValue(ACTIVE, false), 3);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.distill_need_heat"));
                return InteractionResult.CONSUME;
            }
            level.setBlock(pos, state.setValue(ACTIVE, true), 3);
            if (stack.is(Items.WATER_BUCKET)) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                giveOrDrop(player, new ItemStack(ChemistryItems.ALKALI_SALT.get(), eff >= 0.7 ? 3 : 2));
                playEffect(level, pos, SoundEvents.FIRE_EXTINGUISH, ParticleTypes.CLOUD);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.distill_brine", (int) temp));
                return InteractionResult.SUCCESS;
            }
            if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
                stack.shrink(1);
                giveOrDrop(player, new ItemStack(ChemistryItems.ACID_FLASK.get(), 1));
                giveOrDrop(player, new ItemStack(ChemistryItems.REFINED_FLUX.get(), 1));
                playEffect(level, pos, SoundEvents.BREWING_STAND_BREW, ParticleTypes.SMOKE);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.distill_coal", (int) temp));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.distill_ready", (int) temp));
            return InteractionResult.CONSUME;
        }
    }

    public static final class ElectrolysisCellBlock extends Block {
        public ElectrolysisCellBlock(Properties props) { super(props); }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            boolean powered = level.hasNeighborSignal(pos) || player.getOffhandItem().is(Items.REDSTONE) || player.getOffhandItem().is(ChemistryItems.CATALYST_CRYSTAL.get());
            if (!powered) {
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_need_power"));
                return InteractionResult.CONSUME;
            }
            boolean hasCatalyst = player.getOffhandItem().is(ChemistryItems.CATALYST_CRYSTAL.get());
            if (isRawOre(stack)) {
                stack.shrink(1);
                if (!level.hasNeighborSignal(pos) && !player.getOffhandItem().isEmpty()) {
                    player.getOffhandItem().shrink(1);
                }
                int yield = ChemistryMath.computeRefiningYield(false, 25.0, hasCatalyst);
                giveOrDrop(player, new ItemStack(ChemistryItems.PURIFIED_METAL_POWDER.get(), yield));
                playEffect(level, pos, SoundEvents.BEACON_ACTIVATE, ParticleTypes.ELECTRIC_SPARK);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_done", yield));
                return InteractionResult.SUCCESS;
            }
            if (stack.is(Items.WATER_BUCKET)) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                giveOrDrop(player, new ItemStack(ChemistryItems.ALKALI_SALT.get(), 2));
                giveOrDrop(player, new ItemStack(ChemistryItems.ACID_FLASK.get(), 1));
                playEffect(level, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, ParticleTypes.ELECTRIC_SPARK);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_brine"));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.electrolysis_hint"));
            return InteractionResult.CONSUME;
        }
    }

    public static final class LeachingVatBlock extends Block {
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
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            boolean filled = state.getValue(FILLED);
            if (!filled && stack.is(ChemistryItems.ACID_FLASK.get())) {
                stack.shrink(1);
                level.setBlock(pos, state.setValue(FILLED, true), 3);
                playEffect(level, pos, SoundEvents.BUCKET_EMPTY, ParticleTypes.BUBBLE_POP);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_filled"));
                return InteractionResult.SUCCESS;
            }
            if (filled && stack.is(ChemistryItems.LITMUS_STRIP.get())) {
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.litmus_vat_acid"));
                return InteractionResult.SUCCESS;
            }
            if (filled && isRawOre(stack)) {
                stack.shrink(1);
                double temp = detectHeatBelow(level, pos);
                int yield = ChemistryMath.computeRefiningYield(true, temp, player.getOffhandItem().is(ChemistryItems.CATALYST_CRYSTAL.get()));
                giveOrDrop(player, new ItemStack(ChemistryItems.PURIFIED_METAL_POWDER.get(), yield));
                level.setBlock(pos, state.setValue(FILLED, false), 3);
                playEffect(level, pos, SoundEvents.LAVA_EXTINGUISH, ParticleTypes.CLOUD);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_leached", yield));
                return InteractionResult.SUCCESS;
            }
            if (filled && stack.is(ChemistryItems.ALKALI_SALT.get())) {
                stack.shrink(1);
                double kj = ChemistryMath.neutralizationEnthalpyKj(1.0, 1.0);
                giveOrDrop(player, new ItemStack(ChemistryItems.REFINED_FLUX.get(), 2));
                level.setBlock(pos, state.setValue(FILLED, false), 3);
                playEffect(level, pos, SoundEvents.FIRE_EXTINGUISH, ParticleTypes.CLOUD);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_neutralized", String.format("%.1f", kj)));
                return InteractionResult.SUCCESS;
            }
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.vat_hint"));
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
