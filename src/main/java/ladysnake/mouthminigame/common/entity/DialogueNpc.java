package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import ladysnake.mouthminigame.common.compat.PixelGoreCompat;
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

    public enum Gesture { IDLE, NOD, POINT, TRUMPET, DRINK, SWEEP, LAUNDRY, GUARD, STRIKE, SERVE, TREMBLE, SPEAR_WALK, SPEAR_STAB, DRAG }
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
            goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 6, 1.0D, 1.0D));
            goalSelector.addGoal(2, new MaidCorpseCleanupGoal(this));
            goalSelector.addGoal(3, new ReturnHomeGoal(this, true));
            goalSelector.addGoal(4, new MaidBrushGoal(this));
            goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D, 100) {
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

    /**
     * Maid-only cleanup for the throne scene. PixelGore remains optional: when installed, the
     * maid moves the real ragdoll corpse behind nearby cover and removes it once the viewer
     * cannot see it anymore.
     */
    private static final class MaidCorpseCleanupGoal extends Goal {
        private final DialogueNpc maid;
        private Entity corpse;
        private ServerPlayer viewer;
        private Vec3 hidePosition;
        private boolean dragging;
        private boolean fallbackRoute;
        private int ticks;
        private int lastPathRefresh;

        private MaidCorpseCleanupGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!maid.isMaid() || !(maid.level() instanceof ServerLevel server)
                || DialogueNetworking.isSpeaking(maid) || !PixelGoreCompat.isAvailable()) {
                return false;
            }

            AABB search = maid.getBoundingBox().inflate(28.0D, 8.0D, 28.0D);
            Entity closest = null;
            double closestDistance = Double.MAX_VALUE;
            for (Entity candidate : server.getEntitiesOfClass(Entity.class, search, PixelGoreCompat::isThroneDemonCorpse)) {
                double distance = maid.distanceToSqr(candidate);
                if (distance < closestDistance) {
                    closest = candidate;
                    closestDistance = distance;
                }
            }
            if (closest == null) return false;

            ServerPlayer closestPlayer = null;
            double playerDistance = Double.MAX_VALUE;
            for (ServerPlayer player : server.players()) {
                if (!player.isAlive() || player.isSpectator()) continue;
                double distance = player.distanceToSqr(closest);
                if (distance < playerDistance) {
                    closestPlayer = player;
                    playerDistance = distance;
                }
            }
            if (closestPlayer == null || playerDistance > 64.0D * 64.0D) return false;

            corpse = closest;
            viewer = closestPlayer;
            maid.rememberHome();
            maid.restrictTo(maid.homePosition(), 48);
            hidePosition = findCoveredDestination(server, closestPlayer, closest);
            fallbackRoute = hidePosition == null;
            if (fallbackRoute) {
                Vec3 away = closest.position().subtract(closestPlayer.position());
                away = new Vec3(away.x, 0.0D, away.z);
                if (away.lengthSqr() < 1.0E-4D) away = new Vec3(0.0D, 0.0D, 1.0D);
                hidePosition = closest.position().add(away.normalize().scale(14.0D));
            }
            dragging = false;
            ticks = 0;
            lastPathRefresh = 0;
            return true;
        }

        private Vec3 findCoveredDestination(ServerLevel server, ServerPlayer player, Entity body) {
            Vec3 eye = player.getEyePosition();
            Vec3 best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int radius = 4; radius <= 10; radius += 2) {
                for (int direction = 0; direction < 8; direction++) {
                    double angle = direction * (Math.PI / 4.0D);
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos feet = BlockPos.containing(
                            body.getX() + Math.cos(angle) * radius,
                            body.getY() + dy,
                            body.getZ() + Math.sin(angle) * radius
                        );
                        if (server.getBlockState(feet.below()).getCollisionShape(server, feet.below()).isEmpty()
                            || !server.getBlockState(feet).getCollisionShape(server, feet).isEmpty()
                            || !server.getBlockState(feet.above()).getCollisionShape(server, feet.above()).isEmpty()) continue;

                        Vec3 destination = new Vec3(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
                        HitResult sight = server.clip(new ClipContext(
                            eye, destination.add(0.0D, 0.8D, 0.0D),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, maid
                        ));
                        if (sight.getType() == HitResult.Type.MISS) continue;
                        if (maid.getNavigation().createPath(feet, 0) == null) continue;

                        double distance = maid.distanceToSqr(destination);
                        if (distance < bestDistance) {
                            best = destination;
                            bestDistance = distance;
                        }
                    }
                }
                if (best != null) break;
            }
            return best;
        }

        private boolean viewerCanSeeCorpse() {
            if (viewer == null || !viewer.isAlive() || viewer.serverLevel() != maid.level()) return false;
            Vec3 from = viewer.getEyePosition();
            Vec3 to = corpse.position().add(0.0D, Math.max(0.35D, corpse.getBbHeight() * 0.65D), 0.0D);
            if (from.distanceToSqr(to) > 64.0D * 64.0D) return false;
            HitResult hit = maid.level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer
            ));
            return hit.getType() == HitResult.Type.MISS;
        }

        @Override
        public boolean canContinueToUse() {
            return corpse != null && !corpse.isRemoved() && !DialogueNetworking.isSpeaking(maid);
        }

        @Override
        public void start() {
            maid.setTarget(null);
            maid.getNavigation().moveTo(corpse.getX(), corpse.getY(), corpse.getZ(), 1.0D);
        }

        @Override
        public void tick() {
            if (corpse == null || corpse.isRemoved()) {
                stop();
                return;
            }
            ticks++;

            if (!dragging) {
                maid.getLookControl().setLookAt(corpse, 30.0F, 30.0F);
                if (maid.distanceToSqr(corpse) > 3.0D) {
                    if (maid.getNavigation().isDone() || ticks - lastPathRefresh >= 20) {
                        maid.getNavigation().moveTo(corpse.getX(), corpse.getY(), corpse.getZ(), 1.0D);
                        lastPathRefresh = ticks;
                    }
                    return;
                }
                maid.getNavigation().stop();
                dragging = true;
                maid.startGesture(Gesture.DRAG, 700);
                lastPathRefresh = 0;
            }

            if (!viewerCanSeeCorpse()) {
                corpse.discard();
                maid.getNavigation().stop();
                maid.startGesture(Gesture.IDLE, 0);
                corpse = null;
                return;
            }

            Vec3 travel = hidePosition.subtract(maid.position());
            Vec3 flat = new Vec3(travel.x, 0.0D, travel.z);
            if (flat.lengthSqr() > 1.0E-4D) {
                flat = flat.normalize();
                maid.getLookControl().setLookAt(
                    hidePosition.x, hidePosition.y + 0.7D, hidePosition.z, 30.0F, 30.0F
                );
                if (maid.getNavigation().isDone() || ticks - lastPathRefresh >= 20) {
                    maid.getNavigation().moveTo(hidePosition.x, hidePosition.y, hidePosition.z, 1.0D);
                    lastPathRefresh = ticks;
                }
                PixelGoreCompat.moveRagdoll(corpse,
                    maid.getX() - flat.x * 0.95D,
                    maid.getY() - 0.15D,
                    maid.getZ() - flat.z * 0.95D,
                    maid.getYRot()
                );
            } else if (!fallbackRoute) {
                // The first cover point was reached but the corpse is still visible. Continue
                // deeper away from the viewer instead of deleting a body that can still be seen.
                Vec3 away = hidePosition.subtract(viewer.position());
                away = new Vec3(away.x, 0.0D, away.z);
                if (away.lengthSqr() < 1.0E-4D) away = new Vec3(0.0D, 0.0D, 1.0D);
                hidePosition = hidePosition.add(away.normalize().scale(3.5D));
                fallbackRoute = true;
                lastPathRefresh = 0;
            } else {
                // No cover was reachable. Keep pulling farther away from the viewer until the
                // line-of-sight ray is finally blocked (the test above is authoritative).
                Vec3 away = corpse.position().subtract(viewer.position());
                away = new Vec3(away.x, 0.0D, away.z);
                if (away.lengthSqr() < 1.0E-4D) away = new Vec3(0.0D, 0.0D, 1.0D);
                hidePosition = hidePosition.add(away.normalize().scale(5.0D));
                lastPathRefresh = 0;
            }
        }

        @Override
        public void stop() {
            maid.getNavigation().stop();
            if (maid.isMaid()) maid.restrictTo(maid.homePosition(), 10);
            if (maid.gesture() == Gesture.DRAG) maid.startGesture(Gesture.IDLE, 0);
            dragging = false;
            if (corpse != null && corpse.isRemoved()) corpse = null;
            viewer = null;
            hidePosition = null;
            fallbackRoute = false;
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
