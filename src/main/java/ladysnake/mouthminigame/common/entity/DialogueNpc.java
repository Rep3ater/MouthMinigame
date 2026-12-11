package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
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
import java.util.EnumSet;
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

    public enum Gesture { IDLE, NOD, POINT, TRUMPET, DRINK, SWEEP, LAUNDRY, GUARD, STRIKE, SERVE }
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

    private void startGesture(Gesture gesture, int ticks) {
        entityData.set(GESTURE_START, (int) level().getGameTime());
        entityData.set(GESTURE, gesture.ordinal());
        gestureTicks = ticks;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;
        rememberHome();
        if (isKnight()) {
            if (getMainHandItem().isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            if (getTarget() != null && !shouldIntercept(getTarget())) setTarget(null);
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
        restrictTo(home, isKnight() ? GUARD_RADIUS : 10);
    }

    private boolean isMaid() {
        return getType() == MouthEntities.MAID.get();
    }

    private boolean isKnight() {
        return getType() == MouthEntities.KNIGHT.get();
    }

    private boolean shouldIntercept(LivingEntity enemy) {
        return enemy.isAlive() && !(enemy instanceof Creeper) && homePosition().closerToCenterThan(enemy.position(), GUARD_RADIUS);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (isKnight()) startGesture(Gesture.STRIKE, 10);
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

        if (isKnight()) {
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, true, this::shouldIntercept));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, false));
            goalSelector.addGoal(3, new ReturnHomeGoal(this, false));
        } else if (isMaid()) {
            goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 6, 1.1D, 1.3D));
            goalSelector.addGoal(2, new ReturnHomeGoal(this, true));
            goalSelector.addGoal(3, new MaidBrushGoal(this));
            goalSelector.addGoal(4, new RandomStrollGoal(this, 0.8D, 100) {
                @Override public boolean canUse() {
                    return level().isDay() && !duty.equals("bar") && !DialogueNetworking.isSpeaking(DialogueNpc.this) && super.canUse();
                }
                @Override public boolean canContinueToUse() {
                    return level().isDay() && !DialogueNetworking.isSpeaking(DialogueNpc.this) && super.canContinueToUse();
                }
            });
        }

        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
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

    private static final class MaidBrushGoal extends Goal {
        private final DialogueNpc maid;
        private BlockPos brushedBlock;
        private int remaining;
        private int particleCooldown;
        private int nextWork;
        private boolean laundry;

        private MaidBrushGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (maid.tickCount < nextWork || !canWork()) return false;
            laundry = switch (maid.duty) {
                case "laundry" -> true;
                case "bar", "cleaning" -> false;
                default -> maid.getRandom().nextBoolean();
            };
            BlockPos feet = maid.blockPosition();
            if (maid.duty.equals("bar")) {
                brushedBlock = null;
                return true;
            }
            brushedBlock = laundry ? null : feet.below();
            if (!laundry) {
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
            if (!maid.duty.equals("bar")) return maid.level().isDay();
            return maid.isAtPost()
                && maid.level().hasNearbyAlivePlayer(maid.getX(), maid.getY(), maid.getZ(), 8);
        }

        @Override
        public void start() {
            maid.previousItem = maid.getMainHandItem().copy();
            boolean bartender = maid.duty.equals("bar");
            maid.workItem = new ItemStack(bartender ? Items.GLASS_BOTTLE : laundry ? Items.WHITE_CARPET : Items.BRUSH);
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
            remaining = laundry ? 92 : 60;
            particleCooldown = 0;
            maid.startGesture(laundry ? Gesture.LAUNDRY : Gesture.SWEEP, 0);
        }

        @Override
        public void tick() {
            remaining--;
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
            switch (maid.gesture()) {
                case SWEEP, LAUNDRY, SERVE -> maid.startGesture(Gesture.IDLE, 0);
                default -> { }
            }
            nextWork = maid.tickCount + 100 + maid.getRandom().nextInt(160);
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
