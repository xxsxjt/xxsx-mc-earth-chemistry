package com.xxsx.earth.chemistry.client;

import com.xxsx.earth.chemistry.ChemistryBlockEntities;
import com.xxsx.earth.chemistry.ChemistryMachineMenu;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import com.xxsx.earth.chemistry.EarthChemistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;

/**
 * Vanilla+ 256x256 GUI screen for all 4 Earth: Chemistry facilities.
 * Renders the crisp 176x166 laboratory panel, live progress arrow, heat/power/catalyst meter,
 * empty-slot silhouettes, status readout, and contextual hover tooltips.
 */
@IPNPlayerSideOnly
public final class ChemistryMachineScreen extends AbstractContainerScreen<ChemistryMachineMenu> {
    private static final Identifier GUI_TEX = EarthChemistry.id("textures/gui/chemistry_machine_gui.png");
    private static final int ATLAS_SIZE = 256;

    private static final int INK_TITLE = 0xFF28343C;
    private static final int INK_OK = 0xFF1F6E4A;
    private static final int INK_WARN = 0xFF9E3828;
    private static final int INK_MUTED = 0xFF56626A;

    public ChemistryMachineScreen(ChemistryMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 73;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractBackground(g, mouseX, mouseY, delta);
        int x = this.leftPos;
        int y = this.topPos;

        // 1. Main 176x166 Vanilla+ panel from 256x256 atlas
        g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, ATLAS_SIZE, ATLAS_SIZE);

