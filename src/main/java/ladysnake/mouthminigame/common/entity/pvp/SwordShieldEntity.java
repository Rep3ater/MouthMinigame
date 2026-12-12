package ladysnake.mouthminigame.common.entity.pvp;

import ladysnake.mouthminigame.common.quiz.QuizPaper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Sword & Shield PvP mob: lands quick sword combos, blocks incoming frontal attacks with its shield,
 * plays more defensively when low on health, and pushes aggressively forward when the enemy is low.
 */
public class SwordShieldEntity extends AbstractPvpPlayerMob {
    private int shieldDisabledTicks;
    private int shieldHoldTicks;
    private int comboHitsLeft;

    public SwordShieldEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void equipLoadout() {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
    }

    @Override
    public QuizPaper getPaper() {
        return QuizPaper.PURUSHOTTAM;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            return;
        }

        if (shieldDisabledTicks > 0) {
            shieldDisabledTicks--;
            setBlocking(false);
        }
        if (shieldHoldTicks > 0) {
            shieldHoldTicks--;
        }

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            setBlocking(false);
            return;
        }

        double dist = this.distanceTo(target);
        boolean selfLow = this.getHealth() < this.getMaxHealth() * 0.45F;
        boolean enemyLow = target.getHealth() < target.getMaxHealth() * 0.45F;

        boolean canBlock = shieldDisabledTicks <= 0;

        if (enemyLow) {
            // Enemy is low: drop shield and sprint forward relentlessly with quick combos & jump-crits
            setBlocking(false);
            moveWithStrafe(target, 0.36D, 2.3F, true, false);
            if (attackCooldownTicks <= 0 && dist <= 3.2D && this.hasLineOfSight(target)) {
                performPlayerAttack(target, 7.0F, 11, true, false);
            }
            return;
        }

        if (selfLow) {
            // Low health: defensive shield posture, spacing back, counter-striking only when safe
            if (canBlock && (dist < 4.5D || shieldHoldTicks > 0)) {
                setBlocking(true);
            } else {
                setBlocking(false);
            }

            moveWithStrafe(target, 0.30D, 3.3F, false, true);

            if (attackCooldownTicks <= 0 && dist <= 2.95D && this.hasLineOfSight(target) && shieldHoldTicks <= 0) {
                setBlocking(false);
                if (performPlayerAttack(target, 7.0F, 12, false, false)) {
                    shieldHoldTicks = 16;
                }
            }
            return;
        }

        // Balanced duel: quick 2-hit combos, raising shield briefly between exchanges
        if (canBlock && shieldHoldTicks > 0) {
            setBlocking(true);
            moveWithStrafe(target, 0.28D, 2.8F, false, false);
        } else {
            setBlocking(false);
            moveWithStrafe(target, 0.34D, 2.45F, true, false);
            if (attackCooldownTicks <= 0 && dist <= 3.15D && this.hasLineOfSight(target)) {
                if (performPlayerAttack(target, 7.0F, 11, true, false)) {
                    comboHitsLeft = comboHitsLeft > 0 ? comboHitsLeft - 1 : 1;
                    if (comboHitsLeft == 0 && canBlock && this.random.nextInt(3) != 0) {
                        shieldHoldTicks = 12 + this.random.nextInt(10);
                    }
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && isBlocking() && shieldDisabledTicks <= 0 && !source.is(DamageTypeTags.BYPASSES_SHIELD)) {
            Vec3 sourcePos = source.getSourcePosition();
            if (sourcePos != null) {
                Vec3 viewVec = this.getViewVector(1.0F);
                Vec3 toSource = sourcePos.subtract(this.position());
                toSource = new Vec3(toSource.x, 0.0D, toSource.z);
                if (toSource.lengthSqr() > 1.0E-5D) {
                    toSource = toSource.normalize();
                    if (toSource.dot(new Vec3(viewVec.x, 0.0D, viewVec.z).normalize()) > 0.0D) {
                        this.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);

                        if (source.getEntity() instanceof LivingEntity attacker) {
                            if (attacker.getMainHandItem().getItem() instanceof AxeItem) {
                                shieldDisabledTicks = 100;
                                setBlocking(false);
                                this.playSound(SoundEvents.SHIELD_BREAK, 1.0F, 0.9F);
                            } else {
                                attacker.knockback(0.45D, this.getX() - attacker.getX(), this.getZ() - attacker.getZ());
                            }
                        }

                        // Counter-strike readiness right after blocking
                        if (shieldHoldTicks > 4) {
                            shieldHoldTicks = 4;
                        }
                        return false;
                    }
                }
            }
        }
        return super.hurt(source, amount);
    }
}
