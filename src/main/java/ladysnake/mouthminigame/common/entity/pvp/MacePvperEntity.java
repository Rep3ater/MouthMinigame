package ladysnake.mouthminigame.common.entity.pvp;

import ladysnake.mouthminigame.common.quiz.QuizPaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Mace PvPer mob: uses cobwebs to trap opponents, wind charges for vertical launches
 * and mid-range disruption, and falling mace smashes for heavy burst damage.
 */
public class MacePvperEntity extends AbstractPvpPlayerMob {
    private int windChargeCooldown = 50;
    private int cobwebCooldown = 70;
    private int windLaunchGraceTicks;
    private int offhandDisplayTicks;

    public MacePvperEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void equipLoadout() {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.WIND_CHARGE));
    }

    @Override
    public QuizPaper getPaper() {
        return QuizPaper.BARNABEI;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            return;
        }

        if (windChargeCooldown > 0) windChargeCooldown--;
        if (cobwebCooldown > 0) cobwebCooldown--;
        if (windLaunchGraceTicks > 0) windLaunchGraceTicks--;
        if (offhandDisplayTicks > 0) {
            offhandDisplayTicks--;
            if (offhandDisplayTicks == 0) {
                this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.WIND_CHARGE));
            }
        }

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            setHeavyWindup(0);
            return;
        }

        double dist = this.distanceTo(target);

        // Place cobweb at target's feet when close and grounded, then wind-launch for a mace smash
        if (cobwebCooldown <= 0 && dist <= 4.5D && target.onGround() && this.hasLineOfSight(target)) {
            if (tryPlaceCobwebOnTarget(target)) {
                cobwebCooldown = 150 + this.random.nextInt(60);
                if (windChargeCooldown <= 20) {
                    launchWithWindCharge(target);
                    windChargeCooldown = 95 + this.random.nextInt(35);
                }
            }
        }

        // Self-launch with wind charge when close/medium range to set up a mace smash
        if (windChargeCooldown <= 0 && this.onGround() && dist <= 7.5D && this.hasLineOfSight(target)) {
            launchWithWindCharge(target);
            windChargeCooldown = 95 + this.random.nextInt(35);
        } else if (windChargeCooldown <= 0 && dist > 7.5D && dist < 15.0D && this.hasLineOfSight(target)) {
            throwWindChargeAt(target);
            windChargeCooldown = 80 + this.random.nextInt(40);
        }

        // Mid-air steering toward target for a falling mace smash
        if (!this.onGround() && this.getDeltaMovement().y < 0.35D) {
            setHeavyWindup(this.fallDistance > 1.2F ? 4 : 0);
            Vec3 toTarget = target.position().subtract(this.position());
            Vec3 horiz = new Vec3(toTarget.x, 0.0D, toTarget.z);
            if (horiz.lengthSqr() > 0.05D) {
                Vec3 steer = horiz.normalize().scale(0.065D);
                this.setDeltaMovement(this.getDeltaMovement().add(steer.x, 0.0D, steer.z));
            }
        } else {
            setHeavyWindup(0);
        }

        // Execute mace smash or normal mace hit
        if (attackCooldownTicks <= 0 && dist <= 3.35D && this.hasLineOfSight(target)) {
            if (this.fallDistance > 1.5F && !this.onGround()) {
                performMaceSmash(target);
            } else {
                performPlayerAttack(target, 6.5F, 16, true, false);
            }
        }

        moveWithStrafe(target, 0.34D, 2.55F, true, false);
    }

    private void performMaceSmash(LivingEntity target) {
        float extraDamage = Math.min(this.fallDistance * 2.5F, 16.0F);
        float totalDamage = 6.0F + extraDamage;
        boolean heavy = this.fallDistance > 5.0F;

        DamageSource source = this.damageSources().mobAttack(this);
        boolean hurt = target.hurt(source, totalDamage);
        this.swing(InteractionHand.MAIN_HAND, true);
        this.attackCooldownTicks = 18;
        this.fallDistance = 0.0F;
        setHeavyWindup(0);

        if (hurt) {
            this.playSound(heavy ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND, 1.15F, 1.0F);
            Vec3 launchBack = target.position().subtract(this.position());
            Vec3 horiz = new Vec3(launchBack.x, 0.0D, launchBack.z);
            if (horiz.lengthSqr() > 1.0E-4D) {
                horiz = horiz.normalize();
                target.push(horiz.x * 0.55D, 0.42D, horiz.z * 0.55D);
            }
            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                    ParticleTypes.GUST_EMITTER_SMALL,
                    target.getX(),
                    target.getY(0.3D),
                    target.getZ(),
                    2,
                    0.3D,
                    0.2D,
                    0.3D,
                    0.05D
                );
                serverLevel.sendParticles(
                    ParticleTypes.CRIT,
                    target.getX(),
                    target.getY(0.7D),
                    target.getZ(),
                    14,
                    0.35D,
                    0.3D,
                    0.35D,
                    0.2D
                );
            }
            // Bounce slightly like a real mace hit
            this.setDeltaMovement(this.getDeltaMovement().x * 0.5D, 0.38D, this.getDeltaMovement().z * 0.5D);
        }
    }

    private void launchWithWindCharge(LivingEntity target) {
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.WIND_CHARGE));
        this.swing(InteractionHand.OFF_HAND, true);
        this.jumpFromGround();

        Vec3 toTarget = target.position().subtract(this.position());
        Vec3 horiz = new Vec3(toTarget.x, 0.0D, toTarget.z);
        Vec3 forwardBoost = horiz.lengthSqr() > 0.04D ? horiz.normalize().scale(0.38D) : Vec3.ZERO;

        WindCharge charge = new WindCharge(this.level(), this.getX(), this.getY() + 0.15D, this.getZ(), new Vec3(0.0D, -0.8D, 0.0D));
        charge.setOwner(this);
        this.level().addFreshEntity(charge);

        this.setDeltaMovement(forwardBoost.x, 0.92D, forwardBoost.z);
        this.hasImpulse = true;
        this.windLaunchGraceTicks = 55;
        this.playSound(SoundEvents.WIND_CHARGE_THROW, 0.9F, 1.0F);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, this.getX(), this.getY() + 0.2D, this.getZ(), 1, 0.1D, 0.1D, 0.1D, 0.02D);
        }
    }

    private void throwWindChargeAt(LivingEntity target) {
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.WIND_CHARGE));
        this.swing(InteractionHand.OFF_HAND, true);

        Vec3 start = new Vec3(this.getX(), this.getEyeY() - 0.1D, this.getZ());
        Vec3 aim = target.getEyePosition().subtract(start).normalize().scale(1.35D);
        WindCharge charge = new WindCharge(this.level(), start.x, start.y, start.z, aim);
        charge.setOwner(this);
        this.level().addFreshEntity(charge);
        this.playSound(SoundEvents.WIND_CHARGE_THROW, 0.9F, 1.0F);
    }

    private boolean tryPlaceCobwebOnTarget(LivingEntity target) {
        BlockPos feetPos = target.blockPosition();
        if (!this.level().getBlockState(feetPos).canBeReplaced()) {
            return false;
        }
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.COBWEB));
        this.swing(InteractionHand.OFF_HAND, true);
        this.offhandDisplayTicks = 14;
        this.level().setBlockAndUpdate(feetPos, Blocks.COBWEB.defaultBlockState());
        this.level().playSound(null, feetPos, SoundEvents.COBWEB_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        if (windLaunchGraceTicks > 0) {
            return false;
        }
        return super.causeFallDamage(fallDistance, multiplier * 0.5F, source);
    }
}
