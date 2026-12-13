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
 * Vanilla+ 176x166 Chemistry workstation screen (v0.9.5):
 * - Visual 16x16 Icon Recipe Book ([?] button) with pagination & hoverable Minecraft item tooltips (zero truncated text!)
 * - Station-specific interactive assist button ([Stir] / [Vent] pressure-relief valve / [Pulse] / [Swirl])
 * - Live pH badge, Distillation Vapor Pressure sweet-spot indicator, unused-slot tinting & empty-slot hover tooltips
 */
@IPNPlayerSideOnly
public final class ChemistryMachineScreen extends AbstractContainerScreen<ChemistryMachineMenu> {
    private static final Identifier GUI_TEX = EarthChemistry.id("textures/gui/chemistry_machine_gui.png");
    private static final int ATLAS_SIZE = 256;
    private static final int RECIPES_PER_PAGE = 5;
    private static final int GUIDE_W = 146;

    private static final int INK_TITLE = 0xFF28343C;
    private static final int INK_OK = 0xFF1F6E4A;
    private static final int INK_WARN = 0xFF9E3828;
    private static final int INK_MUTED = 0xFF56626A;
    private static final int INK_ACID = 0xFF9B2C24;
    private static final int INK_ALKALI = 0xFF235C9A;

    private Button assistButton;
    private Button guideButton;
    private Button prevPageButton;
    private Button nextPageButton;
    private boolean showRecipeGuide = false;
    private int guidePage = 0;

    private ItemStack hoveredGuideStack = ItemStack.EMPTY;
    private ChemistryRecipe hoveredGuideRecipe = null;

    public ChemistryMachineScreen(ChemistryMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 73;
    }

    private int guidePanelX() {
        int px = this.leftPos + this.imageWidth + 4;
        if (px + GUIDE_W > this.width - 4) {
            px = Math.max(4, this.leftPos - GUIDE_W - 4);
        }
        return px;
    }

    private int totalGuidePages() {
        int count = ChemistryRecipeCatalog.recipesFor(this.menu.kind()).size();
        return Math.max(1, (count + RECIPES_PER_PAGE - 1) / RECIPES_PER_PAGE);
    }

