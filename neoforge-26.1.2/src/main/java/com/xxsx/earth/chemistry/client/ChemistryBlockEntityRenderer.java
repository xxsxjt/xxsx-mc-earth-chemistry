package com.xxsx.earth.chemistry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.xxsx.earth.chemistry.ChemistryBlockEntities;
import com.xxsx.earth.chemistry.ChemistryBlockEntities.ChemistryMachineBlockEntity;
import com.xxsx.earth.chemistry.ChemistryRecipeCatalog.MachineKind;
import com.xxsx.earth.chemistry.EarthChemistry;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Live 3D BlockEntityRenderer for all 4 Earth: Chemistry workstations:
 * renders active reagents/products in-world plus emissive bubbling acid/distillate/electrolysis planes.
 */
public final class ChemistryBlockEntityRenderer
        implements BlockEntityRenderer<ChemistryMachineBlockEntity, ChemistryBlockEntityRenderer.ChemRenderState> {

    private static final Identifier GLOW_TEX = EarthChemistry.id("textures/block/leaching_vat_acid.png");
    private static final int FULLBRIGHT = 0x00F000F0;
    private final ItemModelResolver itemModelResolver;

    public ChemistryBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public ChemRenderState createRenderState() { return new ChemRenderState(); }

    @Override
    public AABB getRenderBoundingBox(ChemistryMachineBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.5D);
    }

    @Override
    public void extractRenderState(
            ChemistryMachineBlockEntity be,
            ChemRenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.kind = be.kind();
        state.running = be.statusCode() == ChemistryBlockEntities.STATUS_RUNNING;
        state.hasAcid = be.hasAcidInside();
        ItemStack display = !be.getItem(ChemistryBlockEntities.SLOT_OUT_0).isEmpty()
                ? be.getItem(ChemistryBlockEntities.SLOT_OUT_0)
                : be.getItem(ChemistryBlockEntities.SLOT_PRIMARY);
        if (!display.isEmpty()) {
            itemModelResolver.updateForTopItem(state.displayItem, display, ItemDisplayContext.FIXED, be.getLevel(), null, (int) be.getBlockPos().asLong());
        } else {
            state.displayItem.clear();
        }
        long gt = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.animTime = (gt % 24000L) + partialTick;
    }

    @Override
    public void submit(ChemRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraRenderState) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        float bob = Mth.sin(state.animTime * 0.12F) * 0.03F;
        if (!state.displayItem.isEmpty()) {
            poseStack.pushPose();
            float y = switch (state.kind) {
                case LAB_BENCH -> 1.06F + bob * 0.4F;
                case DISTILLATION_COLUMN -> 1.18F + bob;
                case ELECTROLYSIS_CELL -> 0.72F + bob * 0.5F;
                case LEACHING_VAT -> 0.64F + bob * 0.5F;
            };
            poseStack.translate(0.0F, y, 0.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.animTime * (state.running ? 4.5F : 1.2F)));
            poseStack.scale(0.42F, 0.42F, 0.42F);
            state.displayItem.submit(poseStack, collector, state.running ? FULLBRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        if (state.running || state.hasAcid) {
            int r, g, b;
            float y, rad;
            if (state.kind == MachineKind.LEACHING_VAT) { r = 110; g = 235; b = 75; y = 0.74F; rad = 0.34F; }
            else if (state.kind == MachineKind.ELECTROLYSIS_CELL) { r = 70; g = 225; b = 255; y = 0.66F; rad = 0.28F; }
            else if (state.kind == MachineKind.DISTILLATION_COLUMN) { r = 245; g = 185; b = 70; y = 0.88F; rad = 0.22F; }
            else { r = 180; g = 115; b = 255; y = 0.96F; rad = 0.24F; }
            int alpha = (int) (110 + Mth.sin(state.animTime * 0.18F) * 28.0F);
            poseStack.pushPose();
            poseStack.translate(0.0F, y, 0.0F);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(GLOW_TEX), (pose, vc) -> {
                vc.addVertex(pose, -rad, 0, -rad).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULLBRIGHT).setNormal(pose, 0, 1, 0);
                vc.addVertex(pose,  rad, 0, -rad).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULLBRIGHT).setNormal(pose, 0, 1, 0);
                vc.addVertex(pose,  rad, 0,  rad).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULLBRIGHT).setNormal(pose, 0, 1, 0);
                vc.addVertex(pose, -rad, 0,  rad).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULLBRIGHT).setNormal(pose, 0, 1, 0);
            });
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    public static final class ChemRenderState extends BlockEntityRenderState {
        public final ItemStackRenderState displayItem = new ItemStackRenderState();
        public MachineKind kind = MachineKind.LAB_BENCH;
        public boolean running = false;
        public boolean hasAcid = false;
        public float animTime = 0.0F;
    }
}
