package com.xxsx.earth.chemistry.client;

import com.xxsx.earth.chemistry.ChemistryBlockEntities;
import com.xxsx.earth.chemistry.ChemistryItems;
import com.xxsx.earth.chemistry.ChemistryMachineMenu;
import com.xxsx.earth.chemistry.ChemistryMath;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.ChemistryRecipe;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import com.xxsx.earth.chemistry.EarthChemistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Vanilla+ 176x166 Chemistry workstation screen (v0.9.0):
 * - Live progress arrow, heat/power/catalyst meter, and dynamic pH badge
 * - Interactive Manual Assist button (Stir / Vent / Pulse / Agitate) for active hands-on reactions
 * - Toggleable [?] Recipe & Process Guide panel pulled live from ChemistryRecipeCatalog
 * - Unused-slot dimming + contextual empty-slot hover tooltips for every slot
 */
@IPNPlayerSideOnly
public final class ChemistryMachineScreen extends AbstractContainerScreen<ChemistryMachineMenu> {
    private static final Identifier GUI_TEX = EarthChemistry.id("textures/gui/chemistry_machine_gui.png");
    private static final int ATLAS_SIZE = 256;

    private static final int INK_TITLE = 0xFF28343C;
    private static final int INK_OK = 0xFF1F6E4A;
    private static final int INK_WARN = 0xFF9E3828;
    private static final int INK_MUTED = 0xFF56626A;
    private static final int INK_ACID = 0xFF9B2C24;
    private static final int INK_ALKALI = 0xFF235C9A;

    private Button assistButton;
    private Button guideButton;
    private boolean showRecipeGuide = false;

    public ChemistryMachineScreen(ChemistryMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 73;
    }

    @Override
    protected void init() {
        super.init();
        String assistKey = "screen.earth_chemistry.assist." + this.menu.kind().name().toLowerCase(Locale.ROOT);
        this.assistButton = this.addRenderableWidget(
                Button.builder(Component.translatable(assistKey), btn -> sendMenuButton(ChemistryMachineMenu.BTN_STIR_ASSIST))
                        .bounds(this.leftPos + 7, this.topPos + 50, 29, 16)
                        .tooltip(Tooltip.create(Component.translatable("screen.earth_chemistry.assist.tooltip")))
                        .build()
        );
        this.guideButton = this.addRenderableWidget(
                Button.builder(Component.literal("?"), btn -> this.showRecipeGuide = !this.showRecipeGuide)
                        .bounds(this.leftPos + 154, this.topPos + 4, 15, 13)
                        .tooltip(Tooltip.create(Component.translatable("screen.earth_chemistry.guide.tooltip")))
                        .build()
        );
        updateButtonStates();
    }

