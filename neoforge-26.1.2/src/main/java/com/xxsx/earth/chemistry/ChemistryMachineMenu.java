package com.xxsx.earth.chemistry;

import com.xxsx.earth.chemistry.ChemistryBlockEntities.ChemistryMachineBlockEntity;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;

/**
 * Shared 5-slot Vanilla+ container menu for all 4 Earth: Chemistry v0.9.0 workstations.
 * Supports manual assist button (BTN_STIR_ASSIST) and live pH telemetry (data index 5).
 */
@IPNPlayerSideOnly
public final class ChemistryMachineMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOT_COUNT = ChemistryBlockEntities.SLOT_COUNT;
    private static final int PLAYER_INV_START = MACHINE_SLOT_COUNT;
    private static final int PLAYER_INV_END = PLAYER_INV_START + 27;
    private static final int HOTBAR_END = PLAYER_INV_END + 9;

    public static final int BTN_STIR_ASSIST = 0;

    private final Container container;
    private final ContainerData data;
    private final BlockPos pos;
    private final MachineKind kind;

    public ChemistryMachineMenu(int containerId, Inventory inventory, FriendlyByteBuf extraData) {
        this(containerId, inventory, extraData.readBlockPos());
    }

    public ChemistryMachineMenu(int containerId, Inventory inventory, BlockPos pos) {
        this(containerId, inventory, new SimpleContainer(MACHINE_SLOT_COUNT),
                new SimpleContainerData(ChemistryBlockEntities.DATA_COUNT),
                pos, kindFromClientLevel(inventory, pos));
    }

    public ChemistryMachineMenu(int containerId, Inventory inventory, ChemistryMachineBlockEntity machine, ContainerData data) {
        this(containerId, inventory, machine, data, machine.getBlockPos(), machine.kind());
    }

    private ChemistryMachineMenu(int containerId, Inventory inventory, Container container, ContainerData data,
                                 BlockPos pos, MachineKind kind) {
        super(EarthChemistry.CHEMISTRY_MACHINE_MENU.get(), containerId);
        checkContainerSize(container, MACHINE_SLOT_COUNT);
        checkContainerDataCount(data, ChemistryBlockEntities.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.pos = pos;
        this.kind = kind;
        this.container.startOpen(inventory.player);

        // Slot 0: Primary input (26, 26)
        this.addSlot(new Slot(container, ChemistryBlockEntities.SLOT_PRIMARY, 26, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return ChemistryRecipeCatalog.acceptsSlot(kind, ChemistryBlockEntities.SLOT_PRIMARY, ChemistryBlockEntities.idOf(stack));
            }
        });
        // Slot 1: Secondary reagent, Galvanic Cell, or Copper Ingot electrode (52, 26)
        this.addSlot(new Slot(container, ChemistryBlockEntities.SLOT_REAGENT, 52, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return ChemistryRecipeCatalog.acceptsSlot(kind, ChemistryBlockEntities.SLOT_REAGENT, ChemistryBlockEntities.idOf(stack));
            }
        });
        // Slot 2: Optional catalyst crystal for Leaching Vat (39, 50)
        this.addSlot(new Slot(container, ChemistryBlockEntities.SLOT_CATALYST, 39, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return ChemistryRecipeCatalog.acceptsSlot(kind, ChemistryBlockEntities.SLOT_CATALYST, ChemistryBlockEntities.idOf(stack));
            }
        });
        // Slot 3 & 4: Output slots (118, 26) & (146, 26)
        this.addSlot(new OutputSlot(container, ChemistryBlockEntities.SLOT_OUT_0, 118, 26));
        this.addSlot(new OutputSlot(container, ChemistryBlockEntities.SLOT_OUT_1, 146, 26));

        // Player inventory (8, 84) + hotbar (8, 142)
        this.addStandardInventorySlots(inventory, 8, 84);
        this.addDataSlots(data);
    }

    private static MachineKind kindFromClientLevel(Inventory inventory, BlockPos pos) {
        if (inventory.player != null && inventory.player.level() != null) {
            Block block = inventory.player.level().getBlockState(pos).getBlock();
            if (block instanceof ChemistryBlocks.DistillationColumnBlock) return MachineKind.DISTILLATION_COLUMN;
            if (block instanceof ChemistryBlocks.ElectrolysisCellBlock) return MachineKind.ELECTROLYSIS_CELL;
            if (block instanceof ChemistryBlocks.LeachingVatBlock) return MachineKind.LEACHING_VAT;
        }
        return MachineKind.LAB_BENCH;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_STIR_ASSIST && container instanceof ChemistryMachineBlockEntity be) {
            return be.performManualAssist(player);
        }
        return false;
    }

    public MachineKind kind() { return kind; }
    public BlockPos blockPos() { return pos; }
    public int progress() { return data.get(0); }
    public int maxProgress() { return Math.max(1, data.get(1)); }
    public int statusCode() { return data.get(2); }
    public int envValue() { return data.get(3); }
    public int auxFlag() { return data.get(4); }
    public int livePhTenths() { return data.get(5); }
    public int vaporPressure() { return data.get(6); }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < MACHINE_SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, copy);
        } else {
            String itemId = ChemistryBlockEntities.idOf(stack);
            boolean moved = false;
            if (ChemistryRecipeCatalog.acceptsSlot(kind, ChemistryBlockEntities.SLOT_CATALYST, itemId)) {
                moved = this.moveItemStackTo(stack, ChemistryBlockEntities.SLOT_CATALYST, ChemistryBlockEntities.SLOT_CATALYST + 1, false);
            }
            if (!moved && ChemistryRecipeCatalog.acceptsSlot(kind, ChemistryBlockEntities.SLOT_PRIMARY, itemId)) {
                moved = this.moveItemStackTo(stack, ChemistryBlockEntities.SLOT_PRIMARY, ChemistryBlockEntities.SLOT_PRIMARY + 1, false);
            }
            if (!moved && ChemistryRecipeCatalog.acceptsSlot(kind, ChemistryBlockEntities.SLOT_REAGENT, itemId)) {
                moved = this.moveItemStackTo(stack, ChemistryBlockEntities.SLOT_REAGENT, ChemistryBlockEntities.SLOT_REAGENT + 1, false);
            }
            if (!moved) {
                if (index < PLAYER_INV_END) {
                    if (!this.moveItemStackTo(stack, PLAYER_INV_END, HOTBAR_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, PLAYER_INV_START, PLAYER_INV_END, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    private static final class OutputSlot extends Slot {
        private OutputSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }
}
