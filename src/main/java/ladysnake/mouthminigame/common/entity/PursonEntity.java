package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.common.castle.CastleSecurity;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.item.PursonsShieldItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Purson: ruthless capitalist aristocrat demon. Sits arrogantly on his throne, sends maids and
 * guards against un-cleared visitors, and wields an unbeatable sword-and-shield combat style.
 */
public final class PursonEntity extends DialogueNpc {
    private static final String THRONE_SEATED_TAG = "PursonThroneSeated";
    private static final String THRONE_X_TAG = "PursonThroneX";
    private static final String THRONE_Y_TAG = "PursonThroneY";
    private static final String THRONE_Z_TAG = "PursonThroneZ";
    private static final String THRONE_YAW_TAG = "PursonThroneYaw";

    private BlockPos thronePosition;
    private float throneYaw;
    private boolean throneSeated;
    private int outOfCombatTicks;
    private int returnHomeTicks;
    private int nextSecurityScan;

    private int attackCooldownTicks;
    private int shieldDisabledTicks;
    private int shieldHoldTicks;
    private int riposteTicks;
    private int comboHits;
    private int lungeCooldown;
    private int sprintResetTicks;
    private int jumpCritCooldown;
    private int strafeSwitchTicks;
    private int strafeDir = 1;
    private int bailoutCooldown;
    private boolean pursonGearInitialized;