    private void sendMenuButton(int buttonId) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }

    private void updateButtonStates() {
        if (this.assistButton != null) {
            this.assistButton.active = this.menu.statusCode() == ChemistryBlockEntities.STATUS_RUNNING;
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        updateButtonStates();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractBackground(g, mouseX, mouseY, delta);
        int x = this.leftPos;
        int y = this.topPos;

        // 1. Main 176x166 Vanilla+ panel from 256x256 atlas
        g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, ATLAS_SIZE, ATLAS_SIZE);

        // 2. Empty-slot silhouettes & clear dimming of unused slots per MachineKind
        if (this.menu.kind() == MachineKind.DISTILLATION_COLUMN) {
            g.fill(x + 52, y + 26, x + 68, y + 42, 0x55222830);
        } else if (!this.menu.getSlot(ChemistryBlockEntities.SLOT_REAGENT).hasItem()) {
            g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 52, y + 26, 176.0F, 32.0F, 16, 16, ATLAS_SIZE, ATLAS_SIZE);
        }

        if (this.menu.kind() == MachineKind.LEACHING_VAT) {
            if (!this.menu.getSlot(ChemistryBlockEntities.SLOT_CATALYST).hasItem()) {
                g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 39, y + 50, 192.0F, 32.0F, 16, 16, ATLAS_SIZE, ATLAS_SIZE);
            }
        } else {
            g.fill(x + 39, y + 50, x + 55, y + 66, 0x55222830);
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
        if (this.font.width(titleStr) > 104) {
            titleStr = this.font.plainSubstrByWidth(titleStr, 100) + "...";
        }
        g.text(this.font, titleStr, this.titleLabelX, this.titleLabelY, INK_TITLE, false);

        // Live pH badge neatly positioned between title and [?] guide button
        double ph = this.menu.livePhTenths() / 10.0;
        String phText = String.format(Locale.ROOT, "pH %.1f", ph);
        int phColor = ph < 5.5 ? INK_ACID : (ph > 8.5 ? INK_ALKALI : INK_OK);
        int phX = Math.max(112, 151 - this.font.width(phText));
        g.text(this.font, phText, phX, this.titleLabelY, phColor, false);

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
        if (this.showRecipeGuide) {
            drawRecipeGuidePanel(g);
        }
        drawTooltips(g, mouseX, mouseY);
    }

    private void drawRecipeGuidePanel(GuiGraphicsExtractor g) {
        List<ChemistryRecipe> recipes = ChemistryRecipeCatalog.recipesFor(this.menu.kind());
        int panelW = 158;
        int lineH = 11;
        int panelH = Math.min(this.imageHeight, 34 + recipes.size() * lineH + 6);
        int px = this.leftPos + this.imageWidth + 4;
        if (px + panelW > this.width - 4) {
            px = Math.max(4, this.leftPos - panelW - 4);
        }
        int py = this.topPos;

        // Clean high-contrast dark slate reference card
        g.fill(px - 1, py - 1, px + panelW + 1, py + panelH + 1, 0xFF5D7482);
        g.fill(px, py, px + panelW, py + panelH, 0xEE182026);

        String header = Component.translatable("screen.earth_chemistry.guide.header").getString();
        g.text(this.font, header, px + 5, py + 5, 0xFF7AD7F0, false);

        String ruleKey = "screen.earth_chemistry.guide.rule." + this.menu.kind().name().toLowerCase(Locale.ROOT);
        String rule = Component.translatable(ruleKey).getString();
        if (this.font.width(rule) > panelW - 10) {
            rule = this.font.plainSubstrByWidth(rule, panelW - 14) + "...";
        }
        g.text(this.font, rule, px + 5, py + 16, 0xFFF4D58D, false);

        g.fill(px + 4, py + 27, px + panelW - 4, py + 28, 0xFF394B56);

        int ry = py + 31;
        int maxRows = (panelH - 34) / lineH;
        for (int i = 0; i < Math.min(recipes.size(), maxRows); i++) {
            ChemistryRecipe r = recipes.get(i);
            String line = formatRecipeLine(r);
            if (this.font.width(line) > panelW - 10) {
                line = this.font.plainSubstrByWidth(line, panelW - 14) + "...";
            }
            g.text(this.font, line, px + 5, ry, 0xFFE6EEF2, false);
            ry += lineH;
        }
    }

    private static String formatRecipeLine(ChemistryRecipe r) {
        String p = shortItemName(r.primaryId());
        String in = r.requiresReagent() ? (p + " + " + shortItemName(r.reagentId())) : p;
        String out = shortItemName(r.out0Id()) + (r.out0Count() > 1 ? ("x" + r.out0Count()) : "");
        if (r.hasSecondaryOutput()) {
            out += "+" + shortItemName(r.out1Id());
        }
        return in + " -> " + out;
    }

    private static String shortItemName(String itemId) {
        ItemStack stack = ChemistryBlockEntities.stackForId(itemId, 1);
        if (!stack.isEmpty()) {
            return stack.getHoverName().getString();
        }
        int idx = itemId.indexOf(':');
        return idx >= 0 ? itemId.substring(idx + 1) : itemId;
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
        // Live pH badge hover tooltip
        if (this.isHovering(112, 4, 40, 12, mouseX, mouseY)) {
            double ph = this.menu.livePhTenths() / 10.0;
            var cls = ChemistryMath.classifyPh(ph);
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("screen.earth_chemistry.ph_tip",
                            String.format(Locale.ROOT, "%.1f", ph),
                            ChemistryItems.localizedPhClass(cls)).withStyle(ChatFormatting.AQUA),
                    Component.translatable("screen.earth_chemistry.ph_hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

        // Contextual empty-slot tooltips (never override real item tooltips!)
        String kindSlug = this.menu.kind().name().toLowerCase(Locale.ROOT);
        if (!this.menu.getSlot(ChemistryBlockEntities.SLOT_PRIMARY).hasItem() && this.isHovering(26, 26, 16, 16, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("screen.earth_chemistry.slot.primary.title").withStyle(ChatFormatting.WHITE),
                    Component.translatable("screen.earth_chemistry.slot.primary." + kindSlug).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (!this.menu.getSlot(ChemistryBlockEntities.SLOT_REAGENT).hasItem() && this.isHovering(52, 26, 16, 16, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("screen.earth_chemistry.slot.reagent.title").withStyle(ChatFormatting.WHITE),
                    Component.translatable("screen.earth_chemistry.slot.reagent." + kindSlug).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (!this.menu.getSlot(ChemistryBlockEntities.SLOT_CATALYST).hasItem() && this.isHovering(39, 50, 16, 16, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("screen.earth_chemistry.slot.catalyst.title").withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable(this.menu.kind() == MachineKind.LEACHING_VAT
                            ? "screen.earth_chemistry.slot.catalyst.leaching_vat"
                            : "screen.earth_chemistry.slot.catalyst.unused").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if ((!this.menu.getSlot(ChemistryBlockEntities.SLOT_OUT_0).hasItem() && this.isHovering(118, 26, 16, 16, mouseX, mouseY))
                || (!this.menu.getSlot(ChemistryBlockEntities.SLOT_OUT_1).hasItem() && this.isHovering(146, 26, 16, 16, mouseX, mouseY))) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("screen.earth_chemistry.slot.output.title").withStyle(ChatFormatting.GREEN),
                    Component.translatable("screen.earth_chemistry.slot.output.hint").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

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
                    String key = switch (mode) {
                        case 2 -> "screen.earth_chemistry.meter.power_grid";
                        case 3 -> "screen.earth_chemistry.meter.power_galvanic";
                        case 1 -> "screen.earth_chemistry.meter.power_copper";
                        default -> "screen.earth_chemistry.meter.power_none";
                    };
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
