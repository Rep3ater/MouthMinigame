package ladysnake.mouthminigame.common.entity.pvp;

import ladysnake.mouthminigame.common.quiz.QuizPaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Bull Demon: heavy-hitting axe PvP mob that places cobblestone blocks for spacing/climbing,
 * eats bread to recover health, and occasionally drinks potions mid-fight.
 */
public class BullDemonEntity extends AbstractPvpPlayerMob {
    private enum ConsumableAction {
        NONE,
        BREAD,
        POTION_HEAL,
        POTION_SPEED,
        POTION_STRENGTH
    }

    private ConsumableAction activeConsumable = ConsumableAction.NONE;
    private int consumableTicks;
    private int eatCooldown;
    private int potionCooldown = 140;
    private int blockPlaceCooldown = 60;
    private int offhandDisplayTicks;
    private boolean nextBuffStrength;

    public BullDemonEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void equipLoadout() {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
        this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    @Override
    public QuizPaper getPaper() {
        return QuizPaper.FREDERICH;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            return;
        }

        if (eatCooldown > 0) eatCooldown--;
        if (potionCooldown > 0) potionCooldown--;
        if (blockPlaceCooldown > 0) blockPlaceCooldown--;
        if (offhandDisplayTicks > 0) {
            offhandDisplayTicks--;
            if (offhandDisplayTicks == 0 && activeConsumable == ConsumableAction.NONE) {
                this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
        }

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            cancelConsumable();
            return;
        }

        if (activeConsumable != ConsumableAction.NONE) {
            tickConsumable(target);
            return;
        }

        double dist = this.distanceTo(target);
        boolean lowHp = this.getHealth() < this.getMaxHealth() * 0.65F;

        // Place a cobblestone block between self and target when low HP or boost underfoot to climb
        if (blockPlaceCooldown <= 0) {
            if (lowHp && dist < 5.5D && tryPlaceDefensiveBlock(target)) {
                blockPlaceCooldown = 95 + this.random.nextInt(45);
            } else if (dist > 3.2D && dist < 9.0D && target.getY() > this.getY() + 0.8D && tryPlaceBridgeOrBoostBlock()) {
                blockPlaceCooldown = 90 + this.random.nextInt(45);
            }
        }

        // Start drinking a potion occasionally (healing if hurt, otherwise Swiftness/Strength)
        if (potionCooldown <= 0 && (dist > 3.8D || lowHp)) {
            if (this.getHealth() < this.getMaxHealth() * 0.50F) {
                startConsumable(ConsumableAction.POTION_HEAL, 28, createPotionStack(Potions.HEALING));
            } else {
                ConsumableAction buff = nextBuffStrength ? ConsumableAction.POTION_STRENGTH : ConsumableAction.POTION_SPEED;
                Holder<Potion> potion = nextBuffStrength ? Potions.STRENGTH : Potions.SWIFTNESS;
                nextBuffStrength = !nextBuffStrength;
                startConsumable(buff, 28, createPotionStack(potion));
            }
            potionCooldown = 320 + this.random.nextInt(120);
            return;
        }

        // Eat bread when damaged and safe enough (or after creating space with a block)
        if (lowHp && eatCooldown <= 0 && dist > 2.6D) {
            startConsumable(ConsumableAction.BREAD, 32, new ItemStack(Items.BREAD));
            eatCooldown = 175 + this.random.nextInt(45);
            return;
        }

        // Heavy axe windup & strike
        int windup = getHeavyWindup();
        if (windup > 0) {
            setHeavyWindup(windup - 1);
            moveWithStrafe(target, 0.34D, 2.7F, true, false);
            if (windup - 1 == 0) {
                performPlayerAttack(target, 9.0F, 22, true, true);
            }
            return;
        }

        if (attackCooldownTicks <= 0 && dist <= 3.3D && this.hasLineOfSight(target)) {
            setHeavyWindup(6);
        }

        boolean aggressive = !lowHp || this.hasEffect(MobEffects.DAMAGE_BOOST);
        moveWithStrafe(target, 0.34D, 2.75F, aggressive, lowHp && eatCooldown <= 20);
    }

