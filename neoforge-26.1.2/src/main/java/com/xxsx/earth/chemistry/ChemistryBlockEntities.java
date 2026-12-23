package com.xxsx.earth.chemistry;

import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.ChemistryRecipe;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Unified BlockEntity for all 4 Earth: Chemistry v0.9.5 workstations:
 * - Full WorldlyContainer directional hopper automation (UP=primary, SIDES=reagent/electrode/catalyst, DOWN=outputs only)
 * - Distillation Column dynamic Vapor Pressure (45-80 sweet spot = +35% speed + 35% bonus yield; >=92 overpressure slows until [Vent])
 * - Honest Electrolysis power (External EOU Grid 1.5x w/ zero idle drain, Galvanic Cell 1.25x 4-charge, Copper 1.0x)
 * - Live pH telemetry + once-per-batch Litmus titration calibration + Leaching Vat physical pouring/loading
 */
public final class ChemistryBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EarthChemistry.MODID);

    public static final int SLOT_PRIMARY = 0;
    public static final int SLOT_REAGENT = 1;
    public static final int SLOT_CATALYST = 2;
    public static final int SLOT_OUT_0 = 3;
    public static final int SLOT_OUT_1 = 4;
    public static final int SLOT_COUNT = 5;

    public static final int DATA_COUNT = 7;

    private static final int[] SLOTS_TOP = new int[]{SLOT_PRIMARY};
    private static final int[] SLOTS_SIDE = new int[]{SLOT_REAGENT, SLOT_CATALYST};
    private static final int[] SLOTS_BOTTOM = new int[]{SLOT_OUT_0, SLOT_OUT_1};

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_RUNNING = 1;
    public static final int STATUS_NEED_HEAT = 2;
    public static final int STATUS_NEED_POWER = 3;
    public static final int STATUS_OUTPUT_FULL = 4;
    public static final int STATUS_NO_RECIPE = 5;

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> LAB_BENCH_BE =
            BLOCK_ENTITY_TYPES.register("lab_bench", () -> new BlockEntityType<>(
                    (pos, state) -> new ChemistryMachineBlockEntity(
                            ChemistryBlockEntities.LAB_BENCH_BE.get(), pos, state, MachineKind.LAB_BENCH),
                    ChemistryBlocks.LAB_BENCH.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> DISTILLATION_COLUMN_BE =
            BLOCK_ENTITY_TYPES.register("distillation_column", () -> new BlockEntityType<>(
                    (pos, state) -> new ChemistryMachineBlockEntity(
                            ChemistryBlockEntities.DISTILLATION_COLUMN_BE.get(), pos, state, MachineKind.DISTILLATION_COLUMN),
                    ChemistryBlocks.DISTILLATION_COLUMN.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> ELECTROLYSIS_CELL_BE =
            BLOCK_ENTITY_TYPES.register("electrolysis_cell", () -> new BlockEntityType<>(
                    (pos, state) -> new ChemistryMachineBlockEntity(
                            ChemistryBlockEntities.ELECTROLYSIS_CELL_BE.get(), pos, state, MachineKind.ELECTROLYSIS_CELL),
                    ChemistryBlocks.ELECTROLYSIS_CELL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChemistryMachineBlockEntity>> LEACHING_VAT_BE =
            BLOCK_ENTITY_TYPES.register("leaching_vat", () -> new BlockEntityType<>(
                    (pos, state) -> new ChemistryMachineBlockEntity(
                            ChemistryBlockEntities.LEACHING_VAT_BE.get(), pos, state, MachineKind.LEACHING_VAT),
                    ChemistryBlocks.LEACHING_VAT.get()));

    private ChemistryBlockEntities() {}

    public static String idOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static ItemStack stackForId(String itemId, int count) {
        if (itemId == null || itemId.isEmpty() || count <= 0) return ItemStack.EMPTY;
        Identifier rl = Identifier.tryParse(itemId);
        if (rl == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, count);
    }

    public static final class ChemistryMachineBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
        private final MachineKind kind;
        private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

        private int progress;
        private int maxProgress;
        private int statusCode = STATUS_IDLE;
        private int envValue;
        private int auxFlag;
        private int livePhTenths = 70;
        private int vaporPressure = 0;
        private boolean calibratedThisBatch = false;
        private long lastAssistGameTime = -40L;

        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> progress;
                    case 1 -> maxProgress;
                    case 2 -> statusCode;
                    case 3 -> envValue;
                    case 4 -> auxFlag;
                    case 5 -> livePhTenths;
                    case 6 -> vaporPressure;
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
                    case 5 -> livePhTenths = value;
                    case 6 -> vaporPressure = value;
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

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (this.level != null && !this.level.isClientSide()) {
                Containers.dropContents(this.level, pos, this);
            }
            super.preRemoveSideEffects(pos, state);
        }

        public MachineKind kind() { return kind; }
        public ContainerData containerData() { return data; }
        public int statusCode() { return statusCode; }
        public int progress() { return progress; }
        public int maxProgress() { return Math.max(1, maxProgress); }
        public int livePhTenths() { return livePhTenths; }
        public int vaporPressure() { return vaporPressure; }

        public boolean canDirectInsert(int slot, ItemStack incoming) {
            if (incoming.isEmpty() || !canPlaceItem(slot, incoming)) return false;
            ItemStack existing = items.get(slot);
            if (existing.isEmpty()) return true;
            return ItemStack.isSameItemSameComponents(existing, incoming)
                    && existing.getCount() < Math.min(existing.getMaxStackSize(), getMaxStackSize());
        }

        public boolean tryDirectInsert(int slot, ItemStack handStack, Player player) {
            if (!canDirectInsert(slot, handStack)) return false;
            ItemStack existing = items.get(slot);
            if (existing.isEmpty()) {
                items.set(slot, handStack.copyWithCount(1));
            } else {
                existing.grow(1);
            }
            if (!player.isCreative()) {
                handStack.shrink(1);
            }
            syncToClient();
            return true;
        }

        public boolean calibrateWithLitmus() {
            if (statusCode != STATUS_RUNNING || calibratedThisBatch) return false;
            calibratedThisBatch = true;
            int bonus = Math.max(12, (int) Math.round(maxProgress() * 0.25));
            this.progress = Math.min(maxProgress() - 1, this.progress + bonus);
            syncToClient();
            return true;
        }

        public boolean injectCatalystBoost() {
            if (statusCode != STATUS_RUNNING && items.get(SLOT_PRIMARY).isEmpty()) return false;
            this.progress = Math.min(Math.max(1, maxProgress) - 1, this.progress + Math.max(20, maxProgress / 2));
            syncToClient();
            return true;
        }

        /**
         * Station-specific interactive GUI control:
         * - Distillation Column [Vent]: releases over-pressure cleanly into the 45-80 optimal sweet spot (+18% surge)
         * - Electrolysis Cell [Pulse]: reverses electrode polarity to clear polarization (+20% surge)
         * - Lab Bench [Stir] / Leaching Vat [Swirl]: vigorous manual agitation (+18% surge)
         */
        public boolean performManualAssist(Player player) {
            if (!(level instanceof ServerLevel sl)) return false;
            if (statusCode != STATUS_RUNNING && !(kind == MachineKind.DISTILLATION_COLUMN && vaporPressure >= 65)) {
                return false;
            }
            long now = sl.getGameTime();
            if (now - lastAssistGameTime < 20L) return false;
            lastAssistGameTime = now;

            double cx = worldPosition.getX() + 0.5;
            double cy = worldPosition.getY() + 1.05;
            double cz = worldPosition.getZ() + 0.5;

            if (kind == MachineKind.DISTILLATION_COLUMN) {
                // Physical pressure-relief valve: drops high pressure straight into optimal 55 sweet-spot!
                this.vaporPressure = Math.min(this.vaporPressure, 55);
                if (statusCode == STATUS_RUNNING) {
                    int step = Math.max(10, (int) Math.round(maxProgress() * 0.18));
                    this.progress = Math.min(maxProgress() - 1, this.progress + step);
                }
                sl.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.35F);
                sl.sendParticles(ParticleTypes.CLOUD, cx, cy + 0.15, cz, 14, 0.22, 0.22, 0.22, 0.04);
                syncToClient();
                return true;
            }

            int step = Math.max(8, (int) Math.round(maxProgress() * (kind == MachineKind.ELECTROLYSIS_CELL ? 0.20 : 0.18)));
            this.progress = Math.min(maxProgress() - 1, this.progress + step);
            switch (kind) {
                case LAB_BENCH -> {
                    sl.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.55F, 1.35F);
                    sl.sendParticles(ParticleTypes.ENCHANT, cx, cy, cz, 8, 0.2, 0.15, 0.2, 0.03);
                }
                case ELECTROLYSIS_CELL -> {
                    sl.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.55F, 1.65F);
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 12, 0.22, 0.15, 0.22, 0.04);
                }
                case LEACHING_VAT -> {
                    sl.playSound(null, worldPosition, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.65F, 1.2F);
                    sl.sendParticles(ParticleTypes.ITEM_SLIME, cx, cy, cz, 10, 0.22, 0.12, 0.22, 0.03);
                }
                default -> {}
            }
            syncToClient();
            return true;
        }

        public void syncToClient() {
            setChanged();
            if (level instanceof ServerLevel sl) {
                BlockState st = getBlockState();
                sl.sendBlockUpdated(worldPosition, st, st, Block.UPDATE_ALL);
                sl.updateNeighbourForOutputSignal(worldPosition, st.getBlock());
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

        public boolean hasAlkaliInside() {
            return items.get(SLOT_PRIMARY).is(ChemistryItems.ALKALI_SALT.get())
                    || items.get(SLOT_REAGENT).is(ChemistryItems.ALKALI_SALT.get());
        }

        private int computeLivePhTenths() {
            boolean acid = hasAcidInside();
            boolean alkali = hasAlkaliInside();
            if (acid && alkali) return 70;
            if (acid) return kind == MachineKind.LEACHING_VAT ? 15 : 22;
            if (alkali) return 115;
            if (kind == MachineKind.ELECTROLYSIS_CELL && statusCode == STATUS_RUNNING) return 45;
            if (kind == MachineKind.DISTILLATION_COLUMN && statusCode == STATUS_RUNNING) return 82;
            return 70;
        }

        public static void serverTick(Level level, BlockPos pos, BlockState state, ChemistryMachineBlockEntity be) {
            be.tickMachine(level, pos, state);
        }

        private void tickMachine(Level level, BlockPos pos, BlockState state) {
            boolean dirty = false;
            int prevStatus = statusCode;

            if (kind == MachineKind.LEACHING_VAT && state.hasProperty(ChemistryBlocks.LeachingVatBlock.FILLED)) {
                boolean shouldFill = hasAcidInside() || progress > 0;
                if (state.getValue(ChemistryBlocks.LeachingVatBlock.FILLED) != shouldFill) {
                    level.setBlock(pos, state.setValue(ChemistryBlocks.LeachingVatBlock.FILLED, shouldFill), 3);
                }
            }

            String primaryId = idOf(items.get(SLOT_PRIMARY));
            String reagentId = idOf(items.get(SLOT_REAGENT));
            Optional<ChemistryRecipe> matchOpt = ChemistryRecipeCatalog.findMatch(kind, primaryId, reagentId);

            double heatC = 25.0;
            boolean externalPower = false;
            boolean hasCopperElectrode = !items.get(SLOT_REAGENT).isEmpty()
                    && ChemistryRecipeCatalog.ELECTRODE_COPPER_ID.equals(reagentId);
            boolean hasGalvanicCell = !items.get(SLOT_REAGENT).isEmpty()
                    && ChemistryRecipeCatalog.GALVANIC_CELL_ID.equals(reagentId);
            boolean hasCatalyst = !items.get(SLOT_CATALYST).isEmpty()
                    && ChemistryRecipeCatalog.CATALYST_CRYSTAL_ID.equals(idOf(items.get(SLOT_CATALYST)));

            switch (kind) {
                case DISTILLATION_COLUMN -> {
                    heatC = ChemistryBlocks.detectHeatBelow(level, pos);
                    envValue = (int) Math.round(heatC);
                    auxFlag = heatC >= 100.0 ? 1 : 0;
                }
                case ELECTROLYSIS_CELL -> {
                    externalPower = ChemistryBlocks.hasAdjacentElectricPower(level, pos, false);
                    envValue = externalPower ? 100 : (hasGalvanicCell ? 85 : (hasCopperElectrode ? 65 : 0));
                    auxFlag = externalPower ? 2 : (hasGalvanicCell ? 3 : (hasCopperElectrode ? 1 : 0));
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
                livePhTenths = computeLivePhTenths();
                calibratedThisBatch = false;
                if (kind == MachineKind.DISTILLATION_COLUMN && vaporPressure > 0 && level.getGameTime() % 4 == 0) {
                    vaporPressure = Math.max(0, vaporPressure - 2);
                    dirty = true;
                }
                if (progress != 0) {
                    progress = 0;
                    dirty = true;
                }
                updateDistillationActive(level, pos, state, false);
                if (dirty || prevStatus != statusCode) syncToClient();
                return;
            }

            ChemistryRecipe recipe = matchOpt.get();
            boolean useCatalyst = recipe.supportsCatalystBoost() && hasCatalyst;
            int out0Count = recipe.supportsCatalystBoost()
                    ? ChemistryMath.computeLeachingYield(true, useCatalyst)
                    : recipe.out0Count();
            ItemStack out0 = stackForId(recipe.out0Id(), out0Count);
            ItemStack out1 = recipe.hasSecondaryOutput() ? stackForId(recipe.out1Id(), recipe.out1Count()) : ItemStack.EMPTY;

            if (kind == MachineKind.DISTILLATION_COLUMN && heatC < 100.0) {
                statusCode = STATUS_NEED_HEAT;
                livePhTenths = computeLivePhTenths();
                if (vaporPressure > 0 && level.getGameTime() % 3 == 0) {
                    vaporPressure = Math.max(0, vaporPressure - 2);
                    dirty = true;
                }
                if (progress > 0) {
                    progress = Math.max(0, progress - 2);
                    dirty = true;
                }
                updateDistillationActive(level, pos, state, false);
                if (dirty || prevStatus != statusCode) syncToClient();
                return;
            }
            if (kind == MachineKind.ELECTROLYSIS_CELL && !externalPower && !hasGalvanicCell && !hasCopperElectrode) {
                statusCode = STATUS_NEED_POWER;
                livePhTenths = computeLivePhTenths();
                if (progress > 0) {
                    progress = Math.max(0, progress - 2);
                    dirty = true;
                }
                if (dirty || prevStatus != statusCode) syncToClient();
                return;
            }

            if (!canFitOutput(SLOT_OUT_0, out0) || (!out1.isEmpty() && !canFitOutput(SLOT_OUT_1, out1))) {
                statusCode = STATUS_OUTPUT_FULL;
                livePhTenths = computeLivePhTenths();
                updateDistillationActive(level, pos, state, false);
                if (prevStatus != statusCode) syncToClient();
                return;
            }

            int effectiveMax = recipe.processTicks();
            boolean distillationSweetSpot = false;
            if (kind == MachineKind.DISTILLATION_COLUMN) {
                // Build dynamic vapor pressure over active heat
                if (level.getGameTime() % 3 == 0) {
                    int gain = heatC >= 900.0 ? 3 : (heatC >= 500.0 ? 2 : 1);
                    vaporPressure = Math.min(100, vaporPressure + gain);
                }
                double eff = ChemistryMath.distillationEfficiency(heatC);
                double timeScale = 1.25 - 0.55 * eff;
                if (vaporPressure >= 45 && vaporPressure <= 80) {
                    distillationSweetSpot = true;
                    timeScale *= 0.74; // Sweet-spot bonus speed!
                } else if (vaporPressure >= 92) {
                    timeScale *= 1.55; // Over-pressurized choke until vented!
                    if (level instanceof ServerLevel sl && level.getGameTime() % 18 == 0) {
                        sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 6, 0.2, 0.15, 0.2, 0.05);
                        sl.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.7F);
                    }
                }
                effectiveMax = Math.max(28, (int) Math.round(recipe.processTicks() * timeScale));
            } else if (kind == MachineKind.ELECTROLYSIS_CELL) {
                if (externalPower) {
                    ChemistryBlocks.hasAdjacentElectricPower(level, pos, true);
                    effectiveMax = Math.max(30, (int) Math.round(recipe.processTicks() * 0.67));
                } else if (hasGalvanicCell) {
                    effectiveMax = Math.max(35, (int) Math.round(recipe.processTicks() * 0.80));
                }
            }

            maxProgress = effectiveMax;
            statusCode = STATUS_RUNNING;
            livePhTenths = computeLivePhTenths();
            progress++;
            dirty = true;

            updateDistillationActive(level, pos, state, true);

            if (level instanceof ServerLevel sl && progress % 20 == 0) {
                spawnWorkingParticles(sl, pos);
            }

            if (progress >= maxProgress) {
                progress = 0;
                calibratedThisBatch = false;

                // Distillation sweet-spot reward: 35% chance for +1 extra primary distillate!
                if (distillationSweetSpot && level.getRandom().nextFloat() < 0.35F) {
                    ItemStack boosted = out0.copyWithCount(out0.getCount() + 1);
                    if (canFitOutput(SLOT_OUT_0, boosted)) {
                        out0 = boosted;
                    }
                }

                items.get(SLOT_PRIMARY).shrink(1);
                if (recipe.requiresReagent()) {
                    items.get(SLOT_REAGENT).shrink(1);
                } else if (kind == MachineKind.ELECTROLYSIS_CELL && !externalPower) {
                    if (hasGalvanicCell) {
                        ItemStack cell = items.get(SLOT_REAGENT);
                        int nextDamage = cell.getDamageValue() + 1;
                        if (nextDamage >= cell.getMaxDamage()) {
                            items.set(SLOT_REAGENT, ItemStack.EMPTY);
                        } else {
                            cell.setDamageValue(nextDamage);
                        }
                    } else if (hasCopperElectrode) {
                        items.get(SLOT_REAGENT).shrink(1);
                    }
                }
                if (useCatalyst) {
                    items.get(SLOT_CATALYST).shrink(1);
                }
                insertOutput(SLOT_OUT_0, out0);
                if (!out1.isEmpty()) {
                    insertOutput(SLOT_OUT_1, out1);
                }
                playCompletionSound(level, pos);
                syncToClient();
                return;
            }

            if (prevStatus != statusCode) {
                syncToClient();
            } else if (dirty) {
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

        // === WorldlyContainer (Directional Hopper Automation) ===
        @Override
        public int[] getSlotsForFace(Direction side) {
            if (side == Direction.DOWN) return SLOTS_BOTTOM;
            if (side == Direction.UP) return SLOTS_TOP;
            return SLOTS_SIDE;
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction dir) {
            return dir != Direction.DOWN && canPlaceItem(slot, stack);
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction dir) {
            return dir == Direction.DOWN && (slot == SLOT_OUT_0 || slot == SLOT_OUT_1);
        }

        @Override
        public Component getDisplayName() { return Component.translatable(kind.titleKey()); }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
            return new ChemistryMachineMenu(containerId, playerInv, this, data);
        }

        @Override public int getContainerSize() { return SLOT_COUNT; }

        @Override
        public boolean isEmpty() {
            for (ItemStack stack : items) {
                if (!stack.isEmpty()) return false;
            }
            return true;
        }

        @Override public ItemStack getItem(int slot) { return items.get(slot); }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack result = ContainerHelper.removeItem(items, slot, amount);
            if (!result.isEmpty()) syncToClient();
            return result;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(items, slot); }

        @Override
        public void setItem(int slot, ItemStack stack) {
            items.set(slot, stack);
            if (stack.getCount() > getMaxStackSize()) {
                stack.setCount(getMaxStackSize());
            }
            syncToClient();
        }

        @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }

        @Override
        public void clearContent() {
            items.clear();
            syncToClient();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (slot == SLOT_OUT_0 || slot == SLOT_OUT_1) return false;
            return ChemistryRecipeCatalog.acceptsSlot(kind, slot, idOf(stack));
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            ContainerHelper.saveAllItems(output, items);
            output.putInt("Progress", progress);
            output.putInt("MaxProgress", maxProgress);
            output.putInt("StatusCode", statusCode);
            output.putInt("LivePhTenths", livePhTenths);
            output.putInt("VaporPressure", vaporPressure);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            ContainerHelper.loadAllItems(input, items);
            progress = Math.max(0, input.getIntOr("Progress", 0));
            maxProgress = Math.max(1, input.getIntOr("MaxProgress", kind.defaultTicks()));
            statusCode = Math.max(0, input.getIntOr("StatusCode", STATUS_IDLE));
            livePhTenths = Math.max(0, input.getIntOr("LivePhTenths", 70));
            vaporPressure = Math.max(0, Math.min(100, input.getIntOr("VaporPressure", 0)));
        }
    }
}
