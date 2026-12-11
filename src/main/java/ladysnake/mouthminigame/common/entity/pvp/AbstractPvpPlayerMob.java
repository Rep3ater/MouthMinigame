package ladysnake.mouthminigame.common.entity.pvp;

import ladysnake.mouthminigame.common.entity.pvp.QuizPaper;
import ladysnake.mouthminigame.common.network.PaperOpenPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Shared base class for humanoid pro-player PvP mobs.
 * Provides diamond-armor-equivalent stats (20 armor, 8 toughness) without visible armor,
 * synced animation states, sprint-reset attacks, crits, and player-like strafing movement.
 */
public abstract class AbstractPvpPlayerMob extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_BLOCKING =
        SynchedEntityData.defineId(AbstractPvpPlayerMob.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_USING_CONSUMABLE =
        SynchedEntityData.defineId(AbstractPvpPlayerMob.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_HEAVY_WINDUP =
        SynchedEntityData.defineId(AbstractPvpPlayerMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STRAFE_DIR =
        SynchedEntityData.defineId(AbstractPvpPlayerMob.class, EntityDataSerializers.INT);

    protected int attackCooldownTicks;
    protected int sprintResetTicks;
    protected int strafeSwitchTicks;
    protected int strafeDir = 1;
    protected int jumpCritCooldown;
    private boolean paperSpawned;
    private boolean fightStarted;

    protected AbstractPvpPlayerMob(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.setCanPickUpLoot(false);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0F);
        }
    }

    public static AttributeSupplier.Builder createBasePvpAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 20.0D)
            .add(Attributes.ARMOR, 20.0D)
            .add(Attributes.ARMOR_TOUGHNESS, 8.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.32D)
            .add(Attributes.FOLLOW_RANGE, 40.0D)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.0D)
            .add(Attributes.ATTACK_DAMAGE, 6.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BLOCKING, false);
        builder.define(DATA_USING_CONSUMABLE, false);
        builder.define(DATA_HEAVY_WINDUP, 0);
        builder.define(DATA_STRAFE_DIR, 1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return AbstractPvpPlayerMob.this.fightStarted && super.canUse();
            }
        });
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        // Intentionally never equip armor items so diamond protection remains invisible.
        equipLoadout();
    }

    /**
     * Populates mainhand and offhand weapons/items for this PvP archetype.
     */
    protected abstract void equipLoadout();

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(
        ServerLevelAccessor level,
        DifficultyInstance difficulty,
        MobSpawnType spawnType,
        @Nullable SpawnGroupData spawnData
    ) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnType, spawnData);
        this.prepareSpawn();
        return result;
    }

    public abstract QuizPaper getPaper();

    public void prepareSpawn() {
        this.populateDefaultEquipmentSlots(this.level().getRandom(), new DifficultyInstance(this.level().getDifficulty(), 0L, 0L, 1.0F));
        QuizPaper paper = this.getPaper();
        if (paper != null) {
            this.setCustomName(Component.literal(paper.displayName()));
            this.setCustomNameVisible(true);
        }
    }

    public void maybeSpawnPaper() {
        if (this.level().isClientSide || !this.isAlive() || this.paperSpawned || this.fightStarted) {
            return;
        }
        boolean exists = !this.level().getEntitiesOfClass(
            PaperEntity.class,
            this.getBoundingBox().inflate(8.0D),
            paper -> paper.getOwnerMob() == this
        ).isEmpty();
        if (exists) {
            this.paperSpawned = true;
            return;
        }
        this.paperSpawned = true;
        PaperEntity paper = PaperEntity.spawn(
            this.level(),
            this,
            this.getX() + 0.8D,
            this.getY() + 1.2D,
            this.getZ()
        );
        this.level().addFreshEntity(paper);
    }

    public boolean isFightStarted() {
        return this.fightStarted;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && !this.fightStarted) {
            PaperEntity paper = this.findPaper();
            if (paper != null && player.distanceToSqr(paper) < 4.0D) {
                if (player instanceof ServerPlayer serverPlayer) {
                    PacketDistributor.sendToPlayer(
                        serverPlayer,
                        new PaperOpenPayload(this.getId(), paper.getPaper().ordinal())
                    );
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public InteractionResult interactAt(Player player, Vec3 hitVec, InteractionHand hand) {
        if (!this.level().isClientSide && !this.fightStarted) {
            PaperEntity paper = this.findPaper();
            if (paper != null && player.distanceToSqr(paper) < 4.0D) {
                if (player instanceof ServerPlayer serverPlayer) {
                    PacketDistributor.sendToPlayer(
                        serverPlayer,
                        new PaperOpenPayload(this.getId(), paper.getPaper().ordinal())
                    );
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.interactAt(player, hitVec, hand);
    }

    @Nullable
    private PaperEntity findPaper() {
        return this.level().getEntitiesOfClass(
            PaperEntity.class,
            this.getBoundingBox().inflate(4.0D),
            paper -> paper.getOwnerMob() == this
        ).stream().findFirst().orElse(null);
    }

    public void startFight(Player attacker) {
        if (this.fightStarted) {
            return;
        }
        this.fightStarted = true;
        if (attacker != null) {
            this.setTarget(attacker);
        }
        this.discardPapers();
    }

    public void leave() {
        this.discardPapers();
        this.discard();
    }

    private void discardPapers() {
        this.level().getEntitiesOfClass(PaperEntity.class, this.getBoundingBox().inflate(16.0D), paper -> paper.getOwnerMob() == this)
            .forEach(PaperEntity::discard);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            this.maybeSpawnPaper();
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            if (attackCooldownTicks > 0) attackCooldownTicks--;
            if (sprintResetTicks > 0) sprintResetTicks--;
            if (jumpCritCooldown > 0) jumpCritCooldown--;
            if (strafeSwitchTicks > 0) {
                strafeSwitchTicks--;
            } else {
                strafeDir = this.random.nextBoolean() ? 1 : -1;
                setStrafeDir(strafeDir);
                strafeSwitchTicks = 18 + this.random.nextInt(24);
            }

            LivingEntity target = this.getTarget();
            if (target == null || !target.isAlive()) {
                this.setSprinting(false);
                setBlocking(false);
                setHeavyWindup(0);
                setStrafeDir(0);
            }
        }
    }

    /**
     * Executes a player-style melee attack with optional falling critical hit, W-tap sprint reset,
     * and shield-disable handling against blocking players.
     */
    protected boolean performPlayerAttack(
        LivingEntity target,
        float baseDamage,
        int cooldownTicks,
        boolean allowCrit,
        boolean disablesShield
    ) {
        if (!target.isAlive() || this.distanceToSqr(target) > 10.25D) {
            return false;
        }

        boolean isCrit = allowCrit && !this.onGround() && this.getDeltaMovement().y < -0.05D && !this.isInWater();
        float finalDamage = isCrit ? baseDamage * 1.5F : baseDamage;

        if (disablesShield && target instanceof Player player && player.isBlocking()) {
            player.getCooldowns().addCooldown(Items.SHIELD, 100);
            player.stopUsingItem();
            this.level().broadcastEntityEvent(player, (byte) 30);
            this.playSound(SoundEvents.SHIELD_BREAK, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        }

        DamageSource source = this.damageSources().mobAttack(this);
        boolean hurt = target.hurt(source, finalDamage);

        this.swing(InteractionHand.MAIN_HAND, true);
        this.attackCooldownTicks = cooldownTicks;

        if (hurt) {
            double kbStrength = this.isSprinting() ? 0.65D : 0.40D;
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            double horizLen = Math.hypot(dx, dz);
            if (horizLen > 1.0E-4D) {
                target.knockback(kbStrength, -dx / horizLen, -dz / horizLen);
            }

            // W-tap / sprint reset right after landing a hit
            this.setSprinting(false);
            this.sprintResetTicks = 4;

            if (isCrit && this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                    ParticleTypes.CRIT,
                    target.getX(),
                    target.getY(0.65D),
                    target.getZ(),
                    10,
                    0.25D,
                    0.25D,
                    0.25D,
                    0.15D
                );
                this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
            } else if (this.isSprinting()) {
                this.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.9F, 1.0F);
            }
        }

        return hurt;
    }

    /**
     * Moves toward or around the target using realistic player strafing, spacing, sprint toggling,
     * and occasional jump-crits.
     */
    protected void moveWithStrafe(
        LivingEntity target,
        double speed,
        float preferredDist,
        boolean aggressive,
        boolean defensive
    ) {
        this.getLookControl().setLookAt(target, 35.0F, 35.0F);
        double dist = this.distanceTo(target);
        boolean hasLineOfSight = this.hasLineOfSight(target);

        boolean shouldSprint = sprintResetTicks <= 0 && !isUsingConsumable() && !isBlocking()
            && hasLineOfSight && dist > preferredDist - 0.3F;
        this.setSprinting(shouldSprint);

        if (dist > preferredDist + 2.2F || !hasLineOfSight) {
            this.getNavigation().moveTo(target, speed * (aggressive ? 1.15D : 1.0D));
            setStrafeDir(0);
            return;
        }

        this.getNavigation().stop();

        float forward = 0.0F;
        if (defensive && dist < preferredDist + 0.5F) {
            forward = -0.65F;
        } else if (dist > preferredDist + 0.35F) {
            forward = aggressive ? 1.0F : 0.85F;
        } else if (dist < preferredDist - 0.75F) {
            forward = -0.55F;
        } else if (aggressive) {
            forward = 0.45F;
        }

        float strafeSpeed = (float) (speed * (defensive ? 0.75D : 0.95D));
        float strafe = strafeDir * (aggressive ? 0.85F : 0.70F);
        setStrafeDir(strafeDir);

        this.getMoveControl().strafe(forward * (float) speed, strafe * strafeSpeed);

        // Face target body orientation smoothly while strafing
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        this.setYRot(Mth.rotLerp(0.35F, this.getYRot(), targetYaw));
        this.yBodyRot = this.getYRot();

        // Occasional jump-crit when pushing in
        if (aggressive && this.onGround() && jumpCritCooldown <= 0 && dist > 2.2F && dist < 4.5F && this.random.nextInt(14) == 0) {
            this.jumpFromGround();
            Vec3 push = new Vec3(dx, 0.0D, dz).normalize().scale(0.12D);
            this.setDeltaMovement(this.getDeltaMovement().add(push.x, 0.0D, push.z));
            jumpCritCooldown = 28;
        }
    }

    public boolean isBlocking() {
        return this.entityData.get(DATA_BLOCKING);
    }

    public void setBlocking(boolean blocking) {
        this.entityData.set(DATA_BLOCKING, blocking);
    }

    public boolean isUsingConsumable() {
        return this.entityData.get(DATA_USING_CONSUMABLE);
    }

    public void setUsingConsumable(boolean using) {
        this.entityData.set(DATA_USING_CONSUMABLE, using);
    }

    public int getHeavyWindup() {
        return this.entityData.get(DATA_HEAVY_WINDUP);
    }

    public void setHeavyWindup(int ticks) {
        this.entityData.set(DATA_HEAVY_WINDUP, Math.max(0, ticks));
    }

    public int getStrafeDir() {
        return this.entityData.get(DATA_STRAFE_DIR);
    }

    public void setStrafeDir(int dir) {
        this.entityData.set(DATA_STRAFE_DIR, Mth.clamp(dir, -1, 1));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.fightStarted && source.getEntity() instanceof Player player) {
            this.startFight(player);
        }
        return super.hurt(source, amount);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PvpBlocking", isBlocking());
        tag.putBoolean("PvpFightStarted", fightStarted);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("PvpBlocking")) {
            setBlocking(tag.getBoolean("PvpBlocking"));
        }
        fightStarted = tag.getBoolean("PvpFightStarted");
        // Re-ensure invisible armor guarantee on chunk reload
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!this.getItemBySlot(slot).isEmpty()) {
                this.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
    }
}
