package com.xxsx.earth.chemistry;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import com.xxsx.earth.core.fluid.WorldFluidMixtureData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * All Earth: Chemistry v0.9.0 reagents, diagnostic strips, purified powders, and practical survival chemicals.
 */
public final class ChemistryItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EarthChemistry.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EarthChemistry.MODID);

    public static final DeferredItem<BlockItem> LAB_BENCH_ITEM =
            ITEMS.registerSimpleBlockItem("lab_bench", ChemistryBlocks.LAB_BENCH);
    public static final DeferredItem<BlockItem> DISTILLATION_COLUMN_ITEM =
            ITEMS.registerSimpleBlockItem("distillation_column", ChemistryBlocks.DISTILLATION_COLUMN);
    public static final DeferredItem<BlockItem> ELECTROLYSIS_CELL_ITEM =
            ITEMS.registerSimpleBlockItem("electrolysis_cell", ChemistryBlocks.ELECTROLYSIS_CELL);
    public static final DeferredItem<BlockItem> LEACHING_VAT_ITEM =
            ITEMS.registerSimpleBlockItem("leaching_vat", ChemistryBlocks.LEACHING_VAT);

    public static final DeferredItem<Item> LITMUS_STRIP =
            ITEMS.registerItem("litmus_strip", LitmusStripItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> ACID_FLASK =
            ITEMS.registerItem("acid_flask", AcidFlaskItem::new, () -> new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> ALKALI_SALT =
            ITEMS.registerItem("alkali_salt", AlkaliSaltItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> REFINED_FLUX =
            ITEMS.registerSimpleItem("refined_flux", () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> PURIFIED_METAL_POWDER =
            ITEMS.registerSimpleItem("purified_metal_powder", () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> PURIFIED_COPPER_POWDER =
            ITEMS.registerSimpleItem("purified_copper_powder", () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> PURIFIED_GOLD_POWDER =
            ITEMS.registerSimpleItem("purified_gold_powder", () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> NEUTRALIZING_SALVE =
            ITEMS.registerItem("neutralizing_salve", NeutralizingSalveItem::new, () -> new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> CATALYST_CRYSTAL =
            ITEMS.registerSimpleItem("catalyst_crystal", () -> new Item.Properties().stacksTo(64));

    // v0.9.0 practical survival chemical products (produced exclusively in Lab Bench)
    public static final DeferredItem<Item> THERMITE_CHARGE =
            ITEMS.registerItem("thermite_charge", ThermiteChargeItem::new, () -> new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> SUPERPHOSPHATE_FERTILIZER =
            ITEMS.registerItem("superphosphate_fertilizer", SuperphosphateFertilizerItem::new, () -> new Item.Properties().stacksTo(32));
    public static final DeferredItem<Item> GALVANIC_CELL =
            ITEMS.registerItem("galvanic_cell", GalvanicCellItem::new, () -> new Item.Properties().stacksTo(1).durability(4));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.earth_chemistry"))
                    .icon(() -> new ItemStack(ACID_FLASK.get()))
                    .displayItems((params, output) -> {
                        output.accept(LAB_BENCH_ITEM.get());
                        output.accept(DISTILLATION_COLUMN_ITEM.get());
                        output.accept(ELECTROLYSIS_CELL_ITEM.get());
                        output.accept(LEACHING_VAT_ITEM.get());
                        output.accept(LITMUS_STRIP.get());
                        output.accept(ACID_FLASK.get());
                        output.accept(ALKALI_SALT.get());
                        output.accept(REFINED_FLUX.get());
                        output.accept(PURIFIED_METAL_POWDER.get());
                        output.accept(PURIFIED_COPPER_POWDER.get());
                        output.accept(PURIFIED_GOLD_POWDER.get());
                        output.accept(NEUTRALIZING_SALVE.get());
                        output.accept(CATALYST_CRYSTAL.get());
                        output.accept(THERMITE_CHARGE.get());
                        output.accept(SUPERPHOSPHATE_FERTILIZER.get());
                        output.accept(GALVANIC_CELL.get());
                    })
                    .build());

    private ChemistryItems() {}

    /**
     * Strict friendly-fire guard for tactical chemical weapons:
     * never injures the caster, allied teammates, villagers, or tamed pets.
     */
    public static boolean isValidOffensiveTarget(LivingEntity target, Player caster) {
        if (target == caster || !target.isAlive()) return false;
        if (target.isAlliedTo(caster)) return false;
        if (target instanceof AbstractVillager) return false;
        if (target instanceof TamableAnimal tame && tame.isTame()) return false;
        return true;
    }

    public static Component localizedPhClass(ChemistryMath.AcidityClass cls) {
        return Component.translatable("ph.earth_chemistry." + cls.name().toLowerCase(Locale.ROOT));
    }

    public static final class LitmusStripItem extends Item {
        public LitmusStripItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            HitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
            BlockPos pos = hit.getType() == HitResult.Type.BLOCK
                    ? ((BlockHitResult) hit).getBlockPos()
                    : player.blockPosition();
            if (level instanceof ServerLevel sl) {
                var cell = WorldFluidMixtureData.get(sl).getSparse(pos);
                int salt = cell.ppmOf(SubstanceRegistry.SALT);
                int redstone = cell.ppmOf("earth_core:redstone");
                int qi = cell.ppmOf(SubstanceRegistry.SPIRIT_QI);
                double ph = EarthCoreApi.chemistry().estimatePh(redstone / 2, salt / 3, salt);
                var cls = ChemistryMath.classifyPh(ph);
                player.sendOverlayMessage(Component.translatable(
                        "message.earth_chemistry.litmus_reading",
                        String.format(Locale.ROOT, "%.2f", ph),
                        localizedPhClass(cls),
                        salt / 1000,
                        qi / 1000));
                sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.3f);
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class AcidFlaskItem extends Item {
        public AcidFlaskItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!player.isShiftKeyDown()) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.acid_need_sneak"));
                }
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel sl) {
                var look = player.getLookAngle();
                double cx = player.getX() + look.x * 2.4D;
                double cy = player.getY() + 0.9D + look.y * 1.4D;
                double cz = player.getZ() + look.z * 2.4D;
                AABB area = new AABB(cx - 2.6D, cy - 1.6D, cz - 2.6D, cx + 2.6D, cy + 1.8D, cz + 2.6D);
                int affected = 0;
                for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, e -> isValidOffensiveTarget(e, player))) {
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 180, 1));
                    target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
                    target.hurtServer(sl, sl.damageSources().magic(), 5.0f);
                    affected++;
                }
                sl.sendParticles(ParticleTypes.ITEM_SLIME, cx, cy, cz, 26, 1.3, 0.5, 1.3, 0.08);
                sl.sendParticles(ParticleTypes.SMOKE, cx, cy + 0.2, cz, 12, 0.9, 0.4, 0.9, 0.03);
                sl.playSound(null, player.blockPosition(), SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.9f, 0.95f);
                if (!player.isCreative()) stack.shrink(1);
                player.getCooldowns().addCooldown(stack, 18);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.acid_splash", affected));
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class AlkaliSaltItem extends Item {
        public AlkaliSaltItem(Properties properties) { super(properties); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!player.isShiftKeyDown()) return InteractionResult.PASS;
            if (!level.isClientSide() && level instanceof ServerLevel sl) {
                AABB allyArea = player.getBoundingBox().inflate(5.0D);
                int purified = 0;
                for (LivingEntity ally : sl.getEntitiesOfClass(LivingEntity.class, allyArea, e -> e instanceof Player || e.isAlliedTo(player))) {
                    boolean cleared = ally.removeEffect(MobEffects.POISON)
                            | ally.removeEffect(MobEffects.WITHER)
                            | ally.removeEffect(MobEffects.WEAKNESS)
                            | ally.removeEffect(MobEffects.HUNGER)
                            | ally.removeEffect(MobEffects.NAUSEA);
                    if (cleared) purified++;
                }
                AABB enemyArea = player.getBoundingBox().inflate(4.5D);
                int burned = 0;
                for (LivingEntity hostile : sl.getEntitiesOfClass(LivingEntity.class, enemyArea,
                        e -> e instanceof Enemy && isValidOffensiveTarget(e, player))) {
                    hostile.hurtServer(sl, sl.damageSources().magic(), 3.5F);
                    hostile.igniteForSeconds(2.0F);
                    sl.sendParticles(ParticleTypes.FLAME, hostile.getX(), hostile.getY() + 0.9D, hostile.getZ(), 8, 0.25D, 0.3D, 0.25D, 0.03D);
                    burned++;
                }
                if (purified == 0 && burned == 0) {
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.alkali_no_target"));
                    return InteractionResult.PASS;
                }
                if (!player.getAbilities().instabuild) stack.shrink(1);
                sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.75F, 1.35F);
                sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.9D, player.getZ(), 18, 1.5D, 0.4D, 1.5D, 0.04D);
                sl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0D, player.getZ(), 12, 1.2D, 0.5D, 1.2D, 0.03D);
                player.getCooldowns().addCooldown(stack, 50);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.alkali_pulse", purified, burned));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class NeutralizingSalveItem extends Item {
        public NeutralizingSalveItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            boolean hasDebuff = player.hasEffect(MobEffects.POISON)
                    || player.hasEffect(MobEffects.WITHER)
                    || player.hasEffect(MobEffects.HUNGER)
                    || player.hasEffect(MobEffects.WEAKNESS)
                    || player.hasEffect(MobEffects.NAUSEA);
            boolean injured = player.getHealth() < player.getMaxHealth() - 0.01F;
            if (!hasDebuff && !injured) {
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.salve_not_needed"));
                return InteractionResult.PASS;
            }
            player.removeEffect(MobEffects.POISON);
            player.removeEffect(MobEffects.WITHER);
            player.removeEffect(MobEffects.HUNGER);
            player.removeEffect(MobEffects.WEAKNESS);
            player.removeEffect(MobEffects.NAUSEA);
            player.heal(4.0F);
            if (!player.isCreative()) stack.shrink(1);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.45, 0.45, 0.45, 0.03);
                sl.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.3, player.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
                sl.playSound(null, player.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.PLAYERS, 0.8f, 1.1f);
            }
            player.getCooldowns().addCooldown(stack, 20);
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.salve_used"));
            return InteractionResult.SUCCESS;
        }
    }

    /**
     * Exothermic Iron-Oxide Thermite Charge:
     * - Shift+Right-Click on a block: melts a 3x3 mining tunnel face (or cleanly breaches 1 Obsidian block).
     * - Shift+Right-Click in air/combat: unleashes a 4.5m molten slag cone against non-allied enemies.
     */
    public static final class ThermiteChargeItem extends Item {
        public ThermiteChargeItem(Properties props) { super(props); }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            Player player = ctx.getPlayer();
            if (player == null) return InteractionResult.PASS;
            if (!player.isShiftKeyDown()) {
                if (!ctx.getLevel().isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.thermite_need_sneak"));
                }
                return InteractionResult.PASS;
            }
            Level level = ctx.getLevel();
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;

            BlockPos center = ctx.getClickedPos();
            BlockState centerState = sl.getBlockState(center);
            ItemStack stack = ctx.getItemInHand();

            // Special obsidian / crying obsidian breaching mode (melts 1 block cleanly into drop)
            if (centerState.is(Blocks.OBSIDIAN) || centerState.is(Blocks.CRYING_OBSIDIAN)) {
                if (sl.destroyBlock(center, true, player)) {
                    sl.sendParticles(ParticleTypes.LAVA, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 22, 0.4, 0.4, 0.4, 0.08);
                    sl.sendParticles(ParticleTypes.FLAME, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 18, 0.35, 0.35, 0.35, 0.05);
                    sl.playSound(null, center, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 0.75F);
                    if (!player.isCreative()) stack.shrink(1);
                    player.getCooldowns().addCooldown(stack, 30);
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.thermite_obsidian"));
                    return InteractionResult.SUCCESS;
                }
                return InteractionResult.PASS;
            }

            // Standard 3x3 face-aligned exothermic rock-melting mode (never breaks Bedrock, Obsidian, or BlockEntities)
            Direction.Axis axis = ctx.getClickedFace().getAxis();
            int melted = 0;
            for (int u = -1; u <= 1; u++) {
                for (int v = -1; v <= 1; v++) {
                    BlockPos p = switch (axis) {
                        case X -> center.offset(0, u, v);
                        case Y -> center.offset(u, 0, v);
                        case Z -> center.offset(u, v, 0);
                    };
                    BlockState st = sl.getBlockState(p);
                    if (st.isAir() || sl.getBlockEntity(p) != null) continue;
                    float speed = st.getDestroySpeed(sl, p);
                    if (speed <= 0.0F || speed > 8.0F) continue;
                    if (sl.destroyBlock(p, true, player)) {
                        melted++;
                        sl.sendParticles(ParticleTypes.FLAME, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
                    }
                }
            }
            if (melted == 0) {
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.thermite_no_target"));
                return InteractionResult.PASS;
            }
            sl.sendParticles(ParticleTypes.LAVA, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 16, 0.7, 0.5, 0.7, 0.06);
            sl.playSound(null, center, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.85F, 0.9F);
            if (!player.isCreative()) stack.shrink(1);
            player.getCooldowns().addCooldown(stack, 25);
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.thermite_breach", melted));
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!player.isShiftKeyDown()) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.thermite_need_sneak"));
                }
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
            ItemStack stack = player.getItemInHand(hand);
            var look = player.getLookAngle();
            double cx = player.getX() + look.x * 2.6D;
            double cy = player.getY() + 1.0D + look.y * 1.6D;
            double cz = player.getZ() + look.z * 2.6D;
            AABB cone = new AABB(cx - 2.3D, cy - 1.5D, cz - 2.3D, cx + 2.3D, cy + 1.8D, cz + 2.3D);
            int affected = 0;
            for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, cone, e -> isValidOffensiveTarget(e, player))) {
                target.igniteForSeconds(4.0F);
                target.hurtServer(sl, sl.damageSources().onFire(), 7.0F);
                affected++;
            }
            if (affected == 0) {
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.thermite_no_target"));
                return InteractionResult.PASS;
            }
            sl.sendParticles(ParticleTypes.LAVA, cx, cy, cz, 24, 1.1, 0.5, 1.1, 0.08);
            sl.sendParticles(ParticleTypes.FLAME, cx, cy, cz, 28, 1.2, 0.5, 1.2, 0.06);
            sl.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9F, 0.8F);
            if (!player.isCreative()) stack.shrink(1);
            player.getCooldowns().addCooldown(stack, 25);
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.thermite_combat", affected));
            return InteractionResult.SUCCESS;
        }
    }

    /**
     * Acid-treated Superphosphate Mineral Fertilizer:
     * Right-click crops/saplings/farmland to accelerate up to 12 bonemealable blocks across a 5x5 area.
     */
    public static final class SuperphosphateFertilizerItem extends Item {
        public SuperphosphateFertilizerItem(Properties props) { super(props); }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            Player player = ctx.getPlayer();
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;

            BlockPos center = ctx.getClickedPos();
            int grown = 0;
            for (int dx = -2; dx <= 2 && grown < 12; dx++) {
                for (int dz = -2; dz <= 2 && grown < 12; dz++) {
                    for (int dy = -1; dy <= 1 && grown < 12; dy++) {
                        BlockPos p = center.offset(dx, dy, dz);
                        BlockState st = sl.getBlockState(p);
                        if (st.getBlock() instanceof BonemealableBlock crop && crop.isValidBonemealTarget(sl, p, st)) {
                            crop.performBonemeal(sl, sl.getRandom(), p, st);
                            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 4, 0.25, 0.2, 0.25, 0.02);
                            grown++;
                        }
                    }
                }
            }
            if (grown == 0) {
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.fertilizer_none"));
                }
                return InteractionResult.PASS;
            }
            sl.playSound(null, center, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 0.9F, 1.1F);
            if (player != null) {
                if (!player.isCreative()) ctx.getItemInHand().shrink(1);
                player.getCooldowns().addCooldown(ctx.getItemInHand(), 10);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.fertilizer_used", grown));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /**
     * Reusable Copper-Zinc Voltaic Galvanic Cell (4 charges):
     * - Insert in Electrolysis Cell Slot 1 for 4 cycles at 1.25x speed (replaces sacrificial copper ingots).
     * - Shift+Right-Click in combat to discharge a 5.5m Voltaic Arc stunning up to 4 hostile targets (1 charge).
     */
    public static final class GalvanicCellItem extends Item {
        public GalvanicCellItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!player.isShiftKeyDown()) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("message.earth_chemistry.galvanic_hint"));
                }
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
            ItemStack stack = player.getItemInHand(hand);
            AABB area = player.getBoundingBox().inflate(5.5D);
            List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> isValidOffensiveTarget(e, player) && (e instanceof Enemy || e.getLastHurtByMob() == player));
            targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
            int shocked = 0;
            for (LivingEntity target : targets) {
                if (shocked >= 4) break;
                target.hurtServer(sl, sl.damageSources().magic(), 5.5F);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.35, 0.45, 0.35, 0.06);
                shocked++;
            }
            if (shocked == 0) {
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.galvanic_no_target"));
                return InteractionResult.PASS;
            }
            sl.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.55F, 1.55F);
            if (!player.isCreative()) {
                stack.hurtAndBreak(1, player, hand);
            }
            player.getCooldowns().addCooldown(stack, 30);
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.galvanic_arc", shocked));
            return InteractionResult.SUCCESS;
        }
    }
}
