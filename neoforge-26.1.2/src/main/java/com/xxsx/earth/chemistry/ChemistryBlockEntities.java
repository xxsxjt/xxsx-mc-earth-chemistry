package com.xxsx.earth.chemistry;

import net.minecraft.world.WorldlyContainer;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.ChemistryRecipe;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Persistent ticking BlockEntities for all 4 Earth: Chemistry v0.4.0 facilities:
 * Lab Bench, Fractional Distillation Column, Electrolysis Cell, and Leaching Vat.
 */
public final class ChemistryBlockEntities {
    public static final int SLOT_PRIMARY = 0;
    public static final int SLOT_REAGENT = 1;
    public static final int SLOT_CATALYST = 2;
    public static final int SLOT_OUT_0 = 3;
    public static final int SLOT_OUT_1 = 4;
    public static final int SLOT_COUNT = 5;
    public static final int DATA_COUNT = 5;

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_RUNNING = 1;
    public static final int STATUS_NEED_HEAT = 2;
    public static final int STATUS_NEED_POWER = 3;
    public static final int STATUS_OUTPUT_FULL = 4;
    public static final int STATUS_NO_RECIPE = 5;

    public static final int LEACH_PROCESS_TICKS = 100;
    public static final int DISTILL_PROCESS_TICKS = 80;
    public static final int ELECTROLYSIS_PROCESS_TICKS = 90;

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EarthChemistry.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> LAB_BENCH_BE =
            BLOCK_ENTITY_TYPES.register("lab_bench", () ->
                    new BlockEntityType<>(
                            (pos, state) -> new ChemistryMachineBlockEntity(ChemistryBlockEntities.LAB_BENCH_BE.get(), pos, state, MachineKind.LAB_BENCH),
                            ChemistryBlocks.LAB_BENCH.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> DISTILLATION_COLUMN_BE =
            BLOCK_ENTITY_TYPES.register("distillation_column", () ->
                    new BlockEntityType<>(
                            (pos, state) -> new ChemistryMachineBlockEntity(ChemistryBlockEntities.DISTILLATION_COLUMN_BE.get(), pos, state, MachineKind.DISTILLATION_COLUMN),
                            ChemistryBlocks.DISTILLATION_COLUMN.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> ELECTROLYSIS_CELL_BE =
            BLOCK_ENTITY_TYPES.register("electrolysis_cell", () ->
                    new BlockEntityType<>(
                            (pos, state) -> new ChemistryMachineBlockEntity(ChemistryBlockEntities.ELECTROLYSIS_CELL_BE.get(), pos, state, MachineKind.ELECTROLYSIS_CELL),
                            ChemistryBlocks.ELECTROLYSIS_CELL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> LEACHING_VAT_BE =
            BLOCK_ENTITY_TYPES.register("leaching_vat", () ->
                    new BlockEntityType<>(
                            (pos, state) -> new ChemistryMachineBlockEntity(ChemistryBlockEntities.LEACHING_VAT_BE.get(), pos, state, MachineKind.LEACHING_VAT),
                            ChemistryBlocks.LEACHING_VAT.get()));

    private ChemistryBlockEntities() {}

    public static Item purifiedPowderForOre(Item rawOre) {
        if (rawOre == Items.RAW_COPPER) return ChemistryItems.PURIFIED_COPPER_POWDER.get();
        if (rawOre == Items.RAW_GOLD) return ChemistryItems.PURIFIED_GOLD_POWDER.get();
        return ChemistryItems.PURIFIED_METAL_POWDER.get();
    }

    public static ItemStack stackForId(String itemId, int count) {
        if (itemId == null || itemId.isEmpty() || count <= 0) return ItemStack.EMPTY;
        Identifier key = Identifier.tryParse(itemId);
        if (key == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getValue(key);
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, count);
    }

    public static String idOf(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static final class ChemistryMachineBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
        private static final int[] SLOTS_INPUT = { SLOT_PRIMARY, SLOT_REAGENT, SLOT_CATALYST };
        private static final int[] SLOTS_OUTPUT = { SLOT_OUT_0, SLOT_OUT_1 };

        @Override
        public int[] getSlotsForFace(Direction side) {
            return side == Direction.DOWN ? SLOTS_OUTPUT : SLOTS_INPUT;
        }

        @Override
        public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
            return direction != Direction.DOWN && index < SLOT_OUT_0;
        }

        @Override
        public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
            return direction == Direction.DOWN && index >= SLOT_OUT_0;
        }
        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null && !level.isClientSide()) {
                Containers.dropContents(level, pos, this);
                level.updateNeighbourForOutputSignal(pos, state.getBlock());
            }
            super.preRemoveSideEffects(pos, state);
        }

        private final MachineKind kind;
        private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

        private int progress;
        private int maxProgress;
        private int statusCode = STATUS_IDLE;
        private int envValue;
        private int auxFlag;

        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> progress;
                    case 1 -> maxProgress;
                    case 2 -> statusCode;
                    case 3 -> envValue;
                    case 4 -> auxFlag;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                switch (index) {
                    case 0 -> progress = value;
                    case 1 -> maxProgress = Math.max(1, value);
                    case 2 -> statusCode = value;
                    case 3 -> envValue = value;
                    case 4 -> auxFlag = value;
                    default -> {}
                }
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };

        public ChemistryMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, MachineKind kind) {
            super(type, pos, state);
            this.kind = kind;
            this.maxProgress = kind.defaultTicks();
        }

        public MachineKind kind() {
            return kind;
        }

        public ContainerData containerData() {
            return data;
        }

        public int statusCode() { return statusCode; }
        public int progress() { return progress; }
        public int maxProgress() { return Math.max(1, maxProgress); }

        public boolean injectCatalystBoost() {
            if (statusCode != STATUS_RUNNING && items.get(SLOT_PRIMARY).isEmpty()) return false;
            this.progress = Math.min(Math.max(1, maxProgress) - 1, this.progress + Math.max(20, maxProgress / 2));
            syncToClient();
            return true;
        }

        public void syncToClient() {
            setChanged();
            if (level instanceof ServerLevel sl) {
                BlockState st = getBlockState();
                sl.sendBlockUpdated(worldPosition, st, st, Block.UPDATE_ALL);
            }
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override
        @Nullable
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        public boolean hasAcidInside() {
            return items.get(SLOT_PRIMARY).is(ChemistryItems.ACID_FLASK.get())
                    || items.get(SLOT_REAGENT).is(ChemistryItems.ACID_FLASK.get());
        }

        public static void serverTick(Level level, BlockPos pos, BlockState state, ChemistryMachineBlockEntity be) {
            be.tickMachine(level, pos, state);
        }

        private void tickMachine(Level level, BlockPos pos, BlockState state) {
            boolean dirty = false;

            // Update world-space blockstate cues
            if (kind == MachineKind.LEACHING_VAT && state.hasProperty(ChemistryBlocks.LeachingVatBlock.FILLED)) {
                boolean shouldFill = hasAcidInside() || progress > 0;
                if (state.getValue(ChemistryBlocks.LeachingVatBlock.FILLED) != shouldFill) {
                    level.setBlock(pos, state.setValue(ChemistryBlocks.LeachingVatBlock.FILLED, shouldFill), 3);
                }
            }

            String primaryId = idOf(items.get(SLOT_PRIMARY));
            String reagentId = idOf(items.get(SLOT_REAGENT));
            Optional<ChemistryRecipe> matchOpt = ChemistryRecipeCatalog.findMatch(kind, primaryId, reagentId);

            // Evaluate environment metrics even while idle so the GUI meter is always live
            double heatC = 25.0;
            boolean externalPower = false;
            boolean hasCopperElectrode = !items.get(SLOT_REAGENT).isEmpty()
                    && ChemistryRecipeCatalog.ELECTRODE_COPPER_ID.equals(reagentId);
            boolean hasCatalyst = !items.get(SLOT_CATALYST).isEmpty()
                    && ChemistryRecipeCatalog.CATALYST_CRYSTAL_ID.equals(idOf(items.get(SLOT_CATALYST)));

            switch (kind) {
                case DISTILLATION_COLUMN -> {
                    heatC = ChemistryBlocks.detectHeatBelow(level, pos);
                    envValue = (int) Math.round(heatC);
                    auxFlag = heatC >= 100.0 ? 1 : 0;
                }
                case ELECTROLYSIS_CELL -> {
                    externalPower = ChemistryBlocks.hasAdjacentElectricPower(level, pos);
                    envValue = externalPower ? 100 : (hasCopperElectrode ? 65 : 0);
                    auxFlag = externalPower ? 2 : (hasCopperElectrode ? 1 : 0);
                }
                case LEACHING_VAT -> {
                    envValue = hasCatalyst ? 100 : (hasAcidInside() ? 60 : 0);
                    auxFlag = hasCatalyst ? 1 : 0;
                }
                case LAB_BENCH -> {
                    envValue = 100;
                    auxFlag = 1;
                }
            }

            if (matchOpt.isEmpty()) {
                statusCode = (items.get(SLOT_PRIMARY).isEmpty() && items.get(SLOT_REAGENT).isEmpty())
                        ? STATUS_IDLE : STATUS_NO_RECIPE;
                if (progress != 0) {
                    progress = 0;
                    dirty = true;
                }
                updateDistillationActive(level, pos, state, false);
                if (dirty) setChanged();
                return;
            }

            ChemistryRecipe recipe = matchOpt.get();
            boolean useCatalyst = recipe.supportsCatalystBoost() && hasCatalyst;
            int out0Count = recipe.supportsCatalystBoost()
                    ? ChemistryMath.computeLeachingYield(true, useCatalyst)
                    : recipe.out0Count();
            ItemStack out0 = stackForId(recipe.out0Id(), out0Count);
            ItemStack out1 = recipe.hasSecondaryOutput() ? stackForId(recipe.out1Id(), recipe.out1Count()) : ItemStack.EMPTY;

            // Environment gates
            if (kind == MachineKind.DISTILLATION_COLUMN && heatC < 100.0) {
                statusCode = STATUS_NEED_HEAT;
                if (progress > 0) {
                    progress = Math.max(0, progress - 2);
                    dirty = true;
                }
                updateDistillationActive(level, pos, state, false);
                if (dirty) setChanged();
                return;
            }
            if (kind == MachineKind.ELECTROLYSIS_CELL && !externalPower && !hasCopperElectrode) {
                statusCode = STATUS_NEED_POWER;
                if (progress > 0) {
                    progress = Math.max(0, progress - 2);
                    dirty = true;
                }
                if (dirty) setChanged();
                return;
            }

            // Output space check
            if (!canFitOutput(SLOT_OUT_0, out0) || (!out1.isEmpty() && !canFitOutput(SLOT_OUT_1, out1))) {
                statusCode = STATUS_OUTPUT_FULL;
                updateDistillationActive(level, pos, state, false);
                return;
            }

            // Compute effective process ticks (heat speeds up distillation!)
            int effectiveMax = recipe.processTicks();
            if (kind == MachineKind.DISTILLATION_COLUMN) {
                double eff = ChemistryMath.distillationEfficiency(heatC);
                effectiveMax = Math.max(30, (int) Math.round(recipe.processTicks() * (1.25 - 0.55 * eff)));
            }
            maxProgress = effectiveMax;
            statusCode = STATUS_RUNNING;
            progress++;
            dirty = true;

            updateDistillationActive(level, pos, state, true);

            if (level instanceof ServerLevel sl && progress % 20 == 0) {
                spawnWorkingParticles(sl, pos);
            }

            if (progress >= maxProgress) {
                progress = 0;
                // Consume inputs
                items.get(SLOT_PRIMARY).shrink(1);
                if (recipe.requiresReagent()) {
                    items.get(SLOT_REAGENT).shrink(1);
                } else if (kind == MachineKind.ELECTROLYSIS_CELL && !externalPower && hasCopperElectrode) {
                    items.get(SLOT_REAGENT).shrink(1);
                }
                if (useCatalyst) {
                    items.get(SLOT_CATALYST).shrink(1);
                }
                // Insert outputs
                insertOutput(SLOT_OUT_0, out0);
                if (!out1.isEmpty()) {
                    insertOutput(SLOT_OUT_1, out1);
                }
                playCompletionSound(level, pos);
            }

            if (dirty) {
                setChanged();
            }
        }

        private void updateDistillationActive(Level level, BlockPos pos, BlockState state, boolean active) {
            if (kind == MachineKind.DISTILLATION_COLUMN && state.hasProperty(ChemistryBlocks.DistillationColumnBlock.ACTIVE)) {
                if (state.getValue(ChemistryBlocks.DistillationColumnBlock.ACTIVE) != active) {
                    level.setBlock(pos, state.setValue(ChemistryBlocks.DistillationColumnBlock.ACTIVE, active), 3);
                }
            }
        }

        private void spawnWorkingParticles(ServerLevel sl, BlockPos pos) {
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 1.05;
            double cz = pos.getZ() + 0.5;
            switch (kind) {
                case DISTILLATION_COLUMN -> sl.sendParticles(ParticleTypes.CLOUD, cx, cy, cz, 3, 0.15, 0.12, 0.15, 0.02);
                case ELECTROLYSIS_CELL -> sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 4, 0.2, 0.1, 0.2, 0.01);
                case LEACHING_VAT -> sl.sendParticles(ParticleTypes.SPLASH, cx, cy, cz, 4, 0.2, 0.08, 0.2, 0.02);
                case LAB_BENCH -> sl.sendParticles(ParticleTypes.ENCHANT, cx, cy, cz, 3, 0.18, 0.1, 0.18, 0.02);
            }
        }

        private void playCompletionSound(Level level, BlockPos pos) {
            switch (kind) {
                case DISTILLATION_COLUMN -> level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.55f, 1.25f);
                case ELECTROLYSIS_CELL -> level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.65f, 1.25f);
                case LEACHING_VAT -> level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7f, 1.05f);
                case LAB_BENCH -> level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5f, 1.2f);
            }
        }

        private boolean canFitOutput(int slot, ItemStack incoming) {
            if (incoming.isEmpty()) return true;
            ItemStack existing = items.get(slot);
            if (existing.isEmpty()) return true;
            if (!ItemStack.isSameItemSameComponents(existing, incoming)) return false;
            return existing.getCount() + incoming.getCount() <= Math.min(existing.getMaxStackSize(), getMaxStackSize());
        }

        private void insertOutput(int slot, ItemStack incoming) {
            if (incoming.isEmpty()) return;
            ItemStack existing = items.get(slot);
            if (existing.isEmpty()) {
                items.set(slot, incoming.copy());
            } else {
                existing.grow(incoming.getCount());
            }
        }

        // === MenuProvider ===
        @Override
        public Component getDisplayName() {
            return Component.translatable(kind.titleKey());
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
            return new ChemistryMachineMenu(containerId, playerInv, this, data);
        }

        // === Container ===
        @Override
        public int getContainerSize() {
            return SLOT_COUNT;
        }

        @Override
        public boolean isEmpty() {
            for (ItemStack stack : items) {
                if (!stack.isEmpty()) return false;
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack result = ContainerHelper.removeItem(items, slot, amount);
            if (!result.isEmpty()) setChanged();
            return result;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return ContainerHelper.takeItem(items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            items.set(slot, stack);
            if (stack.getCount() > getMaxStackSize()) {
                stack.setCount(getMaxStackSize());
            }
            syncToClient();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(this, player);
        }

        @Override
        public void clearContent() {
            items.clear();
            setChanged();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (slot == SLOT_OUT_0 || slot == SLOT_OUT_1) return false;
            return ChemistryRecipeCatalog.acceptsSlot(kind, slot, idOf(stack));
        }

        // === Persistence (MC 26.1.2 ValueInput/ValueOutput) ===
        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            ContainerHelper.saveAllItems(output, items);
            output.putInt("Progress", progress);
            output.putInt("MaxProgress", maxProgress);
            output.putInt("StatusCode", statusCode);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            ContainerHelper.loadAllItems(input, items);
            progress = Math.max(0, input.getIntOr("Progress", 0));
            maxProgress = Math.max(1, input.getIntOr("MaxProgress", kind.defaultTicks()));
            statusCode = Math.max(0, input.getIntOr("StatusCode", STATUS_IDLE));
        }
    }
}
