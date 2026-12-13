package com.xxsx.earth.chemistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

/**
 * Physical thrown Concentrated Acid Flask projectile:
 * - Flies with potion arc and green corrosive vapor trail
 * - Shatters on impact: corrodes nearby non-allied targets (friendly-fire safe)
 * - Chemically accelerates WeatheringCopper oxidation on exposed copper blocks within 2 blocks
 */
public final class ThrownAcidFlask extends ThrowableItemProjectile {

    public ThrownAcidFlask(EntityType<? extends ThrownAcidFlask> type, Level level) {
        super(type, level);
    }

    public ThrownAcidFlask(Level level, LivingEntity owner, ItemStack stack) {
        super(EarthChemistry.THROWN_ACID_FLASK.get(), owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ChemistryItems.ACID_FLASK.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.level().addParticle(ParticleTypes.ITEM_SLIME, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level() instanceof ServerLevel sl) {
            double cx = this.getX();
            double cy = this.getY();
            double cz = this.getZ();
            Entity owner = this.getOwner();
            Player caster = owner instanceof Player p ? p : null;

            AABB area = new AABB(cx - 2.6, cy - 1.5, cz - 2.6, cx + 2.6, cy + 1.8, cz + 2.6);
            for (LivingEntity target : sl.getEntitiesOfClass(LivingEntity.class, area,
                    e -> caster == null ? e.isAlive() : ChemistryItems.isValidOffensiveTarget(e, caster))) {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 180, 1));
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
                target.hurtServer(sl, sl.damageSources().magic(), 5.5F);
            }

            // Authentic chemical reaction: strong acid accelerates copper block oxidation in splash zone!
            BlockPos center = BlockPos.containing(cx, cy, cz);
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-2, -1, -2), center.offset(2, 1, 2))) {
                BlockState st = sl.getBlockState(p);
                if (st.getBlock() instanceof WeatheringCopper copper) {
                    copper.getNext(st).ifPresent(next -> {
                        sl.setBlockAndUpdate(p, next);
                        sl.sendParticles(ParticleTypes.SCRAPE, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
                    });
                }
            }

            sl.sendParticles(ParticleTypes.ITEM_SLIME, cx, cy + 0.2, cz, 30, 1.35, 0.45, 1.35, 0.09);
            sl.sendParticles(ParticleTypes.SMOKE, cx, cy + 0.3, cz, 14, 0.9, 0.4, 0.9, 0.03);
            sl.playSound(null, center, SoundEvents.SPLASH_POTION_BREAK, SoundSource.NEUTRAL, 0.95F, 0.95F);
            sl.playSound(null, center, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.55F, 1.4F);
            this.discard();
        }
    }
}