    public PursonEntity(EntityType<? extends PursonEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide()) {
            ensurePursonEquipment();
        }
    }

    public static AttributeSupplier.Builder createPursonAttributes() {
        return createCombatAttributes()
            .add(Attributes.MAX_HEALTH, 1000.0D)
            .add(Attributes.ARMOR, 24.0D)
            .add(Attributes.ARMOR_TOUGHNESS, 16.0D)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.85D)
            .add(Attributes.ATTACK_DAMAGE, 22.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.34D)
            .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LaborRestGoal());
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F) {
            @Override
            public boolean canUse() {
                return !throneSeated && getTarget() == null && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !throneSeated && getTarget() == null && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !throneSeated && getTarget() == null && super.canUse();
            }
        });

        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
            this, Player.class, 10, true, false,
            entity -> entity instanceof Player player
                && !player.isCreative()
                && !player.isSpectator()
                && (CastleSecurity.canSeeArmedIntruder(this, player, 28.0D)
                    || DialogueNetworking.hasRecentInjury(this, player))
        ));
    }

    private void ensurePursonEquipment() {
        if (pursonGearInitialized) return;
        pursonGearInitialized = true;
        if (getMainHandItem().isEmpty()) {
            equipIssuedWeapon(EquipmentSlot.MAINHAND, MouthItems.PURSONS_SWORD.get());
        }
        if (getOffhandItem().isEmpty()) {
            equipIssuedWeapon(EquipmentSlot.OFFHAND, MouthItems.PURSONS_SHIELD.get());
        }
    }

    private void equipIssuedWeapon(EquipmentSlot slot, net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(net.minecraft.core.component.DataComponents.UNBREAKABLE,
            new net.minecraft.world.item.component.Unbreakable(false));
        setItemSlot(slot, stack);
        setDropChance(slot, 0.0F);
    }

    public boolean isThroneSeated() {
        return throneSeated;
    }

    public void setThroneAnchor(BlockPos pos, float yaw, boolean seated) {
        this.thronePosition = pos;
        this.throneYaw = yaw;
        this.throneSeated = seated;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PursonGearInit", pursonGearInitialized);
        tag.putBoolean(THRONE_SEATED_TAG, throneSeated);
        if (thronePosition != null) {
            tag.putInt(THRONE_X_TAG, thronePosition.getX());
            tag.putInt(THRONE_Y_TAG, thronePosition.getY());
            tag.putInt(THRONE_Z_TAG, thronePosition.getZ());
            tag.putFloat(THRONE_YAW_TAG, throneYaw);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        pursonGearInitialized = tag.contains("PursonGearInit")
            ? tag.getBoolean("PursonGearInit")
            : (!getMainHandItem().isEmpty() || !getOffhandItem().isEmpty());
        if (!level().isClientSide()) {
            ensurePursonEquipment();
        }
        if (tag.contains(THRONE_X_TAG)) {
            thronePosition = new BlockPos(tag.getInt(THRONE_X_TAG), tag.getInt(THRONE_Y_TAG), tag.getInt(THRONE_Z_TAG));
            throneYaw = tag.getFloat(THRONE_YAW_TAG);
        }
        throneSeated = tag.contains(THRONE_SEATED_TAG) ? tag.getBoolean(THRONE_SEATED_TAG) : hasThroneDuty();
        setNoAi(false);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;
        ensurePursonEquipment();

        if (hasThroneDuty() && thronePosition == null) {
            thronePosition = blockPosition();
            throneYaw = getYRot();
            throneSeated = true;
        }

        if (attackCooldownTicks > 0) attackCooldownTicks--;
        if (shieldDisabledTicks > 0) shieldDisabledTicks--;
        if (shieldHoldTicks > 0) shieldHoldTicks--;
        if (riposteTicks > 0) riposteTicks--;
        if (lungeCooldown > 0) lungeCooldown--;
        if (sprintResetTicks > 0) sprintResetTicks--;
        if (jumpCritCooldown > 0) jumpCritCooldown--;
        if (bailoutCooldown > 0) bailoutCooldown--;
        if (strafeSwitchTicks > 0) {
            strafeSwitchTicks--;
        } else {
            strafeDir = random.nextBoolean() ? 1 : -1;
            strafeSwitchTicks = 14 + random.nextInt(18);
        }

        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || (target instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            setTarget(null);
            target = null;
        }

        if (target != null) {
            outOfCombatTicks = 0;
            returnHomeTicks = 0;
            if (throneSeated) {
                throneSeated = false;
                setPose(Pose.STANDING);
            }
            if (gesture() == Gesture.ARROGANT_SIT) {
                startGesture(Gesture.IDLE, 0);
            }
            tickCombat(server, target);
            return;
        }

        setSprinting(false);
        if (isUsingItem()) stopUsingItem();
        outOfCombatTicks++;

        if (throneSeated) {
            setPose(Pose.SITTING);
            getNavigation().stop();
            if (!hasPartnerGesture() && gesture() != Gesture.ARROGANT_SIT) {
                startGesture(Gesture.ARROGANT_SIT, 0);
            }
            if (!DialogueNetworking.isSpeaking(this)) {
                setYRot(throneYaw);
                setYBodyRot(throneYaw);
                setYHeadRot(throneYaw);
            }
            if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
                heal(5.0F);
            }
        } else if (thronePosition != null && outOfCombatTicks >= 80) {
            Vec3 seat = Vec3.atBottomCenterOf(thronePosition);
            if (distanceToSqr(seat) <= 2.25D || ++returnHomeTicks >= 240) {
                getNavigation().stop();
                setPos(seat.x, seat.y, seat.z);
                setYRot(throneYaw);
                setYBodyRot(throneYaw);
                setYHeadRot(throneYaw);
                throneSeated = true;
                returnHomeTicks = 0;
                setPose(Pose.SITTING);
                startGesture(Gesture.ARROGANT_SIT, 0);
            } else if (returnHomeTicks % 15 == 1) {
                getNavigation().moveTo(seat.x, seat.y, seat.z, 1.05D);
            }
        }

        if (tickCount >= nextSecurityScan) {
            nextSecurityScan = tickCount + 10;
            scanVisitors(server);
        }
    }

    private void scanVisitors(ServerLevel server) {
        for (ServerPlayer player : server.getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
            && !CastleSecurity.isHidden(p) && distanceToSqr(p) <= 14.0D * 14.0D)) {
            if (DialogueNetworking.isSpeakingTo(this, player)) continue;
            if (CastleSecurity.isClearedWithPurson(player, this)) continue;

            // Summon Purson's maids to mug the trespasser and alert guards.
            for (DialogueNpc maid : server.getEntitiesOfClass(
                DialogueNpc.class,
                getBoundingBox().inflate(36.0D),
                npc -> npc.isAlive() && npc.isPursonMaid()
            )) {
                maid.assignMugTarget(player, this);
            }
            CastleSecurity.alertPursonGuards(this, player);
        }
    }

    private void tickCombat(ServerLevel server, LivingEntity target) {
        if (tickCount % 10 == 0 && getHealth() < getMaxHealth()) {
            heal(2.0F);
        }

        double dist = distanceTo(target);
        boolean hasLos = hasLineOfSight(target);
        boolean canBlock = shieldDisabledTicks <= 0 && getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem;

        // Keep shield raised defensively when not lunging or swinging.
        boolean shouldRaiseShield = canBlock && (shieldHoldTicks > 0
            || (dist > 3.6D && dist < 14.0D && attackCooldownTicks > 3)
            || (dist <= 3.6D && attackCooldownTicks > 4 && riposteTicks <= 0));

        if (shouldRaiseShield) {
            if (!isUsingItem()) startUsingItem(InteractionHand.OFF_HAND);
        } else if (isUsingItem()) {
            stopUsingItem();
        }

        // Gap-closing dash lunge.
        if (dist > 4.2D && dist <= 13.5D && hasLos && lungeCooldown <= 0 && onGround()) {
            if (isUsingItem()) stopUsingItem();
            Vec3 dir = target.position().subtract(position()).multiply(1.0D, 0.0D, 1.0D);
            if (dir.lengthSqr() > 1.0E-4D) {
                dir = dir.normalize();
                setDeltaMovement(dir.x * 0.92D, 0.28D, dir.z * 0.92D);
                lungeCooldown = 48;
                server.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 1.0F, 0.72F);
                server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3D, getZ(),
                    8, 0.25D, 0.1D, 0.25D, 0.05D);
            }
        }

        moveCombatStrafe(target, dist, hasLos);

        if (attackCooldownTicks <= 0 && dist <= 3.65D && hasLos) {
            if (isUsingItem()) stopUsingItem();
            performPursonAttack(server, target);
        }
    }

    private void moveCombatStrafe(LivingEntity target, double dist, boolean hasLos) {
        getLookControl().setLookAt(target, 45.0F, 45.0F);
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        setYRot(Mth.rotLerp(0.45F, getYRot(), targetYaw));
        yBodyRot = getYRot();
        yHeadRot = getYRot();

        double speed = 0.34D;
        boolean shouldSprint = sprintResetTicks <= 0 && !isUsingItem() && hasLos && dist > 2.4D;
        setSprinting(shouldSprint);

        if (dist > 4.4D || !hasLos) {
            getNavigation().moveTo(target, 1.25D);
            return;
        }
        getNavigation().stop();

        float forward = 0.0F;
        if (dist > 2.8D) forward = 0.95F;
        else if (dist < 1.8D) forward = -0.45F;
        else forward = 0.35F;

        float strafe = strafeDir * 0.85F;
        getMoveControl().strafe(forward * (float) speed, strafe * (float) speed);

        if (onGround() && jumpCritCooldown <= 0 && dist > 2.0D && dist < 4.0D && random.nextInt(10) == 0) {
            jumpFromGround();
            Vec3 push = new Vec3(dx, 0.0D, dz).normalize().scale(0.14D);
            setDeltaMovement(getDeltaMovement().add(push.x, 0.0D, push.z));
            jumpCritCooldown = 22;
        }
    }

    private void performPursonAttack(ServerLevel server, LivingEntity target) {
        comboHits = (comboHits + 1) % 3;
        boolean finisher = comboHits == 0 || riposteTicks > 0;
        boolean isCrit = !onGround() && getDeltaMovement().y < -0.05D && !isInWater();

        float baseDamage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (finisher) baseDamage += 6.0F;
        if (isCrit) baseDamage *= 1.35F;

        if (finisher && target instanceof Player player && player.isBlocking()) {
            player.disableShield();
            server.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BREAK,
                SoundSource.HOSTILE, 1.0F, 0.85F);
        }

        swing(InteractionHand.MAIN_HAND, true);
        startGesture(Gesture.STRIKE, 10);
        attackCooldownTicks = finisher ? 13 : 9;
        riposteTicks = 0;

        boolean hurt = target.hurt(damageSources().mobAttack(this), baseDamage);
        if (hurt) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            double len = Math.hypot(dx, dz);
            if (len > 1.0E-4D) {
                target.knockback(finisher ? 0.85D : 0.45D, -dx / len, -dz / len);
            }
            setSprinting(false);
            sprintResetTicks = 3;
            server.sendParticles(ParticleTypes.SWEEP_ATTACK,
                target.getX(), target.getY(0.65D), target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            if (finisher || isCrit) {
                server.sendParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY(0.65D), target.getZ(), 12, 0.25D, 0.25D, 0.25D, 0.15D);
                server.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.HOSTILE, 1.0F, 0.9F);
            }
            if (shieldDisabledTicks <= 0 && random.nextInt(3) == 0) {
                shieldHoldTicks = 10 + random.nextInt(8);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_FIRE)
            || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL)
            || source.is(DamageTypes.CRAMMING) || source.is(DamageTypeTags.IS_FREEZING)) {
            return false;
        }

        if (!level().isClientSide() && source.getEntity() instanceof LivingEntity attacker && attacker != this) {
            throneSeated = false;
            setPose(Pose.STANDING);
            if (getTarget() == null || getTarget() != attacker) {
                setTarget(attacker);
            }
        }

        // A formed uprising can attack from enough directions to overwhelm the shield.
        if (!level().isClientSide() && ladysnake.mouthminigame.common.castle.PursonUprising.isCoordinatedStrike(this, source.getEntity())) {
            stopUsingItem();
            shieldDisabledTicks = Math.max(shieldDisabledTicks, 12);
            return super.hurt(source, getMaxHealth() * 0.09F);
        }

        if (!level().isClientSide() && isUsingItem() && getUseItem().getItem() instanceof net.minecraft.world.item.ShieldItem
            && shieldDisabledTicks <= 0 && !source.is(DamageTypeTags.BYPASSES_SHIELD)) {
            boolean frontal = true;
            Vec3 sourcePos = source.getSourcePosition();
            if (sourcePos != null) {
                Vec3 viewVec = getViewVector(1.0F);
                Vec3 toSource = sourcePos.subtract(position());
                toSource = new Vec3(toSource.x, 0.0D, toSource.z);
                if (toSource.lengthSqr() > 1.0E-5D) {
                    Vec3 lookHoriz = new Vec3(viewVec.x, 0.0D, viewVec.z);
                    if (lookHoriz.lengthSqr() > 1.0E-5D) {
                        frontal = toSource.normalize().dot(lookHoriz.normalize()) > -0.15D;
                    }
                }
            }
            if (frontal) {
                playSound(SoundEvents.SHIELD_BLOCK, 1.1F, 0.85F + random.nextFloat() * 0.2F);
                if (level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.ENCHANTED_HIT,
                        getX(), getEyeY() - 0.3D, getZ(), 10, 0.3D, 0.3D, 0.3D, 0.1D);
                }
                if (source.getEntity() instanceof LivingEntity attacker) {
                    attacker.knockback(0.85D, getX() - attacker.getX(), getZ() - attacker.getZ());
                    attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0));
                    if (attacker.getMainHandItem().getItem() instanceof AxeItem) {
                        shieldDisabledTicks = 25;
                        stopUsingItem();
                        playSound(SoundEvents.SHIELD_BREAK, 1.0F, 0.9F);
                    }
                }
                riposteTicks = 16;
                shieldHoldTicks = 0;
                return false;
            }
        }

        float capped = Math.min(amount, 25.0F);
        float floor = getMaxHealth() * 0.25F;
        if (!level().isClientSide() && getHealth() - capped < floor
            && !ladysnake.mouthminigame.common.castle.PursonUprising.canFinish(this, source.getEntity())) {
            setHealth(getMaxHealth() * 0.65F);
            shieldHoldTicks = 24;
            if (level() instanceof ServerLevel server) {
                server.playSound(null, blockPosition(), SoundEvents.TOTEM_USE, SoundSource.HOSTILE, 0.9F, 0.8F);
                server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                    getX(), getY() + 1.0D, getZ(), 28, 0.6D, 0.8D, 0.6D, 0.2D);
                for (LivingEntity nearby : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6.0D))) {
                    if (nearby != this) {
                        nearby.knockback(1.3D, getX() - nearby.getX(), getZ() - nearby.getZ());
                    }
                }
                if (bailoutCooldown <= 0) {
                    bailoutCooldown = 100;
                    for (ServerPlayer player : server.getPlayers(p -> distanceToSqr(p) <= 24.0D * 24.0D)) {
                        player.displayClientMessage(
                            Component.translatable("dialogue.kingsrequiem.purson.bailout"), true);
                    }
                }
            }
            return false;
        }

        return super.hurt(source, capped);
    }

    public void onPlayerCleared(ServerPlayer player) {
        if (!(level() instanceof ServerLevel server)) return;
        if (getTarget() == player) setTarget(null);
        for (DialogueNpc staff : server.getEntitiesOfClass(DialogueNpc.class, getBoundingBox().inflate(48.0D))) {
            if (staff.getTarget() == player && !CastleSecurity.isArmed(player)) {
                staff.setTarget(null);
            }
            staff.releaseMugTarget(player);
        }
        player.displayClientMessage(Component.translatable("dialogue.kingsrequiem.purson.cleared"), true);
    }
}