    private void startConsumable(ConsumableAction action, int duration, ItemStack offhandItem) {
        this.activeConsumable = action;
        this.consumableTicks = duration;
        this.setUsingConsumable(true);
        this.setHeavyWindup(0);
        this.setSprinting(false);
        this.setItemSlot(EquipmentSlot.OFFHAND, offhandItem);
    }

    private void cancelConsumable() {
        if (activeConsumable != ConsumableAction.NONE) {
            activeConsumable = ConsumableAction.NONE;
            consumableTicks = 0;
            setUsingConsumable(false);
            this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    private void tickConsumable(LivingEntity target) {
        moveWithStrafe(target, 0.19D, 5.5F, false, true);

        if (consumableTicks % 4 == 0) {
            boolean isBread = activeConsumable == ConsumableAction.BREAD;
            this.playSound(isBread ? SoundEvents.GENERIC_EAT : SoundEvents.GENERIC_DRINK, 0.85F, 0.95F + this.random.nextFloat() * 0.1F);
            if (isBread && this.level() instanceof ServerLevel serverLevel) {
                Vec3 look = this.getLookAngle();
                serverLevel.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BREAD)),
                    this.getX() + look.x * 0.35D,
                    this.getEyeY() - 0.15D,
                    this.getZ() + look.z * 0.35D,
                    4,
                    0.08D,
                    0.08D,
                    0.08D,
                    0.04D
                );
            }
        }

        consumableTicks--;
        if (consumableTicks <= 0) {
            switch (activeConsumable) {
                case BREAD -> {
                    this.heal(5.0F);
                    this.playSound(SoundEvents.PLAYER_BURP, 0.7F, 1.0F);
                }
                case POTION_HEAL -> this.heal(6.0F);
                case POTION_SPEED -> this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 0));
                case POTION_STRENGTH -> this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 160, 0));
                case NONE -> {}
            }
            cancelConsumable();
        }
    }

    private boolean tryPlaceDefensiveBlock(LivingEntity target) {
        Vec3 dir = target.position().subtract(this.position());
        Vec3 horiz = new Vec3(dir.x, 0.0D, dir.z);
        if (horiz.lengthSqr() < 0.01D) {
            return false;
        }
        horiz = horiz.normalize();
        BlockPos basePos = BlockPos.containing(this.getX() + horiz.x * 1.55D, this.getY(), this.getZ() + horiz.z * 1.55D);
        if (basePos.equals(this.blockPosition())) {
            return false;
        }

        boolean placedAny = placeCobblestoneIfReplaceable(basePos);
        placedAny |= placeCobblestoneIfReplaceable(basePos.above());
        if (placedAny) {
            showCobblestoneInOffhand();
        }
        return placedAny;
    }

    private boolean tryPlaceBridgeOrBoostBlock() {
        BlockPos feetPos = this.blockPosition();
        if (this.onGround()) {
            this.jumpFromGround();
        }
        if (placeCobblestoneIfReplaceable(feetPos)) {
            this.setPos(this.getX(), feetPos.getY() + 1.05D, this.getZ());
            showCobblestoneInOffhand();
            return true;
        }
        return false;
    }

    private boolean placeCobblestoneIfReplaceable(BlockPos pos) {
        BlockState existing = this.level().getBlockState(pos);
        if (!existing.canBeReplaced()) {
            return false;
        }
        this.level().setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
        this.level().playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.9F, 1.0F);
        return true;
    }

    private void showCobblestoneInOffhand() {
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.COBBLESTONE));
        this.swing(InteractionHand.OFF_HAND, true);
        this.offhandDisplayTicks = 12;
    }

    private static ItemStack createPotionStack(Holder<Potion> potion) {
        return PotionContents.createItemStack(Items.POTION, potion);
    }
}
