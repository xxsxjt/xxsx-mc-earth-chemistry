package com.xxsx.earth.chemistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Persistent ticking BlockEntities for Earth: Chemistry v0.2.0.
 */
public final class ChemistryBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EarthChemistry.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LeachingVatBlockEntity>> LEACHING_VAT_BE =
            BLOCK_ENTITY_TYPES.register("leaching_vat", () -> new BlockEntityType<>(
                    LeachingVatBlockEntity::new, ChemistryBlocks.LEACHING_VAT.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DistillationColumnBlockEntity>> DISTILLATION_COLUMN_BE =
            BLOCK_ENTITY_TYPES.register("distillation_column", () -> new BlockEntityType<>(
                    DistillationColumnBlockEntity::new, ChemistryBlocks.DISTILLATION_COLUMN.get()));

    public static final int LEACH_PROCESS_TICKS = 100;
    public static final int DISTILL_PROCESS_TICKS = 80;

    private ChemistryBlockEntities() {}

    public static Item purifiedPowderForOre(Item rawOre) {
        if (rawOre == Items.RAW_COPPER) return ChemistryItems.PURIFIED_COPPER_POWDER.get();
        if (rawOre == Items.RAW_GOLD) return ChemistryItems.PURIFIED_GOLD_POWDER.get();
        return ChemistryItems.PURIFIED_METAL_POWDER.get();
    }

    /** Pure logic helper for leaching batch yield calculation (unit-tested). */
    public static int computeLeachingYield(boolean hasAcidCharge, boolean hasCatalystBoost) {
        if (!hasAcidCharge) return 0;
        return hasCatalystBoost ? 3 : 2;
    }

    public static final class LeachingVatBlockEntity extends BlockEntity {
        private int acidCharges;
        private ItemStack inputStack = ItemStack.EMPTY;
        private ItemStack outputStack = ItemStack.EMPTY;
        private int progressTicks;

        public LeachingVatBlockEntity(BlockPos pos, BlockState state) {
            super(LEACHING_VAT_BE.get(), pos, state);
        }

        public int acidCharges() { return acidCharges; }
        public int progressTicks() { return progressTicks; }
        public ItemStack inputStack() { return inputStack; }
        public ItemStack outputStack() { return outputStack; }

        public void addAcidCharges(int amount) {
            this.acidCharges = Math.min(16, this.acidCharges + amount);
            setChanged();
        }

        public boolean insertOre(ItemStack ore) {
            if (!inputStack.isEmpty() || !outputStack.isEmpty() || acidCharges <= 0) {
                return false;
            }
            this.inputStack = ore.copyWithCount(1);
            this.progressTicks = 0;
            setChanged();
            return true;
        }

        public ItemStack takeOutput() {
            ItemStack out = this.outputStack;
            this.outputStack = ItemStack.EMPTY;
            setChanged();
            return out;
        }

        public static void serverTick(Level level, BlockPos pos, BlockState state, LeachingVatBlockEntity be) {
            if (be.inputStack.isEmpty() || be.acidCharges <= 0) {
                return;
            }
            be.progressTicks++;
            if (level instanceof ServerLevel sl && be.progressTicks % 20 == 0) {
                sl.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.01);
            }
            if (be.progressTicks >= LEACH_PROCESS_TICKS) {
                Item purified = purifiedPowderForOre(be.inputStack.getItem());
                int yield = computeLeachingYield(true, false);
                be.outputStack = new ItemStack(purified, yield);
                be.inputStack = ItemStack.EMPTY;
                be.acidCharges = Math.max(0, be.acidCharges - 1);
                be.progressTicks = 0;
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7f, 1.15f);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 8, 0.25, 0.15, 0.25, 0.02);
                }
                be.setChanged();
            }
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("acid_charges", acidCharges);
            output.putInt("progress_ticks", progressTicks);
            output.storeNullable("input_stack", ItemStack.CODEC, inputStack.isEmpty() ? null : inputStack);
            output.storeNullable("output_stack", ItemStack.CODEC, outputStack.isEmpty() ? null : outputStack);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            acidCharges = Math.max(0, input.getIntOr("acid_charges", 0));
            progressTicks = Math.max(0, input.getIntOr("progress_ticks", 0));
            inputStack = input.read("input_stack", ItemStack.CODEC).orElse(ItemStack.EMPTY);
            outputStack = input.read("output_stack", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        }
    }

    public static final class DistillationColumnBlockEntity extends BlockEntity {
        private int waterBatches;
        private int progressTicks;
        private ItemStack outputStack = ItemStack.EMPTY;

        public DistillationColumnBlockEntity(BlockPos pos, BlockState state) {
            super(DISTILLATION_COLUMN_BE.get(), pos, state);
        }

        public int waterBatches() { return waterBatches; }
        public int progressTicks() { return progressTicks; }
        public ItemStack outputStack() { return outputStack; }

        public boolean addWaterBatch() {
            if (waterBatches >= 8) return false;
            waterBatches++;
            setChanged();
            return true;
        }

        public ItemStack takeOutput() {
            ItemStack out = this.outputStack;
            this.outputStack = ItemStack.EMPTY;
            setChanged();
            return out;
        }

        public static void serverTick(Level level, BlockPos pos, BlockState state, DistillationColumnBlockEntity be) {
            if (be.waterBatches <= 0 || !be.outputStack.isEmpty()) {
                return;
            }
            double heatC = ChemistryBlocks.detectHeatBelow(level, pos);
            if (heatC < 100.0) {
                return;
            }
            be.progressTicks++;
            if (level instanceof ServerLevel sl && be.progressTicks % 20 == 0) {
                sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 3, 0.15, 0.15, 0.15, 0.02);
            }
            if (be.progressTicks >= DISTILL_PROCESS_TICKS) {
                be.waterBatches--;
                be.progressTicks = 0;
                be.outputStack = new ItemStack(ChemistryItems.ALKALI_SALT.get(), 2);
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.25f);
                be.setChanged();
            }
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("water_batches", waterBatches);
            output.putInt("progress_ticks", progressTicks);
            output.storeNullable("output_stack", ItemStack.CODEC, outputStack.isEmpty() ? null : outputStack);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            waterBatches = Math.max(0, input.getIntOr("water_batches", 0));
            progressTicks = Math.max(0, input.getIntOr("progress_ticks", 0));
            outputStack = input.read("output_stack", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        }
    }
}