    @Override
    protected void init() {
        super.init();
        String assistKey = "screen.earth_chemistry.assist." + this.menu.kind().name().toLowerCase(Locale.ROOT);
        String assistTipKey = this.menu.kind() == MachineKind.DISTILLATION_COLUMN
                ? "screen.earth_chemistry.assist.tooltip_vent"
                : "screen.earth_chemistry.assist.tooltip";
        this.assistButton = this.addRenderableWidget(
                Button.builder(Component.translatable(assistKey), btn -> sendMenuButton(ChemistryMachineMenu.BTN_STIR_ASSIST))
                        .bounds(this.leftPos + 7, this.topPos + 50, 29, 16)
                        .tooltip(Tooltip.create(Component.translatable(assistTipKey)))
                        .build()
        );
        this.guideButton = this.addRenderableWidget(
                Button.builder(Component.literal("?"), btn -> {
                            this.showRecipeGuide = !this.showRecipeGuide;
                            this.guidePage = 0;
                            updateButtonStates();
                        })
                        .bounds(this.leftPos + 154, this.topPos + 4, 15, 13)
                        .tooltip(Tooltip.create(Component.translatable("screen.earth_chemistry.guide.tooltip")))
                        .build()
        );
        int px = guidePanelX();
        int py = this.topPos + this.imageHeight - 16;
        this.prevPageButton = this.addRenderableWidget(
                Button.builder(Component.literal("<"), btn -> {
                            this.guidePage = Math.max(0, this.guidePage - 1);
                            updateButtonStates();
                        })
                        .bounds(px + 6, py, 16, 12)
                        .build()
        );
        this.nextPageButton = this.addRenderableWidget(
                Button.builder(Component.literal(">"), btn -> {
                            this.guidePage = Math.min(totalGuidePages() - 1, this.guidePage + 1);
                            updateButtonStates();
                        })
                        .bounds(px + GUIDE_W - 22, py, 16, 12)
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
            boolean running = this.menu.statusCode() == ChemistryBlockEntities.STATUS_RUNNING;
            boolean canVent = this.menu.kind() == MachineKind.DISTILLATION_COLUMN && this.menu.vaporPressure() >= 65;
            this.assistButton.active = running || canVent;
        }
        int pages = totalGuidePages();
        boolean showPager = this.showRecipeGuide && pages > 1;
        if (this.prevPageButton != null) {
            this.prevPageButton.visible = showPager;
            this.prevPageButton.active = this.guidePage > 0;
        }
        if (this.nextPageButton != null) {
            this.nextPageButton.visible = showPager;
            this.nextPageButton.active = this.guidePage < pages - 1;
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

        // 4. Environment / power / catalyst / vapor pressure meter bar at (76, 52) -> 80x8
        if (this.menu.kind() == MachineKind.DISTILLATION_COLUMN) {
            // Render heat fill on upper half + live Vapor Pressure bar w/ green sweet-spot (45-80) on lower half
            int heatW = computeMeterWidth();
            if (heatW > 0) {
                g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 76, y + 52, 176.0F, 20.0F, heatW, 4, ATLAS_SIZE, ATLAS_SIZE);
            }
            // Sweet-spot bracket markers (45%..80% of 80px = 36..64)
            g.fill(x + 76 + 36, y + 56, x + 76 + 64, y + 60, 0x6622C55E);
            int p = this.menu.vaporPressure();
            int pW = Math.max(0, Math.min(80, (80 * p) / 100));
            int pCol = p >= 92 ? 0xFFE53935 : (p >= 45 && p <= 80 ? 0xFF22C55E : 0xFF38BDF8);
            if (pW > 0) {
                g.fill(x + 76, y + 57, x + 76 + pW, y + 60, pCol);
            }
        } else {
            int meterFill = computeMeterWidth();
            if (meterFill > 0) {
                g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 76, y + 52, 176.0F, 20.0F, meterFill, 8, ATLAS_SIZE, ATLAS_SIZE);
            }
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

        Component status = statusComponent();
        int color = switch (this.menu.statusCode()) {
            case ChemistryBlockEntities.STATUS_RUNNING ->
                    (this.menu.kind() == MachineKind.DISTILLATION_COLUMN && this.menu.vaporPressure() >= 92) ? INK_WARN : INK_OK;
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
        this.hoveredGuideStack = ItemStack.EMPTY;
        this.hoveredGuideRecipe = null;
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (this.showRecipeGuide) {
            drawVisualRecipeBook(g, mouseX, mouseY);
        }
        drawTooltips(g, mouseX, mouseY);
    }

    private void drawVisualRecipeBook(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        List<ChemistryRecipe> recipes = ChemistryRecipeCatalog.recipesFor(this.menu.kind());
        int px = guidePanelX();
        int py = this.topPos;
        int panelH = this.imageHeight;

        // Clean high-contrast dark slate card
        g.fill(px - 1, py - 1, px + GUIDE_W + 1, py + panelH + 1, 0xFF5D7482);
        g.fill(px, py, px + GUIDE_W, py + panelH, 0xF0171F26);

        String header = Component.translatable("screen.earth_chemistry.guide.header").getString();
        g.text(this.font, header, px + 6, py + 5, 0xFF7AD7F0, false);

        String ruleKey = "screen.earth_chemistry.guide.rule." + this.menu.kind().name().toLowerCase(Locale.ROOT);
        String rule = Component.translatable(ruleKey).getString();
        if (this.font.width(rule) > GUIDE_W - 12) {
            rule = this.font.plainSubstrByWidth(rule, GUIDE_W - 16) + "...";
        }
        g.text(this.font, rule, px + 6, py + 16, 0xFFF4D58D, false);
        g.fill(px + 5, py + 27, px + GUIDE_W - 5, py + 28, 0xFF394B56);

        int pages = totalGuidePages();
        int start = this.guidePage * RECIPES_PER_PAGE;
        int end = Math.min(recipes.size(), start + RECIPES_PER_PAGE);

        int rowY = py + 32;
        int rowH = 22;
        for (int i = start; i < end; i++) {
            ChemistryRecipe r = recipes.get(i);
            boolean rowHover = mouseX >= px + 4 && mouseX <= px + GUIDE_W - 4 && mouseY >= rowY && mouseY < rowY + 20;
            g.fill(px + 4, rowY, px + GUIDE_W - 4, rowY + 20, rowHover ? 0xAA293A47 : 0x881F2B34);
            if (rowHover) {
                this.hoveredGuideRecipe = r;
            }

            // Input 0 icon
            ItemStack in0 = ChemistryBlockEntities.stackForId(r.primaryId(), 1);
            drawGuideIcon(g, in0, px + 7, rowY + 2, mouseX, mouseY);

            // Optional Input 1 icon (or '+' badge)
            if (r.requiresReagent()) {
                g.text(this.font, "+", px + 26, rowY + 6, 0xFFD8C98A, false);
                ItemStack in1 = ChemistryBlockEntities.stackForId(r.reagentId(), 1);
                drawGuideIcon(g, in1, px + 34, rowY + 2, mouseX, mouseY);
            } else if (this.menu.kind() == MachineKind.ELECTROLYSIS_CELL) {
                g.text(this.font, "⚡", px + 30, rowY + 6, 0xFF67E8F9, false);
            } else if (this.menu.kind() == MachineKind.DISTILLATION_COLUMN) {
                g.text(this.font, "♨", px + 30, rowY + 6, 0xFFF59E0B, false);
            }

            // Arrow
            g.text(this.font, "→", px + 56, rowY + 6, 0xFF9FB8C8, false);

            // Output 0 icon (with stack count!)
            ItemStack out0 = ChemistryBlockEntities.stackForId(r.out0Id(), r.out0Count());
            drawGuideIcon(g, out0, px + 68, rowY + 2, mouseX, mouseY);

            // Optional Output 1 icon
            if (r.hasSecondaryOutput()) {
                ItemStack out1 = ChemistryBlockEntities.stackForId(r.out1Id(), r.out1Count());
                drawGuideIcon(g, out1, px + 88, rowY + 2, mouseX, mouseY);
            }

            // Compact time / catalyst badge on right
            String badge = r.supportsCatalystBoost() ? "3×★" : String.format(Locale.ROOT, "%.0fs", r.processTicks() / 20.0);
            int badgeCol = r.supportsCatalystBoost() ? 0xFFD8A0FF : 0xFF8CA5B5;
            g.text(this.font, badge, px + GUIDE_W - 7 - this.font.width(badge), rowY + 6, badgeCol, false);

            rowY += rowH;
        }

        // Page indicator at bottom
        if (pages > 1) {
            String pageStr = (this.guidePage + 1) + " / " + pages;
            g.text(this.font, pageStr, px + (GUIDE_W - this.font.width(pageStr)) / 2, py + panelH - 14, 0xFFC5D6E0, false);
        }
    }

    private void drawGuideIcon(GuiGraphicsExtractor g, ItemStack stack, int ix, int iy, int mouseX, int mouseY) {
        g.fill(ix - 1, iy - 1, ix + 17, iy + 17, 0xFF0E1419);
        if (!stack.isEmpty()) {
            g.item(stack, ix, iy);
            g.itemDecorations(this.font, stack, ix, iy);
            if (mouseX >= ix && mouseX < ix + 16 && mouseY >= iy && mouseY < iy + 16) {
                this.hoveredGuideStack = stack;
            }
        }
    }

    private Component statusComponent() {
        int pct = (this.menu.progress() * 100) / this.menu.maxProgress();
        if (this.menu.statusCode() == ChemistryBlockEntities.STATUS_RUNNING
                && this.menu.kind() == MachineKind.DISTILLATION_COLUMN) {
            int p = this.menu.vaporPressure();
            if (p >= 92) {
                return Component.translatable("screen.earth_chemistry.status.overpressure", p);
            }
            if (p >= 45 && p <= 80) {
                return Component.translatable("screen.earth_chemistry.status.sweetspot", pct);
            }
        }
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
        // 1. Visual Recipe Book item hover tooltip (native Minecraft item name + tooltip!)
        if (this.showRecipeGuide && !this.hoveredGuideStack.isEmpty()) {
            g.setTooltipForNextFrame(this.font, this.hoveredGuideStack, mouseX, mouseY);
            return;
        }
        if (this.showRecipeGuide && this.hoveredGuideRecipe != null) {
            g.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable(this.hoveredGuideRecipe.noteKey()).withStyle(ChatFormatting.AQUA),
                    Component.translatable("screen.earth_chemistry.guide.time",
                            String.format(Locale.ROOT, "%.1f", this.hoveredGuideRecipe.processTicks() / 20.0)).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }

        // 2. Live pH badge hover tooltip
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

        // 3. Contextual empty-slot tooltips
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

        // 4. Environment / Vapor Pressure / Power / Catalyst meter tooltip
        if (this.isHovering(75, 51, 82, 10, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            switch (this.menu.kind()) {
                case DISTILLATION_COLUMN -> {
                    lines.add(Component.translatable("screen.earth_chemistry.meter.heat", this.menu.envValue())
                            .withStyle(this.menu.envValue() >= 100 ? ChatFormatting.GOLD : ChatFormatting.RED));
                    int p = this.menu.vaporPressure();
                    ChatFormatting pCol = p >= 92 ? ChatFormatting.RED : (p >= 45 && p <= 80 ? ChatFormatting.GREEN : ChatFormatting.AQUA);
                    lines.add(Component.translatable("screen.earth_chemistry.meter.pressure", p).withStyle(pCol));
                    lines.add(Component.translatable("screen.earth_chemistry.meter.pressure_hint").withStyle(ChatFormatting.GRAY));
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
