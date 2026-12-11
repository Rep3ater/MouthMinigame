package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import ladysnake.mouthminigame.common.compat.PixelGoreCompat;
import ladysnake.mouthminigame.common.network.MaidCleanupNetworking;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import java.util.EnumSet;
import org.joml.Vector3f;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class DialogueNpc extends PathfinderMob {
    private static final EntityDataAccessor<Integer> GESTURE =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GESTURE_START =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> SKIN =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.STRING);
    private static final String NEXT_OFFER = "kingsrequiem_next_toast";
    private static final String DRUNK_UNTIL = "kingsrequiem_drunk_until";
    private static final long SHOT_DURATION = 1800;
    private int gestureTicks;
    private int nextDrink = 600;
    private static final String HOME_X = "kingsrequiem_home_x";
    private static final String HOME_Y = "kingsrequiem_home_y";
    private static final String HOME_Z = "kingsrequiem_home_z";
    private static final String HOME_YAW = "kingsrequiem_home_yaw";
    private static final int GUARD_RADIUS = 12;
    private String duty = "";
    private ItemStack workItem = ItemStack.EMPTY;
    private ItemStack previousItem = ItemStack.EMPTY;
    private int nextCastleScan;
    private boolean castlePursuit;

    public enum Gesture { IDLE, NOD, POINT, TRUMPET, DRINK, SWEEP, LAUNDRY, GUARD, STRIKE, SERVE, TREMBLE, SPEAR_WALK, SPEAR_STAB, DRAG, SLEEP, INVENTORY, TEND }
    public static final int SERVE_TICKS = 64;

    public DialogueNpc(EntityType<? extends DialogueNpc> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setDropChance(EquipmentSlot.MAINHAND, 0);
        setDropChance(EquipmentSlot.OFFHAND, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GESTURE, Gesture.IDLE.ordinal());
        builder.define(GESTURE_START, 0);
        builder.define(SKIN, "");
    }

    public Gesture gesture() {
        return Gesture.values()[entityData.get(GESTURE)];
    }

    public int gestureAge() {
        return Math.max(0, (int) level().getGameTime() - entityData.get(GESTURE_START));
    }

    /** Sets a custom texture for this NPC. The texture path is synchronized to tracking clients. */
    public void setSkin(ResourceLocation texture) {
        entityData.set(SKIN, texture.toString());
    }

    /** Returns the custom texture, or null when this NPC should use its renderer default. */
    public ResourceLocation getCustomSkin() {
        String value = entityData.get(SKIN);
        return value.isEmpty() ? null : ResourceLocation.tryParse(value);
    }

    public void clearSkin() {
        entityData.set(SKIN, "");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        String skin = entityData.get(SKIN);
        if (!skin.isEmpty()) tag.putString("NpcSkin", skin);
        if (!duty.isEmpty()) tag.putString("NpcDuty", duty);
        if (!workItem.isEmpty() && getMainHandItem() == workItem) {
            ListTag hands = tag.getList("HandItems", Tag.TAG_COMPOUND);
            if (!hands.isEmpty()) hands.set(0, previousItem.saveOptional(registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("NpcSkin")) entityData.set(SKIN, tag.getString("NpcSkin"));
        duty = tag.getString("NpcDuty");
        if (duty.equals("throne") && !(this instanceof AsmodayEntity)) {
            setNoAi(true);
            setPose(Pose.SITTING);
        }
    }

    public boolean isVeryDrunk() {
        return getPersistentData().getLong(DRUNK_UNTIL) - level().getGameTime() >= SHOT_DURATION * 2;
    }

    public boolean offerShots(ServerPlayer player) {
        long time = level().getGameTime();
        if (getType() != MouthEntities.BELETH.get()
            || time < getPersistentData().getLong(NEXT_OFFER)) return false;
        getPersistentData().putLong(NEXT_OFFER, time + 20 * 60 * 5);
        var gift = new ItemStack(MouthBlocks.VODKA_SHOT_ITEM.get(), 2);
        if (!player.getInventory().add(gift)) player.drop(gift, false);
        startGesture(Gesture.TRUMPET, 24);
        return true;
    }

    public void react(Tone tone) {
        if (gesture() == Gesture.TRUMPET || gesture() == Gesture.DRINK || getTarget() != null) return;
        startGesture(tone == Tone.HOSTILE ? Gesture.POINT : Gesture.NOD, 18);
    }

    public void startGesture(Gesture gesture, int ticks) {
        entityData.set(GESTURE_START, (int) level().getGameTime());
        entityData.set(GESTURE, gesture.ordinal());
        gestureTicks = ticks;
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide() && isMaid()) {
            var movement = getAttribute(Attributes.MOVEMENT_SPEED);
            if (movement != null && Math.abs(movement.getBaseValue() - 0.10D) > 1.0E-6D) {
                movement.setBaseValue(0.10D);
            }
        }
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;
        rememberHome();
        if (isKnight()) {
            if (getMainHandItem().isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            if (tickCount >= nextCastleScan) {
                nextCastleScan = tickCount + 5;
                Player intruder = CastleSecurity.findVisibleIntruder(this, 18.0D);
                if (intruder != null && intruder != getTarget() && shouldIntercept(intruder)) {
                    CastleSecurity.alertNearbyGuards(this, intruder);
                }
            }
            if (getTarget() != null && !shouldIntercept(getTarget())) {
                setTarget(null);
                castlePursuit = false;
                restrictTo(homePosition(), GUARD_RADIUS);
            } else if (getTarget() == null && castlePursuit) {
                castlePursuit = false;
                restrictTo(homePosition(), GUARD_RADIUS);
            }
            boolean holdingPost = !DialogueNetworking.isSpeaking(this) && !getNavigation().isInProgress()
                && isAtPost();
            boolean guarding = getTarget() != null || holdingPost;
            if (gesture() == Gesture.IDLE && guarding) startGesture(Gesture.GUARD, 0);
            if (gesture() == Gesture.GUARD && !guarding) startGesture(Gesture.IDLE, 0);
        }
        if (getType() == MouthEntities.BELETH.get()) {
            if (getMainHandItem().isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(MouthItems.TRUMPET.get()));
            if (--nextDrink <= 0 && gesture() == Gesture.IDLE
                && server.hasNearbyAlivePlayer(getX(), getY(), getZ(), 12)) {
                nextDrink = 800 + getRandom().nextInt(800);
                startGesture(Gesture.TRUMPET, 24);
            }
        }
        if (gestureTicks <= 0) {
            if (getOffhandItem().is(MouthItems.VODKA_SHOT_IN_HAND.get())) {
                setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
            return;
        }
        if (--gestureTicks != 0) return;
        switch (gesture()) {
            case TRUMPET -> {
                server.playSound(null, blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(),
                    SoundSource.NEUTRAL, 0.65F, 1.26F);
                server.sendParticles(ParticleTypes.NOTE, getX(), getEyeY() + 0.2, getZ(), 3, 0.3, 0.16, 0.3, 0);
                setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(MouthItems.VODKA_SHOT_IN_HAND.get()));
                startGesture(Gesture.DRINK, 24);
            }
            case DRINK -> {
                long now = server.getGameTime();
                long remaining = Math.max(0, getPersistentData().getLong(DRUNK_UNTIL) - now);
                getPersistentData().putLong(DRUNK_UNTIL, now + Math.min(SHOT_DURATION * 4, remaining + SHOT_DURATION));
                server.playSound(null, blockPosition(), MouthSoundEvents.VODKA_SHOT_GULP.get(),
                    SoundSource.NEUTRAL, 0.7F, 1.15F);
                setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                startGesture(Gesture.IDLE, 0);
            }
            default -> startGesture(Gesture.IDLE, 0);
        }
    }

    private void rememberHome() {
        if (!isMaid() && !isKnight()) return;
        if (getPersistentData().contains(HOME_X, Tag.TAG_INT) && hasRestriction()) return;
        BlockPos home = homePosition();
        getPersistentData().putInt(HOME_X, home.getX());
        getPersistentData().putInt(HOME_Y, home.getY());
        getPersistentData().putInt(HOME_Z, home.getZ());
        if (!getPersistentData().contains(HOME_YAW)) getPersistentData().putFloat(HOME_YAW, getYRot());
        restrictTo(home, isKnight() ? (castlePursuit ? 96 : GUARD_RADIUS) : 10);
    }

    private boolean isMaid() {
        return getType() == MouthEntities.MAID.get();
    }

    private boolean isKnight() {
        return getType() == MouthEntities.KNIGHT.get();
    }

    private boolean shouldIntercept(LivingEntity enemy) {
        if (!enemy.isAlive()) return false;
        if (enemy instanceof Player player) {
            if (!isKnight() || CastleSecurity.isHidden(player)
                || CastleSecurity.isTrustedByAsmoday(player)) return false;
            if (CastleSecurity.isNearAsmoday(player, 12.0D)) return true;
            return homePosition().closerToCenterThan(enemy.position(), 96.0D)
                && (CastleSecurity.isNight(level()) || CastleSecurity.isArmed(player));
        }
        return !(enemy instanceof Creeper)
            && homePosition().closerToCenterThan(enemy.position(), GUARD_RADIUS);
    }

    /** Called by a maid or a fellow guard after a confirmed night-time sighting. */
    void receiveCastleAlarm(Player intruder) {
        if (!isKnight() || !shouldIntercept(intruder)) return;
        castlePursuit = true;
        restrictTo(homePosition(), 96);
        setTarget(intruder);
        if (gesture() == Gesture.IDLE) startGesture(Gesture.GUARD, 0);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (isKnight()) startGesture(Gesture.STRIKE, 10);
        else if (this instanceof AsmodayEntity) startGesture(Gesture.SPEAR_STAB, 24);
        return super.doHurtTarget(target);
    }

    private BlockPos homePosition() {
        var data = getPersistentData();
        return data.contains(HOME_X)
            ? new BlockPos(data.getInt(HOME_X), data.getInt(HOME_Y), data.getInt(HOME_Z))
            : blockPosition();
    }

    private boolean isAtPost() {
        return distanceToSqr(Vec3.atBottomCenterOf(homePosition())) <= 1.0D;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));

        // Any castle NPC who actually sees a drawn weapon joins the defence.
        targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(
            this, Player.class, 10, true, true,
            entity -> entity instanceof Player player
                && CastleSecurity.canSeeArmedIntruder(this, player, 32.0D)
        ));
        if (!isKnight()) {
            goalSelector.addGoal(1, new MeleeAttackGoal(
                this, this instanceof AsmodayEntity ? 1.25D : 1.05D, false
            ));
        }

        if (isKnight()) {
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, true, this::shouldIntercept));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, false) {
                @Override
                public void tick() {
                    super.tick();
                    LivingEntity target = getTarget();
                    if (target instanceof Player player && CastleSecurity.isNight(level())
                        && distanceToSqr(player) <= 9.0D) {
                        // Keep the guard's existing heading at point-blank range. The attack
                        // still runs, but the head does not visibly snap toward the intruder.
                        Vec3 facing = getViewVector(1.0F);
                        Vec3 lookAhead = getEyePosition().add(facing.scale(4.0D));
                        getLookControl().setLookAt(
                            lookAhead.x, lookAhead.y, lookAhead.z, 30.0F, 30.0F
                        );
                    }
                }
            });
            goalSelector.addGoal(3, new ReturnHomeGoal(this, false));
        } else if (isMaid()) {
            goalSelector.addGoal(1, new MaidAlarmGoal(this));
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Monster.class, 6, 1.0D, 1.0D));
            goalSelector.addGoal(3, new MaidCorpseCleanupGoal(this));
            goalSelector.addGoal(4, new ReturnHomeGoal(this, true));
            goalSelector.addGoal(5, new MaidBrushGoal(this));
            goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0D, 100) {
                @Override public boolean canUse() {
                    return level().isDay() && !duty.equals("bar") && !DialogueNetworking.isSpeaking(DialogueNpc.this) && super.canUse();
                }
                @Override public boolean canContinueToUse() {
                    return level().isDay() && !DialogueNetworking.isSpeaking(DialogueNpc.this) && super.canContinueToUse();
                }
            });
        }

        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8) {
            private boolean closeNightPlayer() {
                return CastleSecurity.isNight(level())
                    && !level().getEntitiesOfClass(
                        Player.class, getBoundingBox().inflate(3.0D),
                        player -> player.isAlive() && !player.isSpectator()
                    ).isEmpty();
            }

            @Override
            public boolean canUse() {
                return !closeNightPlayer() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !closeNightPlayer() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /**
     * A maid does not fight intruders. She walks at her ordinary 0.10 movement speed to the
     * nearest guard post, then raises the castle alarm. The guards handle pursuit and combat.
     */
    private static final class MaidAlarmGoal extends Goal {
        private final DialogueNpc maid;
        private final int scanInterval = 10;
        private int nextScan;
        private int nextAlarm;
        private int ticks;
        private Player intruder;
        private DialogueNpc guard;
        private boolean alerted;

        private MaidAlarmGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!maid.isMaid()
                || DialogueNetworking.isSpeaking(maid) || maid.tickCount < nextScan
                || maid.tickCount < nextAlarm) {
                return false;
            }
            nextScan = maid.tickCount + scanInterval;
            intruder = CastleSecurity.findVisibleIntruder(maid, 14.0D);
            if (intruder == null || !(maid.level() instanceof ServerLevel server)) return false;

            guard = server.getEntitiesOfClass(
                DialogueNpc.class, maid.getBoundingBox().inflate(40.0D),
                candidate -> candidate.isAlive() && candidate.getType() == MouthEntities.KNIGHT.get()
            ).stream().min(java.util.Comparator.comparingDouble(maid::distanceToSqr)).orElse(null);
            if (guard == null) return false;
            ticks = 0;
            alerted = false;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !alerted && intruder != null && intruder.isAlive()
                && !CastleSecurity.isHidden(intruder)
                && !CastleSecurity.isTrustedByAsmoday(intruder)
                && (CastleSecurity.isNight(maid.level())
                    || CastleSecurity.isArmed(intruder)
                    || CastleSecurity.isNearAsmoday(intruder, 12.0D))
                && guard != null && guard.isAlive() && maid.isAlive()
                && ticks < 240;
        }

        @Override
        public void start() {
            maid.setTarget(null);
            nextAlarm = maid.tickCount + 200;
            maid.restrictTo(maid.homePosition(), 48);
            maid.getNavigation().moveTo(guard, 1.0D);
            maid.startGesture(Gesture.POINT, 12);
        }

        @Override
        public void tick() {
            ticks++;
            if (intruder == null || guard == null) return;
            maid.getLookControl().setLookAt(guard, 30.0F, 30.0F);
            if (maid.distanceToSqr(guard) <= 4.0D) {
                CastleSecurity.alertNearbyGuards(maid, intruder);
                alerted = true;
                maid.getNavigation().stop();
                return;
            }
            if (maid.getNavigation().isDone() || ticks % 20 == 0) {
                maid.getNavigation().moveTo(guard, 1.0D);
            }
        }

        @Override
        public void stop() {
            maid.getNavigation().stop();
            maid.restrictTo(maid.homePosition(), 10);
            if (maid.gesture() == Gesture.POINT) maid.startGesture(Gesture.IDLE, 0);
            intruder = null;
            guard = null;
            alerted = false;
            ticks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    private static final class ReturnHomeGoal extends Goal {
        private final DialogueNpc npc;
        private final boolean onlyAtNight;

        private ReturnHomeGoal(DialogueNpc npc, boolean onlyAtNight) {
            this.npc = npc;
            this.onlyAtNight = onlyAtNight;
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private boolean shouldReturn() {
            if (!npc.getPersistentData().contains(HOME_X)) return false;
            if (DialogueNetworking.isSpeaking(npc)) return false;
            if (onlyAtNight && npc.level().isDay() && !npc.duty.equals("bar")) return false;
            if (!onlyAtNight && npc.getTarget() != null && npc.getTarget().isAlive()) return false;
            return !npc.isAtPost();
        }

        @Override
        public boolean canUse() {
            return shouldReturn();
        }

        @Override
        public boolean canContinueToUse() {
            return shouldReturn() && !npc.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos home = npc.homePosition();
            npc.getNavigation().moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 1.0D);
        }

        @Override
        public void tick() {
            if (npc.getNavigation().isDone()) {
                BlockPos home = npc.homePosition();
                npc.getNavigation().moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 1.0D);
            }
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
            if (!onlyAtNight && !shouldReturn() && npc.getTarget() == null && !DialogueNetworking.isSpeaking(npc)) {
                npc.setYRot(npc.getPersistentData().getFloat(HOME_YAW));
                npc.setYBodyRot(npc.getYRot());
                npc.setYHeadRot(npc.getYRot());
            }
        }
    }

    /**
     * Maid-only cleanup for the throne scene. PixelGore remains optional: when installed, the
     * maid moves the real ragdoll corpse behind nearby cover and removes it once the viewer
     * cannot see it anymore.
     */
    /**
     * Finds any nearby PixelGore remains, walks over, then dissolves the body with a slow
     * brush-and-acid visual. Cleanup pulses also remove ground stains and active blood on nearby
     * players, mobs and NPCs.
     */
    private static final class MaidCorpseCleanupGoal extends Goal {
        private static final int DISSOLVE_TICKS = 64;
        private static final DustParticleOptions ACID_DUST =
            new DustParticleOptions(new Vector3f(0.42F, 0.92F, 0.16F), 1.0F);

        private final DialogueNpc maid;
        private Entity remains;
        private int nextScan;
        private int ticks;
        private int dissolveTicks;
        private boolean dissolving;
        private Vec3 dissolveCenter;
        private double dissolveRadius;

        private MaidCorpseCleanupGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!maid.isMaid() || !(maid.level() instanceof ServerLevel server)
                || DialogueNetworking.isSpeaking(maid)
                || !maid.level().isDay()
                || maid.duty.equals("bar")
                || maid.tickCount < nextScan
                || !PixelGoreCompat.isAvailable()) {
                return false;
            }

            // Re-scan a modest area regularly instead of tying cleanup to a single scripted corpse.
            AABB search = maid.getBoundingBox().inflate(32.0D, 12.0D, 32.0D);
            Entity closest = null;
            double closestDistance = Double.MAX_VALUE;
            for (Entity candidate : server.getEntitiesOfClass(
                Entity.class, search, PixelGoreCompat::isCleanableRemains
            )) {
                double distance = maid.distanceToSqr(candidate);
                if (distance < closestDistance) {
                    closest = candidate;
                    closestDistance = distance;
                }
            }

            nextScan = maid.tickCount + 20;
            if (closest == null) return false;

            remains = closest;
            maid.rememberHome();
            maid.restrictTo(maid.homePosition(), 48);
            ticks = 0;
            dissolveTicks = 0;
            dissolving = false;
            dissolveCenter = null;
            dissolveRadius = 0.0D;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return remains != null
                && PixelGoreCompat.isCleanableRemains(remains)
                && !DialogueNetworking.isSpeaking(maid)
                && maid.level().isDay()
                && maid.isAlive();
        }

        @Override
        public void start() {
            maid.setTarget(null);
            if (remains != null) {
                maid.getLookControl().setLookAt(remains, 30.0F, 30.0F);
                maid.getNavigation().moveTo(remains.getX(), remains.getY(), remains.getZ(), 1.0D);
            }
        }

        private void beginDissolving() {
            if (dissolving) return;
            dissolving = true;
            dissolveTicks = 0;
            maid.getNavigation().stop();
            dissolveCenter = remains.getBoundingBox().getCenter();
            var bodyBounds = remains.getBoundingBox();
            dissolveRadius = Math.max(0.85D, Math.max(
                bodyBounds.getXsize(), Math.max(bodyBounds.getYsize(), bodyBounds.getZsize())
            ) * 1.25D);
            PixelGoreCompat.stopRemainsBleeding(remains);
            PixelGoreCompat.dropLoot(remains);

            maid.previousItem = maid.getMainHandItem().copy();
            maid.workItem = new ItemStack(Items.BRUSH);
            maid.setItemSlot(EquipmentSlot.MAINHAND, maid.workItem);
            maid.setPose(Pose.CROUCHING);
            maid.startGesture(Gesture.SWEEP, DISSOLVE_TICKS);
        }

        @Override
        public void tick() {
            if (remains == null || !PixelGoreCompat.isCleanableRemains(remains)) {
                stop();
                return;
            }
            ticks++;
            if (!dissolving && ticks > 600) {
                // Do not let an unreachable ragdoll keep the maid's movement goal locked forever.
                remains = null;
                nextScan = maid.tickCount + 60;
                maid.getNavigation().stop();
                return;
            }

            Vec3 center = remains.getBoundingBox().getCenter();
            maid.getLookControl().setLookAt(center.x, center.y, center.z, 30.0F, 30.0F);

            if (!dissolving) {
                if (maid.distanceToSqr(center) > 3.5D) {
                    if (maid.getNavigation().isDone() || ticks % 20 == 0) {
                        maid.getNavigation().moveTo(remains.getX(), remains.getY(), remains.getZ(), 1.0D);
                    }
                    return;
                }
                beginDissolving();
                return;
            }

            dissolveTicks++;
            double dissolveProgress = Math.min(1.0D, dissolveTicks / (double) DISSOLVE_TICKS);
            PixelGoreCompat.dissolveRemains(
                remains, dissolveCenter, Math.max(0.1D, dissolveRadius * dissolveProgress)
            );
            if (remains.isRemoved()) {
                remains = null;
                maid.getNavigation().stop();
                nextScan = maid.tickCount + 20;
                return;
            }

            if (dissolveTicks % 8 == 1) {
                double radius = Math.max(3.5D, Math.min(6.0D, remains.getBbWidth() + 2.5D));
                MaidCleanupNetworking.cleanAround(maid, center, radius);
            }

            if (maid.level() instanceof ServerLevel server) {
                var bounds = remains.getBoundingBox();
                if (dissolveTicks % 4 == 0) {
                    server.sendParticles(ACID_DUST,
                        center.x, center.y, center.z,
                        7, bounds.getXsize() * 0.45D, bounds.getYsize() * 0.35D,
                        bounds.getZsize() * 0.45D, 0.015D);
                    server.sendParticles(ParticleTypes.BUBBLE,
                        center.x, bounds.minY + 0.15D, center.z,
                        3, bounds.getXsize() * 0.35D, 0.08D,
                        bounds.getZsize() * 0.35D, 0.025D);
                }

                if (dissolveTicks >= DISSOLVE_TICKS) {
                    server.sendParticles(ParticleTypes.POOF,
                        center.x, center.y, center.z,
                        18, bounds.getXsize() * 0.45D, bounds.getYsize() * 0.35D,
                        bounds.getZsize() * 0.45D, 0.025D);
                    server.sendParticles(ACID_DUST,
                        center.x, center.y, center.z,
                        28, bounds.getXsize() * 0.55D, bounds.getYsize() * 0.45D,
                        bounds.getZsize() * 0.55D, 0.04D);
                    PixelGoreCompat.discardRemains(remains);
                    remains = null;
                    maid.getNavigation().stop();
                    nextScan = maid.tickCount + 20;
                }
            }
        }

        @Override
        public void stop() {
            maid.getNavigation().stop();
            maid.setPose(Pose.STANDING);
            if (maid.isMaid()) maid.restrictTo(maid.homePosition(), 10);

            if (maid.workItem != ItemStack.EMPTY) {
                if (maid.getMainHandItem() == maid.workItem) {
                    maid.setItemSlot(EquipmentSlot.MAINHAND, maid.previousItem);
                }
                maid.workItem = ItemStack.EMPTY;
                maid.previousItem = ItemStack.EMPTY;
            }
            if (maid.gesture() == Gesture.SWEEP) maid.startGesture(Gesture.IDLE, 0);

            remains = null;
            dissolving = false;
            dissolveTicks = 0;
            dissolveCenter = null;
            dissolveRadius = 0.0D;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    private static final class MaidBrushGoal extends Goal {
        private final DialogueNpc maid;
        private BlockPos brushedBlock;
        private int remaining;
        private int particleCooldown;
        private int nextWork;
        private Gesture task;
        private boolean alternate;

        private MaidBrushGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (maid.tickCount < nextWork || !canWork()) return false;
            task = maid.duty.equals("bar") ? Gesture.SERVE : alternate ? Gesture.INVENTORY : switch (maid.duty) {
                case "laundry" -> Gesture.LAUNDRY;
                case "garden" -> Gesture.TEND;
                case "archive" -> Gesture.INVENTORY;
                default -> Gesture.SWEEP;
            };
            BlockPos feet = maid.blockPosition();
            brushedBlock = task == Gesture.SWEEP ? feet.below() : null;
            if (task == Gesture.SWEEP) {
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos candidate = feet.relative(direction);
                    var state = maid.level().getBlockState(candidate);
                    if (!state.isAir() && state.getFluidState().isEmpty()) {
                        brushedBlock = candidate;
                        break;
                    }
                }
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return remaining > 0 && canWork();
        }

        private boolean canWork() {
            if (DialogueNetworking.isSpeaking(maid)) return false;
            if (!maid.duty.equals("bar")) return maid.level().isDay() || maid.isAtPost();
            return maid.isAtPost()
                && maid.level().hasNearbyAlivePlayer(maid.getX(), maid.getY(), maid.getZ(), 8);
        }

        @Override
        public void start() {
            maid.previousItem = maid.getMainHandItem().copy();
            boolean bartender = maid.duty.equals("bar");
            maid.workItem = new ItemStack(switch (task) {
                case SERVE, TEND -> Items.GLASS_BOTTLE;
                case LAUNDRY -> Items.WHITE_CARPET;
                case INVENTORY -> Items.WRITABLE_BOOK;
                default -> Items.BRUSH;
            });
            maid.getNavigation().stop();
            maid.setItemSlot(EquipmentSlot.MAINHAND, maid.workItem);
            if (bartender) {
                float yaw = maid.getPersistentData().getFloat(HOME_YAW);
                maid.setYRot(yaw);
                maid.setYHeadRot(yaw);
                maid.setYBodyRot(yaw);
                remaining = SERVE_TICKS;
                maid.startGesture(Gesture.SERVE, 0);
                return;
            }
            remaining = task == Gesture.LAUNDRY ? 92 : 60;
            particleCooldown = 0;
            maid.setPose(task == Gesture.SWEEP ? Pose.CROUCHING : Pose.STANDING);
            maid.startGesture(task, 0);
        }

        @Override
        public void tick() {
            remaining--;
            if (task == Gesture.SWEEP && maid.level() instanceof ServerLevel && maid.tickCount % 16 == 0) {
                MaidCleanupNetworking.cleanAround(maid, maid.position(), 3.5D);
            }
            if (--particleCooldown > 0) return;
            particleCooldown = 8;
            if (maid.level() instanceof ServerLevel server && brushedBlock != null) {
                var state = server.getBlockState(brushedBlock);
                if (!state.isAir()) {
                    maid.getLookControl().setLookAt(
                        brushedBlock.getX() + 0.5D, brushedBlock.getY() + 0.5D, brushedBlock.getZ() + 0.5D);
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        brushedBlock.getX() + 0.5D, brushedBlock.getY() + 0.55D, brushedBlock.getZ() + 0.5D,
                        5, 0.22D, 0.18D, 0.22D, 0.04D);
                }
            }
        }

        @Override
        public void stop() {
            if (maid.getMainHandItem() == maid.workItem) maid.setItemSlot(EquipmentSlot.MAINHAND, maid.previousItem);
            maid.workItem = ItemStack.EMPTY;
            maid.previousItem = ItemStack.EMPTY;
            maid.setPose(Pose.STANDING);
            switch (maid.gesture()) {
                case SWEEP, LAUNDRY, SERVE, INVENTORY, TEND -> maid.startGesture(Gesture.IDLE, 0);
                default -> { }
            }
            alternate = !alternate;
            nextWork = maid.tickCount + 22 + maid.getRandom().nextInt(30);
            brushedBlock = null;
            remaining = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer && DialogueNetworking.canTalk(player, this)) {
            if (isMaid() || isKnight()) getNavigation().stop();
            lookAt(Anchor.EYES, player.getEyePosition());
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
            DialogueNetworking.open(serverPlayer, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }
}