        // 2. Empty-slot silhouettes for clear visual affordance
        if (!this.menu.getSlot(ChemistryBlockEntities.SLOT_REAGENT).hasItem()
                && this.menu.kind() != MachineKind.DISTILLATION_COLUMN) {
            g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 52, y + 26, 176.0F, 32.0F, 16, 16, ATLAS_SIZE, ATLAS_SIZE);
        }
        if (!this.menu.getSlot(ChemistryBlockEntities.SLOT_CATALYST).hasItem()
                && this.menu.kind() == MachineKind.LEACHING_VAT) {
            g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 39, y + 50, 192.0F, 32.0F, 16, 16, ATLAS_SIZE, ATLAS_SIZE);
        }

        // 3. Animated progress arrow at (78, 27) -> sprite (176, 0, 24, 16)
        int progress = this.menu.progress();
        int maxProgress = this.menu.maxProgress();
        if (progress > 0 && maxProgress > 0) {
            int arrowW = Math.max(1, Math.min(24, (24 * progress) / maxProgress));
            g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 78, y + 27, 176.0F, 0.0F, arrowW, 16, ATLAS_SIZE, ATLAS_SIZE);
        }

        // 4. Environment / power / catalyst meter bar at (76, 52) -> sprite (176, 20, 80, 8)
        int meterFill = computeMeterWidth();
        if (meterFill > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 76, y + 52, 176.0F, 20.0F, meterFill, 8, ATLAS_SIZE, ATLAS_SIZE);
        }
    }

    private int computeMeterWidth() {
        int val = this.menu.envValue();
        return switch (this.menu.kind()) {
            case DISTILLATION_COLUMN -> {
                if (val <= 25) yield 0;
                double ratio = Math.min(1.0, (val - 25.0) / 675.0);
                yield Math.max(4, (int) Math.round(80.0 * ratio));
            }
            case ELECTROLYSIS_CELL, LEACHING_VAT, LAB_BENCH -> Math.max(0, Math.min(80, (80 * val) / 100));
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        String titleStr = this.title.getString();
        if (this.font.width(titleStr) > 160) {
            titleStr = this.font.plainSubstrByWidth(titleStr, 156) + "...";
        }
        g.text(this.font, titleStr, this.titleLabelX, this.titleLabelY, INK_TITLE, false);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, INK_TITLE, false);

        // Concise live machine status text aligned right above inventory
        Component status = statusComponent();
        int color = switch (this.menu.statusCode()) {
            case ChemistryBlockEntities.STATUS_RUNNING -> INK_OK;
            case ChemistryBlockEntities.STATUS_NEED_HEAT,
                 ChemistryBlockEntities.STATUS_NEED_POWER,
                 ChemistryBlockEntities.STATUS_OUTPUT_FULL -> INK_WARN;
            default -> INK_MUTED;
        };
        String s = status.getString();
        if (this.font.width(s) > 96) {
            s = this.font.plainSubstrByWidth(s, 92) + "...";
        }
        g.text(this.font, s, 74, 63, color, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        drawTooltips(g, mouseX, mouseY);
    }

    private Component statusComponent() {
        int pct = (this.menu.progress() * 100) / this.menu.maxProgress();
        return switch (this.menu.statusCode()) {
            case ChemistryBlockEntities.STATUS_RUNNING ->
                    Component.translatable("screen.earth_chemistry.status.running", pct);
            case ChemistryBlockEntities.STATUS_NEED_HEAT ->
                    Component.translatable("screen.earth_chemistry.status.need_heat", this.menu.envValue());
            case ChemistryBlockEntities.STATUS_NEED_POWER ->
                    Component.translatable("screen.earth_chemistry.status.need_power");
            case ChemistryBlockEntities.STATUS_OUTPUT_FULL ->
                    Component.translatable("screen.earth_chemistry.status.output_full");
            case ChemistryBlockEntities.STATUS_NO_RECIPE ->
                    Component.translatable("screen.earth_chemistry.status.no_recipe");
            default -> Component.translatable("screen.earth_chemistry.status.idle");
        };
    }

    private void drawTooltips(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (this.isHovering(75, 51, 82, 10, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            switch (this.menu.kind()) {
                case DISTILLATION_COLUMN -> {
                    lines.add(Component.translatable("screen.earth_chemistry.meter.heat", this.menu.envValue())
                            .withStyle(this.menu.envValue() >= 100 ? ChatFormatting.GOLD : ChatFormatting.RED));
                    lines.add(Component.translatable("screen.earth_chemistry.meter.heat_hint").withStyle(ChatFormatting.GRAY));
                }
                case ELECTROLYSIS_CELL -> {
                    int mode = this.menu.auxFlag();
                    String key = mode == 2 ? "screen.earth_chemistry.meter.power_grid"
                            : (mode == 1 ? "screen.earth_chemistry.meter.power_copper" : "screen.earth_chemistry.meter.power_none");
                    lines.add(Component.translatable(key).withStyle(mode > 0 ? ChatFormatting.AQUA : ChatFormatting.RED));
                    lines.add(Component.translatable("screen.earth_chemistry.meter.power_hint").withStyle(ChatFormatting.GRAY));
                }
                case LEACHING_VAT -> {
                    boolean boosted = this.menu.auxFlag() > 0;
                    lines.add(Component.translatable(boosted
                                    ? "screen.earth_chemistry.meter.catalyst_on"
                                    : "screen.earth_chemistry.meter.catalyst_off")
                            .withStyle(boosted ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
                    lines.add(Component.translatable("screen.earth_chemistry.meter.catalyst_hint").withStyle(ChatFormatting.GRAY));
                }
                case LAB_BENCH -> {
                    lines.add(Component.translatable("screen.earth_chemistry.meter.lab_ready").withStyle(ChatFormatting.AQUA));
                    lines.add(Component.translatable("screen.earth_chemistry.meter.lab_hint").withStyle(ChatFormatting.GRAY));
                }
            }
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (this.isHovering(77, 26, 26, 18, mouseX, mouseY)) {
            int pct = (this.menu.progress() * 100) / this.menu.maxProgress();
            g.setComponentTooltipForNextFrame(
                    this.font,
                    List.of(
                            Component.translatable("screen.earth_chemistry.progress_tip", pct).withStyle(ChatFormatting.AQUA),
                            statusComponent().copy().withStyle(ChatFormatting.GRAY)
                    ),
                    mouseX, mouseY);
        }
    }
}
