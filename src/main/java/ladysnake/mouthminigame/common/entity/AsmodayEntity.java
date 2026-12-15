package ladysnake.mouthminigame.common.entity;

import java.util.UUID;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.asmoday.AsmodayArtifacts;
import ladysnake.mouthminigame.common.asmoday.AsmodaySequence;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.castle.CastleSecurity;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.compat.PixelGoreCompat;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.item.MouthItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.instance.SingletonAnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

public final class AsmodayEntity extends DialogueNpc implements GeoEntity {
    private static final EntityDataAccessor<Boolean> FINALE =
        SynchedEntityData.defineId(AsmodayEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HOLD_OUT =
        SynchedEntityData.defineId(AsmodayEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SLEEPING =
        SynchedEntityData.defineId(AsmodayEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WEAKENED =
        SynchedEntityData.defineId(AsmodayEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation SQUIRM = RawAnimation.begin().thenLoop("squirm");
    private static final RawAnimation SLEEP = RawAnimation.begin().thenPlayAndHold("sleep");
    private static final RawAnimation EXTEND = RawAnimation.begin().thenPlayAndHold("hold_out");
    private final AnimatableInstanceCache animations = new SingletonAnimatableInstanceCache(this);

    private static final String THRONE_SEATED_TAG = "ThroneSeated";
    private static final String THRONE_COOLDOWN = "kingsrequiem_throne_replay_at";
    private static final long SURVIVAL_COOLDOWN = 5 * 60 * 20L;
    private static final String THRONE_DEMON_TAG = "ThroneSceneDemon";
    private static final String THRONE_STAGE_TAG = "ThroneSceneStage";
    private static final String THRONE_TICKS_TAG = "ThroneSceneTicks";
    private static final String THRONE_X_TAG = "ThroneX";
    private static final String THRONE_Y_TAG = "ThroneY";
    private static final String THRONE_Z_TAG = "ThroneZ";
    private static final String THRONE_YAW_TAG = "ThroneYaw";
    private static final String THRONE_RESTORE_FINALE_TAG = "ThroneRestoreFinale";

    private enum ThroneSceneStage { IDLE, APPROACH, STAB, RETURN, CUTSCENE }
    private final java.util.ArrayDeque<UUID> pendingThroneViewers = new java.util.ArrayDeque<>();
    private boolean throneSeated;
    private UUID sceneDemonUuid;
    private UUID activeSceneViewerUuid;
    private ThroneSceneStage sceneStage = ThroneSceneStage.IDLE;
    private int sceneTicks;
    private BlockPos thronePosition;
    private float throneYaw;
    private boolean restoreFinaleAfterThroneScene;
    private int nextGuardAlarmScan;
    // Old saves used a 20-health Asmoday; migrate each existing entity only once.
    private boolean powerStatsInitialized = true;
    private boolean spared;

    private static final double PLAYER_WALK_SPEED = 0.10D;
    // Fast enough to keep GroundPathNavigation's waypoint timeouts healthy on stairs/slabs,
    // while still reading as a deliberate walk rather than a sprint.
    private static final double CUTSCENE_WALK_SPEED = 0.14D;
    private static final double CUTSCENE_NAV_SPEED = 1.15D;

    private void setMovementSpeed(double speed) {
        var movement = getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) movement.setBaseValue(speed);
    }

    public AsmodayEntity(EntityType<? extends AsmodayEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(MouthItems.ASMODAYS_SPEAR.get()));
        }
        refreshDimensions();
    }

    public boolean isFinaleForm() {
        return entityData != null && entityData.get(FINALE);
    }

    public void setFinaleForm(boolean value) {
        entityData.set(FINALE, value);
        if (!isSleeping()) setNoAi(value);
        setNoGravity(value);
    }

    public boolean isSleeping() {
        return entityData.get(SLEEPING);
    }

    public void setSleeping(boolean value) {
        entityData.set(SLEEPING, value);
        if (sceneStage == ThroneSceneStage.IDLE && !isFinaleForm()) setNoAi(value);
        if (value) {
            if (sceneStage == ThroneSceneStage.IDLE && !throneSeated) setThroneSeated(true);
            getNavigation().stop();
            setTarget(null);
            startGesture(Gesture.SLEEP, 0);
        } else if (gesture() == Gesture.SLEEP) {
            startGesture(Gesture.IDLE, 0);
        }
    }

    public boolean isWeakened() {
        return entityData.get(WEAKENED);
    }

    public boolean isSpared() {
        return spared;
    }

    public void setSpared(boolean value) {
        spared = value;
        if (value) {
            BlockPos savedThronePosition = thronePosition;
            float savedThroneYaw = throneYaw;
            pendingThroneViewers.clear();
            activeSceneViewerUuid = null;
            setTarget(null);
            if (sceneStage != ThroneSceneStage.IDLE) {
                getNavigation().stop();
                sceneStage = ThroneSceneStage.IDLE;
                sceneTicks = 0;
                restoreFinaleAfterThroneScene = false;
                setMovementSpeed(PLAYER_WALK_SPEED);
                if (savedThronePosition != null) {
                    thronePosition = savedThronePosition;
                    throneYaw = savedThroneYaw;
                    throneSeated = true;
                    Vec3 throne = Vec3.atBottomCenterOf(savedThronePosition);
                    setPos(throne.x, throne.y, throne.z);
                    lockThroneFacing();
                    setPose(Pose.SITTING);
                } else {
                    setThroneSeated(true);
                }
                setNoAi(true);
            }
        }
    }

    public void setWeakened(boolean value) {
        boolean wasWeakened = isWeakened();
        entityData.set(WEAKENED, value);
        setGlowingTag(value);

        // The earned form is materially easier to finish: half health and half attack
        // damage, while preserving any damage already taken when the state is applied.
        boolean restoringFullPower = !value && (wasWeakened || !powerStatsInitialized);
        var maxHealth = getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(value ? 10.0D : 666.0D);
            if (restoringFullPower) {
                setHealth((float) maxHealth.getValue());
            } else if (getHealth() > maxHealth.getValue()) {
                setHealth((float) maxHealth.getValue());
            }
        }
        var attackDamage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            // The spear contributes +6, making his ordinary 34-point attack a 40-point hit.
            attackDamage.setBaseValue(value ? 1.0D : 34.0D);
        }
    }

    private InteractionResult tryStartWeakenedEncounter(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer serverPlayer)
            || isFinaleForm() || isSpared() || !isWeakened() || !AsmodayArtifacts.hasAll(serverPlayer)
            || !(level() instanceof ServerLevel)) {
            return InteractionResult.PASS;
        }

        // The sequence captures the castle checkpoint and this throne entity before it moves
        // the player down to the hidden arena.
        if (!AsmodaySequence.startFromAsmoday(serverPlayer, this)) {
            serverPlayer.displayClientMessage(
                Component.literal("The Asmoday challenge could not be prepared here."),
                false
            );
            return InteractionResult.FAIL;
        }
        return InteractionResult.CONSUME;
    }

    /**
     * Marks this Asmoday as occupying his throne. It can also be set by mounting him on a seat
     * entity; the explicit flag is useful for block-based throne builds which have no vehicle.
     */
    public void setThroneSeated(boolean seated) {
        if (seated && (thronePosition == null || sceneStage == ThroneSceneStage.IDLE)) {
            thronePosition = blockPosition();
            throneYaw = getYRot();
        }
        throneSeated = seated;
    }

    public boolean isThroneSeated() {
        return throneSeated || isPassenger() || getPose() == Pose.SITTING;
    }

    public BlockPos castleThrone() {
        if (isFinaleForm()) return null;
        return thronePosition != null ? thronePosition : isThroneSeated() ? blockPosition() : null;
    }

    private void lockThroneFacing() {
        setYRot(throneYaw);
        setYBodyRot(throneYaw);
        setYHeadRot(throneYaw);
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return isFinaleForm() ? EntityDimensions.fixed(3.0F, 4.0F).withEyeHeight(3.4F)
            : super.getDefaultDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (FINALE.equals(accessor)) refreshDimensions();
    }

    @Override
    public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        InteractionResult encounter = tryStartWeakenedEncounter(player, hand);
        if (encounter.consumesAction()) return encounter;
        if (player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND) {
            if (!level().isClientSide()) {
                setThroneSeated(!isThroneSeated());
                player.displayClientMessage(
                    Component.literal(isThroneSeated()
                        ? "Asmoday's throne execution is armed."
                        : "Asmoday's throne execution is disarmed."),
                    true
                );
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if (isFinaleForm() && hand == InteractionHand.MAIN_HAND) {
            if (!level().isClientSide() && player instanceof ServerPlayer serverPlayer
                && AsmodaySequence.offerEndingChoice(serverPlayer, this)) {
                return InteractionResult.CONSUME;
            }
            if (!level().isClientSide()) entityData.set(HOLD_OUT, !entityData.get(HOLD_OUT));
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        return super.interactAt(player, hit, hand);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FINALE, false);
        builder.define(HOLD_OUT, false);
        builder.define(SLEEPING, false);
        builder.define(WEAKENED, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("FinaleForm", isFinaleForm());
        tag.putBoolean("HoldOut", entityData.get(HOLD_OUT));
        tag.putBoolean("Sleeping", isSleeping());
        tag.putBoolean("Weakened", isWeakened());
        tag.putBoolean("AsmodaySpared", spared);
        tag.putBoolean("AsmodayPowerStatsInitialized", powerStatsInitialized);
        tag.putBoolean(THRONE_SEATED_TAG, throneSeated);
        tag.putBoolean(THRONE_RESTORE_FINALE_TAG, restoreFinaleAfterThroneScene);
        tag.putInt(THRONE_STAGE_TAG, sceneStage.ordinal());
        tag.putInt(THRONE_TICKS_TAG, sceneTicks);
        if (activeSceneViewerUuid != null) tag.putUUID("ThroneSceneViewer", activeSceneViewerUuid);
        if (sceneDemonUuid != null) tag.putUUID(THRONE_DEMON_TAG, sceneDemonUuid);
        if (thronePosition != null) {
            tag.putInt(THRONE_X_TAG, thronePosition.getX());
            tag.putInt(THRONE_Y_TAG, thronePosition.getY());
            tag.putInt(THRONE_Z_TAG, thronePosition.getZ());
            tag.putFloat(THRONE_YAW_TAG, throneYaw);
        }
        ListTag pending = new ListTag();
        for (UUID player : pendingThroneViewers) pending.add(StringTag.valueOf(player.toString()));
        tag.put("PendingThroneViewers", pending);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // Upgrade older saved kings that predate the spear equipment.
        if (!level().isClientSide() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(MouthItems.ASMODAYS_SPEAR.get()));
        }
        setFinaleForm(tag.getBoolean("FinaleForm"));
        entityData.set(HOLD_OUT, tag.getBoolean("HoldOut"));
        setSpared(tag.getBoolean("AsmodaySpared"));
        powerStatsInitialized = tag.getBoolean("AsmodayPowerStatsInitialized");
        setWeakened(tag.getBoolean("Weakened"));
        powerStatsInitialized = true;
        throneSeated = tag.getBoolean(THRONE_SEATED_TAG);
        restoreFinaleAfterThroneScene = tag.getBoolean(THRONE_RESTORE_FINALE_TAG);
        sceneStage = ThroneSceneStage.values()[Mth.clamp(tag.getInt(THRONE_STAGE_TAG), 0, ThroneSceneStage.values().length - 1)];
        sceneTicks = Math.max(0, tag.getInt(THRONE_TICKS_TAG));
        setSleeping(tag.getBoolean("Sleeping"));
        activeSceneViewerUuid = tag.hasUUID("ThroneSceneViewer") ? tag.getUUID("ThroneSceneViewer") : null;
        sceneDemonUuid = tag.hasUUID(THRONE_DEMON_TAG) ? tag.getUUID(THRONE_DEMON_TAG) : null;
        thronePosition = tag.contains(THRONE_X_TAG)
            ? new BlockPos(tag.getInt(THRONE_X_TAG), tag.getInt(THRONE_Y_TAG), tag.getInt(THRONE_Z_TAG))
            : null;
        throneYaw = tag.getFloat(THRONE_YAW_TAG);
        pendingThroneViewers.clear();
        ListTag pending = tag.getList("PendingThroneViewers", Tag.TAG_STRING);
        for (int i = 0; i < pending.size(); i++) {
            try {
                UUID player = UUID.fromString(pending.getString(i));
                pendingThroneViewers.add(player);
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed queued viewer data.
            }
        }
    }

    /**
     * Called only after the client has actually rendered this Asmoday in that player's view.
     * The server validates the player, dimension, distance, throne state, and the viewer-to-
     * Asmoday line of sight before queuing the scene.
     */
    public void onClientReveal(ServerPlayer viewer) {
        if (!(level() instanceof ServerLevel server)
            || viewer.serverLevel() != server
            || !viewer.isAlive()
            || viewer.isSpectator()
            || isSpared()
            || !isThroneSeated()
            || viewer.distanceToSqr(this) > 48.0D * 48.0D
            || !viewer.hasLineOfSight(this)
            || onReplayCooldown(viewer)
            || pendingThroneViewers.contains(viewer.getUUID())
            || viewer.getUUID().equals(activeSceneViewerUuid)) {
            return;
        }

        pendingThroneViewers.addLast(viewer.getUUID());
        if (sceneStage == ThroneSceneStage.IDLE) {
            startNextThroneScene(server);
        }
    }

    public boolean canRetaliate() {
        return sceneStage == ThroneSceneStage.IDLE && !isSpared() && !isWeakened() && !isFinaleForm();
    }

    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel server) {
            boolean fightingBack = canRetaliate() && getTarget() != null && getTarget().isAlive();
            if (fightingBack && throneSeated) {
                setThroneSeated(false);
                stopRiding();
                setPose(Pose.STANDING);
                startGesture(Gesture.IDLE, 0);
                setNoAi(false);
            }
            boolean shouldSleep = !fightingBack && !server.isDay() && !isFinaleForm()
                && sceneStage == ThroneSceneStage.IDLE;
            if (isSleeping() != shouldSleep) setSleeping(shouldSleep);
        }
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;

        if (sceneStage == ThroneSceneStage.IDLE && throneSeated) {
            setPose(Pose.SITTING);
            setNoAi(true);
            // Some older throne entities saved the seated flag without a stored anchor/yaw.
            // Capture their actual loaded orientation once instead of snapping them to yaw 0.
            if (thronePosition == null) {
                thronePosition = blockPosition();
                throneYaw = getYRot();
            }
            lockThroneFacing();
        }
        if (tickCount >= nextGuardAlarmScan) {
            nextGuardAlarmScan = tickCount + 10;
            Player intruder = CastleSecurity.findPlayerNearAsmoday(this, 12.0D);
            if (intruder == null) intruder = CastleSecurity.findVisibleIntruder(this, 14.0D);
            if (intruder != null) CastleSecurity.alertNearbyGuards(this, intruder);
        }

        if (sceneStage != ThroneSceneStage.IDLE) {
            tickThroneScene(server);
        } else {
            if (tickCount % 20 == 0 && server.hasNearbyAlivePlayer(getX(), getY(), getZ(), 64)) {
                prepareWaitingDemon(server);
            }
            if (!pendingThroneViewers.isEmpty()) startNextThroneScene(server);
        }
    }

    private void startNextThroneScene(ServerLevel server) {
        if (sceneStage != ThroneSceneStage.IDLE) return;
        while (!pendingThroneViewers.isEmpty()) {
            UUID viewerId = pendingThroneViewers.removeFirst();
            ServerPlayer viewer = server.getServer().getPlayerList().getPlayer(viewerId);
            if (viewer == null || viewer.serverLevel() != server || !viewer.isAlive() || viewer.isSpectator()) continue;
            if (onReplayCooldown(viewer) || !viewer.hasLineOfSight(this)) continue;
            if (sceneDemonUuid == null) {
                pendingThroneViewers.addFirst(viewerId);
                return;
            }
            if (!(server.getEntity(sceneDemonUuid) instanceof DialogueNpc demon)
                || !demon.isAlive() || !viewer.hasLineOfSight(demon)) continue;
            activeSceneViewerUuid = viewerId;
            startThroneScene(server, viewer);
            return;
        }
    }

    private boolean onReplayCooldown(ServerPlayer viewer) {
        return viewer.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SURVIVAL
            && viewer.serverLevel().getGameTime() < viewer.getPersistentData().getLong(THRONE_COOLDOWN);
    }

    private void startThroneScene(ServerLevel server, ServerPlayer viewer) {
        setSleeping(false);
        restoreFinaleAfterThroneScene = isFinaleForm();
        if (restoreFinaleAfterThroneScene) setFinaleForm(false);
        setPose(Pose.STANDING);
        if (thronePosition == null) {
            thronePosition = blockPosition();
            throneYaw = getYRot();
        }
        throneSeated = false;
        setNoAi(false);
        if (isPassenger()) stopRiding();
        setMovementSpeed(CUTSCENE_WALK_SPEED);

        Entity waiting = sceneDemonUuid == null ? null : server.getEntity(sceneDemonUuid);
        if (!(waiting instanceof DialogueNpc demon) || !demon.isAlive()) {
            beginReturnToThrone();
            return;
        }

        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(MouthItems.ASMODAYS_SPEAR.get()));
        startGesture(Gesture.SPEAR_WALK, 0);
        moveAlongScenePath(demon.position());
        sceneStage = ThroneSceneStage.APPROACH;
        sceneTicks = 0;
    }

    private void prepareWaitingDemon(ServerLevel server) {
        if (!throneSeated || isFinaleForm() || isSpared()) return;
        if (sceneDemonUuid != null && server.getEntity(sceneDemonUuid) instanceof DialogueNpc demon && demon.isAlive()) return;
        DialogueNpc demon = MouthEntities.THRONE_DEMON.get().create(server);
        Vec3 towardBall = findCrystalBallDirection(server);
        Vec3 spawn = demon == null ? null : findHallSpawn(server, towardBall, demon);
        if (demon == null || spawn == null) {
            return;
        }

        int demonVariant = 1 + getRandom().nextInt(4);
        demon.setSkin(MouthMinigameMod.id("textures/entity/fresh_moves/demons/asmoday_" + demonVariant + ".png"));
        float demonYaw = (float) (Math.atan2(towardBall.x, -towardBall.z) * (180.0D / Math.PI));
        demon.moveTo(spawn.x, spawn.y, spawn.z, demonYaw, 0.0F);
        demon.setNoAi(true);
        demon.setPersistenceRequired();
        demon.startGesture(Gesture.TREMBLE, 0);
        if (!server.addFreshEntity(demon)) {
            demon.discard();
            return;
        }
        sceneDemonUuid = demon.getUUID();

    }

    /**
     * The crystal ball marks the execution side of the throne hall. Use its actual block
     * position rather than entity yaw, which may be reversed by the throne structure rotation.
     */
    private Vec3 findCrystalBallDirection(ServerLevel server) {
        BlockPos origin = thronePosition == null ? blockPosition() : thronePosition;
        Vec3 originCenter = Vec3.atCenterOf(origin);
        BlockPos nearestBall = null;
        double nearestDistance = Double.MAX_VALUE;
        final int horizontalRadius = 80;
        final int verticalRadius = 24;

        for (int dx = -horizontalRadius; dx <= horizontalRadius; dx++) {
            for (int dz = -horizontalRadius; dz <= horizontalRadius; dz++) {
                if (dx * dx + dz * dz > horizontalRadius * horizontalRadius) continue;
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                if (!server.hasChunkAt(new BlockPos(x, origin.getY(), z))) continue;
                for (int y = origin.getY() - verticalRadius; y <= origin.getY() + verticalRadius; y++) {
                    BlockPos candidate = new BlockPos(x, y, z);
                    if (!server.getBlockState(candidate).is(MouthBlocks.CRISTAL_BALL.get())) continue;
                    double distance = originCenter.distanceToSqr(Vec3.atCenterOf(candidate));
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearestBall = candidate;
                    }
                }
            }
        }

        if (nearestBall != null) {
            Vec3 direction = Vec3.atCenterOf(nearestBall).subtract(originCenter);
            direction = new Vec3(direction.x, 0.0D, direction.z);
            if (direction.lengthSqr() > 1.0E-4D) return direction.normalize();
        }

        // Halls without a crystal ball use the direction the throne faces.
        Vec3 fallback = new Vec3(-Mth.sin(throneYaw * Mth.DEG_TO_RAD), 0.0D,
            Mth.cos(throneYaw * Mth.DEG_TO_RAD));
        return fallback.lengthSqr() > 1.0E-4D ? fallback.normalize() : new Vec3(0.0D, 0.0D, -1.0D);
    }

    private Vec3 findHallSpawn(ServerLevel server, Vec3 forward, Entity spawnedDemon) {
        double x = getX() + forward.x * 10.0D;
        double z = getZ() + forward.z * 10.0D;
        int baseY = blockPosition().getY();

        // Prefer the main aisle and place the demon on the actual floor surface.
        for (int dy = 3; dy >= -4; dy--) {
            BlockPos feet = BlockPos.containing(x, baseY + dy, z);
            Vec3 spawn = findReachableStandingPosition(server, feet, spawnedDemon);
            if (spawn != null) return spawn;
        }

        // Search a ring around the centre line when furniture or the dais blocks the ideal spot.
        for (int radius = 8; radius <= 12; radius++) {
            for (int direction = 0; direction < 8; direction++) {
                double angle = direction * (Math.PI / 4.0D);
                BlockPos feet = BlockPos.containing(
                    getX() + forward.x * 10.0D + Math.cos(angle) * (radius - 10),
                    baseY,
                    getZ() + forward.z * 10.0D + Math.sin(angle) * (radius - 10)
                );
                for (int dy = 2; dy >= -3; dy--) {
                    Vec3 spawn = findReachableStandingPosition(server, feet.offset(0, dy, 0), spawnedDemon);
                    if (spawn != null) return spawn;
                }
            }
        }

        // Try a point closer to the throne if the main aisle is blocked.
        for (int radius = 6; radius >= 3; radius--) {
            BlockPos feet = BlockPos.containing(
                getX() + forward.x * radius, getY(), getZ() + forward.z * radius
            );
            for (int dy = 2; dy >= -3; dy--) {
                Vec3 spawn = findReachableStandingPosition(server, feet.offset(0, dy, 0), spawnedDemon);
                if (spawn != null) return spawn;
            }
        }
        return null;
    }

    /**
     * Returns the exact top of the support collision shape at the centre of a candidate block.
     * This matters for bottom/top slabs, stairs, carpets and other partial-height floors: placing
     * an entity at feet.getY() would put it inside the block or leave it floating.
     */
    private Vec3 findReachableStandingPosition(ServerLevel server, BlockPos feet, Entity spawnedDemon) {
        BlockPos supportPos = feet.below();
        var supportShape = server.getBlockState(supportPos).getCollisionShape(server, supportPos);
        if (supportShape.isEmpty()) return null;

        double surfaceHeight = supportShape.max(Direction.Axis.Y, 0.5D, 0.5D);
        if (surfaceHeight <= 0.0D || surfaceHeight > 1.0D) return null;

        double x = feet.getX() + 0.5D;
        double y = supportPos.getY() + surfaceHeight;
        double z = feet.getZ() + 0.5D;
        double width = spawnedDemon.getBbWidth();
        double height = spawnedDemon.getBbHeight();
        AABB bounds = AABB.ofSize(new Vec3(x, y + height * 0.5D, z), width, height, width);
        if (!server.noCollision(spawnedDemon, bounds)) return null;

        return new Vec3(x, y, z);
    }

    private boolean moveAlongScenePath(Vec3 target) {
        Path path = getNavigation().createPath(target.x, target.y, target.z, 0);
        if (path != null && path.canReach() && getNavigation().moveTo(path, CUTSCENE_NAV_SPEED)) {
            return true;
        }
        getMoveControl().setWantedPosition(target.x, target.y, target.z, CUTSCENE_NAV_SPEED);
        return false;
    }

    private void tickThroneScene(ServerLevel server) {
        Entity found = sceneDemonUuid == null ? null : server.getEntity(sceneDemonUuid);
        if (sceneStage == ThroneSceneStage.APPROACH) {
            if (!(found instanceof DialogueNpc demon) || !demon.isAlive()) {
                beginReturnToThrone();
                return;
            }
            sceneTicks++;
            getLookControl().setLookAt(demon, 35.0F, 35.0F);
            if (distanceToSqr(demon) <= 3.4D) {
                getNavigation().stop();
                faceEntity(demon);
                startGesture(Gesture.SPEAR_STAB, 24);
                sceneStage = ThroneSceneStage.STAB;
                sceneTicks = 0;
                return;
            }
            if (!getNavigation().isInProgress() && sceneTicks % 20 == 0) {
                moveAlongScenePath(demon.position());
            }
            if (sceneTicks > 600) beginReturnToThrone();
            return;
        }

        if (sceneStage == ThroneSceneStage.STAB) {
            sceneTicks++;
            if (sceneTicks >= 9 && found instanceof DialogueNpc demon && demon.isAlive()) {
                ServerPlayer watching = sceneViewer(server);
                if (watching == null || !isVisibleTo(watching, demon) || !isVisibleTo(watching, this)) {
                    if (sceneTicks >= 100) beginReturnToThrone();
                    return;
                }
                // Cut only a narrow spear channel through the PixelGore body. The lethal
                // generic-kill source is classified as NONE by PixelGore, so it adds no second,
                // damage-scaled crater or broad wound on top of the deliberate stab.
                PixelGoreCompat.stabThroughPixels(demon, this);
                demon.hurt(server.damageSources().genericKill(), demon.getMaxHealth() + 20.0F);
                getMainHandItem().hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
                server.playSound(null, demon.getX(), demon.getEyeY(), demon.getZ(),
                    SoundEvents.SKELETON_HURT, SoundSource.HOSTILE, 1.1F, 0.72F);
                server.sendParticles(ParticleTypes.CRIT, demon.getX(), demon.getEyeY(), demon.getZ(),
                    12, 0.18D, 0.16D, 0.18D, 0.05D);
                ServerPlayer viewer = sceneViewer(server);
                if (viewer != null && viewer.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SURVIVAL) {
                    viewer.getPersistentData().putLong(THRONE_COOLDOWN, server.getGameTime() + SURVIVAL_COOLDOWN);
                }
                if (startThroneKillCutscene(server)) return;
            }
            if (sceneTicks >= 24) beginReturnToThrone();
            return;
        }

        if (sceneStage == ThroneSceneStage.CUTSCENE) {
            sceneTicks++;
            if (sceneTicks >= Cutscene.DURATION_TICKS) beginReturnToThrone();
            return;
        }

        if (sceneStage == ThroneSceneStage.RETURN) {
            if (thronePosition == null) {
                finishThroneScene();
                return;
            }
            Vec3 destination = Vec3.atBottomCenterOf(thronePosition);
            if (distanceToSqr(destination) <= 2.25D || sceneTicks >= 240) {
                getNavigation().stop();
                setPos(destination.x, destination.y, destination.z);
                setYRot(throneYaw);
                setYBodyRot(throneYaw);
                setYHeadRot(throneYaw);
                finishThroneScene();
            } else if (++sceneTicks % 20 == 0) {
                getNavigation().moveTo(destination.x, destination.y, destination.z, CUTSCENE_NAV_SPEED);
            }
        }
    }

    private boolean startThroneKillCutscene(ServerLevel server) {
        if (activeSceneViewerUuid == null) return false;
        ServerPlayer viewer = server.getServer().getPlayerList().getPlayer(activeSceneViewerUuid);
        if (viewer == null || viewer.serverLevel() != server || !viewer.isAlive() || viewer.isSpectator()) {
            return false;
        }

        Cutscene.start(viewer, Cutscene.Type.WIGGLYPAINT);
        sceneStage = ThroneSceneStage.CUTSCENE;
        sceneTicks = 0;
        return true;
    }

    private ServerPlayer sceneViewer(ServerLevel server) {
        if (activeSceneViewerUuid == null) return null;
        ServerPlayer player = server.getServer().getPlayerList().getPlayer(activeSceneViewerUuid);
        return player != null && player.serverLevel() == server && player.isAlive() && !player.isSpectator() ? player : null;
    }

    private static boolean isVisibleTo(ServerPlayer viewer, Entity target) {
        Vec3 direction = target.getEyePosition().subtract(viewer.getEyePosition()).normalize();
        return viewer.getViewVector(1.0F).dot(direction) >= 0.35D && viewer.hasLineOfSight(target);
    }

    private void faceEntity(Entity target) {
        Vec3 delta = target.position().subtract(position());
        float yaw = (float) (Mth.atan2(delta.z, delta.x) * (180.0D / Math.PI)) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void beginReturnToThrone() {
        sceneStage = ThroneSceneStage.RETURN;
        sceneTicks = 0;
        if (thronePosition != null) {
            Vec3 destination = Vec3.atBottomCenterOf(thronePosition);
            getNavigation().moveTo(destination.x, destination.y, destination.z, CUTSCENE_NAV_SPEED);
        }
    }

    private void finishThroneScene() {
        sceneStage = ThroneSceneStage.IDLE;
        sceneTicks = 0;
        setMovementSpeed(PLAYER_WALK_SPEED);
        if (level() instanceof ServerLevel server
            && sceneDemonUuid != null && !(server.getEntity(sceneDemonUuid) instanceof DialogueNpc demon && demon.isAlive())) {
            sceneDemonUuid = null;
        }
        activeSceneViewerUuid = null;
        setThroneSeated(true);
        setSprinting(false);
        startGesture(Gesture.IDLE, 0);
        if (restoreFinaleAfterThroneScene) {
            restoreFinaleAfterThroneScene = false;
            setFinaleForm(true);
        }
        if (level() instanceof ServerLevel server) startNextThroneScene(server);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "asmoday", 2,
            state -> state.setAndContinue(isSleeping() ? SLEEP
                : entityData.get(HOLD_OUT) ? EXTEND : SQUIRM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animations;
    }
}
