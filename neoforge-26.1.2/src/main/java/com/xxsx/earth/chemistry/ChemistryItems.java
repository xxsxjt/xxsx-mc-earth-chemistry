package com.xxsx.earth.chemistry;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.fluid.WorldFluidMixtureData;
import com.xxsx.earth.core.matter.SubstanceRegistry;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ChemistryItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EarthChemistry.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EarthChemistry.MODID);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> LAB_BENCH_ITEM =
            ITEMS.registerSimpleBlockItem("lab_bench", ChemistryBlocks.LAB_BENCH);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DISTILLATION_COLUMN_ITEM =
            ITEMS.registerSimpleBlockItem("distillation_column", ChemistryBlocks.DISTILLATION_COLUMN);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ELECTROLYSIS_CELL_ITEM =
            ITEMS.registerSimpleBlockItem("electrolysis_cell", ChemistryBlocks.ELECTROLYSIS_CELL);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> LEACHING_VAT_ITEM =
            ITEMS.registerSimpleBlockItem("leaching_vat", ChemistryBlocks.LEACHING_VAT);

    public static final DeferredItem<Item> LITMUS_STRIP =
            ITEMS.registerItem("litmus_strip", LitmusStripItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> ACID_FLASK =
            ITEMS.registerItem("acid_flask", AcidFlaskItem::new, () -> new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> ALKALI_SALT =
            ITEMS.registerSimpleItem("alkali_salt", () -> new Item.Properties().stacksTo(64));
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
                    })
                    .build());

    private ChemistryItems() {}

    public static final class LitmusStripItem extends Item {
        public LitmusStripItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            HitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
            BlockPos pos = hit.getType() == HitResult.Type.BLOCK
                    ? ((net.minecraft.world.phys.BlockHitResult) hit).getBlockPos()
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
                        String.format("%.2f", ph), cls.name(), salt / 1000, qi / 1000));
                sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.3f);
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class AcidFlaskItem extends Item {
        public AcidFlaskItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel sl) {
                var look = player.getLookAngle();
                double cx = player.getX() + look.x * 2.4D;
                double cy = player.getY() + 0.9D + look.y * 1.4D;
                double cz = player.getZ() + look.z * 2.4D;
                AABB area = new AABB(cx - 2.6D, cy - 1.6D, cz - 2.6D, cx + 2.6D, cy + 1.8D, cz + 2.6D);
                int affected = 0;
                for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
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
                AABB area = player.getBoundingBox().inflate(5.0D);
                int purified = 0;
                for (LivingEntity ally : sl.getEntitiesOfClass(LivingEntity.class, area, e -> e instanceof Player || e.isAlliedTo(player))) {
                    boolean cleared = ally.removeEffect(MobEffects.POISON) | ally.removeEffect(MobEffects.WITHER)
                            | ally.removeEffect(MobEffects.WEAKNESS) | ally.removeEffect(MobEffects.HUNGER);
                    if (cleared) purified++;
                }
                if (!player.getAbilities().instabuild) stack.shrink(1);
                sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7F, 1.35F);
                sl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.9D, player.getZ(), 18, 1.5D, 0.4D, 1.5D, 0.04D);
                sl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0D, player.getZ(), 12, 1.2D, 0.5D, 1.2D, 0.03D);
                player.getCooldowns().addCooldown(stack, 60);
                player.sendOverlayMessage(Component.translatable("message.earth_chemistry.alkali_pulse", purified));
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
            player.removeEffect(MobEffects.POISON);
            player.removeEffect(MobEffects.WITHER);
            player.removeEffect(MobEffects.HUNGER);
            player.removeEffect(MobEffects.WEAKNESS);
            player.heal(4.0F);
            if (!player.isCreative()) stack.shrink(1);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.45, 0.45, 0.45, 0.03);
                sl.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.3, player.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
                sl.playSound(null, player.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.PLAYERS, 0.8f, 1.1f);
            }
            player.sendOverlayMessage(Component.translatable("message.earth_chemistry.salve_used"));
            return InteractionResult.SUCCESS;
        }
    }
}
