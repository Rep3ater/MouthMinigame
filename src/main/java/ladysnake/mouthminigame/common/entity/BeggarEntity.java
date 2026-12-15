package ladysnake.mouthminigame.common.entity;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.castle.CastleSecurity;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.compat.IronsArtificeCompat;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Impoverished street beggar around Purson's domain. Ordinary beggars sit, beg, shiver, cough,
 * and sleep in alleys; rare mendigo robbers arm themselves (with Iron's Arms & Artifice guns
 * when loaded) and auto-trigger a street hold-up conversation on approach.
 */
public final class BeggarEntity extends DialogueNpc {
    private static final EntityDataAccessor<Boolean> DATA_ROBBER =
        SynchedEntityData.defineId(BeggarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STYLE =
        SynchedEntityData.defineId(BeggarEntity.class, EntityDataSerializers.INT);

    private static final ResourceLocation[] BEGGAR_SKINS = {
        MouthMinigameMod.id("textures/entity/fresh_moves/beggar_1.png"),
        MouthMinigameMod.id("textures/entity/fresh_moves/beggar_2.png"),
        MouthMinigameMod.id("textures/entity/fresh_moves/beggar_3.png"),
    };
    private static final ResourceLocation ROBBER_SKIN =
        MouthMinigameMod.id("textures/entity/fresh_moves/beggar_robber.png");

    private static final Gesture[] BEG_VARIATIONS = {
        Gesture.BEGGAR_SIT_BEG,
        Gesture.BEGGAR_SIT_PLEAD,
        Gesture.BEGGAR_SIT_SHIVER,
        Gesture.BEGGAR_SIT_COUGH,
        Gesture.BEGGAR_SIT_SIGN
    };
    private static final Gesture[] SLEEP_VARIATIONS = {
        Gesture.BEGGAR_SLEEP,
        Gesture.BEGGAR_SLEEP_CURLED,
        Gesture.BEGGAR_SLEEP_KNEES
    };

    private boolean robberConfigured;
    private UUID activeRobberyPlayer;
    private final Map<UUID, Long> robberyCooldowns = new HashMap<>();

    public BeggarEntity(EntityType<? extends BeggarEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createBeggarAttributes() {
        return createCombatAttributes()
            .add(Attributes.MAX_HEALTH, 16.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.24D)
            .add(Attributes.ATTACK_DAMAGE, 4.0D)
            .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ROBBER, false);
        builder.define(DATA_STYLE, 0);
    }

    public boolean isRobber() {
        return entityData.get(DATA_ROBBER);
    }

    public void setRobber(boolean robber) {
        robberConfigured = true;
        entityData.set(DATA_ROBBER, robber);
        if (!level().isClientSide()) {
            if (robber) {
                if (getCustomSkin() == null) setSkin(ROBBER_SKIN);
                if (getMainHandItem().isEmpty()) {
                    setItemSlot(EquipmentSlot.MAINHAND, IronsArtificeCompat.createRobberWeapon(random));
                }
            } else if (getCustomSkin() == null) {
                boolean female = random.nextBoolean();
                setFemaleVariant(female);
                setSkin(female ? MouthMinigameMod.id("textures/entity/fresh_moves/beggar_female_"
                    + (1 + random.nextInt(2)) + ".png") : BEGGAR_SKINS[random.nextInt(BEGGAR_SKINS.length)]);
            }
        }
    }

    public int idleStyle() {
        return entityData.get(DATA_STYLE);
    }

    public void setIdleStyle(int style) {
        entityData.set(DATA_STYLE, Math.floorMod(style, 6));
    }

    @Override
    protected Component getTypeName() {
        return isRobber()
            ? Component.translatable("entity.kingsrequiem.beggar_robber")
            : super.getTypeName();
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(
        ServerLevelAccessor level,
        DifficultyInstance difficulty,
        MobSpawnType spawnType,
        @Nullable SpawnGroupData spawnData
    ) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnData);
        if (!robberConfigured) {
            setRobber(random.nextFloat() < 0.12F);
        }
        setIdleStyle(random.nextInt(6));
        return data;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("BeggarRobber", isRobber());
        tag.putInt("BeggarStyle", idleStyle());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BeggarRobber")) {
            setRobber(tag.getBoolean("BeggarRobber"));
        } else if (getCustomSkin() == null && !level().isClientSide()) {
            setSkin(BEGGAR_SKINS[random.nextInt(BEGGAR_SKINS.length)]);
        }
        if (tag.contains("BeggarStyle")) {
            setIdleStyle(tag.getInt("BeggarStyle"));
        }
        if (isRobber() && !level().isClientSide() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, IronsArtificeCompat.createRobberWeapon(random));
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(0, new ladysnake.mouthminigame.common.castle.PursonUprising.RecruitGoal(this));
        goalSelector.addGoal(1, new LaborRestGoal());
        goalSelector.addGoal(1, new RobberApproachGoal(this));
        goalSelector.addGoal(2, new RobberCombatGoal(this));
        goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Monster.class, 8.0F, 1.05D, 1.25D));
        goalSelector.addGoal(7, new BeggarSitGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72D, 0.002F) {
            @Override
            public boolean canUse() {
                return !isBeggarSeated() && activeRobberyPlayer == null && getTarget() == null
                    && !DialogueNetworking.isSpeaking(BeggarEntity.this) && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !isBeggarSeated() && activeRobberyPlayer == null && getTarget() == null
                    && !DialogueNetworking.isSpeaking(BeggarEntity.this) && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F) {
            @Override
            public boolean canUse() {
                return !isBeggarSleeping() && super.canUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !isBeggarSeated() && super.canUse();
            }
        });

    }

    private boolean isBeggarSeated() {
        return switch (gesture()) {
            case BEGGAR_SIT_BEG, BEGGAR_SIT_PLEAD, BEGGAR_SIT_SHIVER, BEGGAR_SIT_COUGH, BEGGAR_SIT_SIGN,
                 BEGGAR_SLEEP, BEGGAR_SLEEP_CURLED, BEGGAR_SLEEP_KNEES -> true;
            default -> false;
        };
    }

    private boolean isBeggarSleeping() {
        return switch (gesture()) {
            case BEGGAR_SLEEP, BEGGAR_SLEEP_CURLED, BEGGAR_SLEEP_KNEES -> true;
            default -> false;
        };
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel)) return;
        if (isRobber() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, IronsArtificeCompat.createRobberWeapon(random));
        }
        if (getPose() == Pose.SITTING) {
            setPose(Pose.STANDING);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide() && source.getEntity() instanceof Player attacker) {
            if (isRobber() && activeRobberyPlayer != null) {
                activeRobberyPlayer = null;
                DialogueNetworking.closeForNpc(this);
                setTarget(attacker);
            } else if (isBeggarSeated()) {
                startGesture(Gesture.IDLE, 0);
            }
        }
        return hurt;
    }

    public void markMuggingTarget(ServerPlayer player) {
        setRobber(true);
        setPersistenceRequired();
        getPersistentData().putUUID("MuggingTarget", player.getUUID());
    }

    private boolean acceptsVictim(ServerPlayer player) {
        var data = getPersistentData();
        return !hasStolenItems() && (!data.hasUUID("MuggingTarget")
            || data.getUUID("MuggingTarget").equals(player.getUUID()));
    }

    public boolean isRobberyOnCooldown(ServerPlayer player) {
        return level().getGameTime() < robberyCooldowns.getOrDefault(player.getUUID(), 0L);
    }

    private boolean triedTalking;

    public boolean isMugging(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
            && player.getUUID().equals(activeRobberyPlayer) && hasLineOfSight(player);
    }

    public String handleRobberyChoice(ServerPlayer player, int choice, int slot, ItemStack offered) {
        long now = level().getGameTime();
        if (choice == DialogueNetworking.ROBBERY_COMPLY) {
            var inventory = player.getInventory();
            if (slot < 0 || slot >= inventory.getContainerSize() || offered.isEmpty()) {
                return "dialogue.kingsrequiem.robbery.offer_changed";
            }
            ItemStack stack = inventory.getItem(slot);
            if (!ItemStack.isSameItemSameComponents(stack, offered)) {
                return "dialogue.kingsrequiem.robbery.offer_changed";
            }
            boolean poster = stack.is(ladysnake.mouthminigame.common.block.MouthBlocks.DESTRUA_PURSON.item().get());
            int demand = Math.min(30, (highestValue(player) + 2) / 3);
            boolean provisions = stack.is(Items.BREAD) || stack.is(Items.COOKED_BEEF)
                || stack.is(Items.IRON_INGOT) || stack.is(Items.GOLD_NUGGET);
            if (!poster && !provisions && itemValue(stack) < demand) {
                return "dialogue.kingsrequiem.robbery.offer_refused";
            }
            // The mugger reads and hands back the rallying poster so it can reach other recruits.
            ItemStack tribute = poster ? stack.copyWithCount(1) : inventory.removeItem(slot, 1);
            if (tribute.isEmpty()) return "dialogue.kingsrequiem.robbery.offer_changed";
            activeRobberyPlayer = null;
            robberyCooldowns.put(player.getUUID(), now + 2400L);
            startGesture(Gesture.IDLE, 0);
            level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.85F, 0.9F);
            if (poster) {
                ladysnake.mouthminigame.common.castle.PursonUprising.recruitMugger(player, this);
                return "dialogue.kingsrequiem.robbery.offer_poster";
            }
            stashStolenItem(tribute);
            fleeFrom(player);
            return "dialogue.kingsrequiem.robbery.comply_reply";
        }
        if (choice == DialogueNetworking.ROBBERY_TALK_DOWN) {
            if (triedTalking) return "dialogue.kingsrequiem.robbery.offer_refused";
            triedTalking = true;
            boolean persuaded = DialogueNetworking.friendship(player, this) >= 8
                || ladysnake.mouthminigame.common.compat.PixelGoreCompat.socialTier(player)
                    > ladysnake.mouthminigame.common.compat.PixelGoreCompat.socialTier(this)
                || random.nextInt(3) == 0;
            if (!persuaded) return "dialogue.kingsrequiem.robbery.counteroffer";
            activeRobberyPlayer = null;
            robberyCooldowns.put(player.getUUID(), now + 2400L);
            startGesture(Gesture.NOD, 20);
            Vec3 away = DefaultRandomPos.getPosAway(this, 10, 4, player.position());
            if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 0.95D);
            return "dialogue.kingsrequiem.robbery.talk_down_reply";
        }
        activeRobberyPlayer = null;
        robberyCooldowns.put(player.getUUID(), now + 800L);
        setTarget(player);
        return "dialogue.kingsrequiem.robbery.resist_reply";
    }

    public void onRobberyAborted(ServerPlayer player) {
        if (player == null || !isAlive()) return;
        if (player.getUUID().equals(activeRobberyPlayer)) {
            activeRobberyPlayer = null;
            robberyCooldowns.put(player.getUUID(), level().getGameTime() + 600L);
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()
                && distanceToSqr(player) <= 16 && hasLineOfSight(player)) {
                ItemStack stolen = takeMostValuable(player);
                if (!stolen.isEmpty()) {
                    stashStolenItem(stolen);
                    player.sendSystemMessage(Component.translatable("dialogue.kingsrequiem.robbery.snatch",
                        getDisplayName(), stolen.getHoverName()));
                    fleeFrom(player);
                    return;
                }
            }
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()) setTarget(player);
        }
    }

    public void abortRobberyByGuard() {
        activeRobberyPlayer = null;
        setTarget(null);
        getNavigation().stop();
        DialogueNetworking.closeForNpc(this);
        startGesture(Gesture.TREMBLE, 30);
    }

    private void fleeFrom(ServerPlayer player) {
        Vec3 away = DefaultRandomPos.getPosAway(this, 12, 5, player.position());
        if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 1.25D);
    }

    private static ItemStack takeMostValuable(ServerPlayer player) {
        var inventory = player.getInventory();
        int bestSlot = -1;
        int bestValue = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            int value = itemValue(stack);
            if (value > bestValue) {
                bestSlot = slot;
                bestValue = value;
            }
        }
        return bestSlot < 0 ? ItemStack.EMPTY : inventory.removeItem(bestSlot, 1);
    }

    private static int highestValue(ServerPlayer player) {
        int value = 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            value = Math.max(value, itemValue(inventory.getItem(slot)));
        }
        return value;
    }

    private static int itemValue(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int value = switch (stack.getRarity()) {
            case COMMON -> 1;
            case UNCOMMON -> 20;
            case RARE -> 45;
            case EPIC -> 80;
        };
        String item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (item.equals("netherite_block")) value += 105;
        else if (item.equals("diamond_block") || item.equals("emerald_block")) value += 75;
        else if (item.startsWith("netherite_")) value += 60;
        else if (item.equals("diamond") || item.equals("emerald") || item.startsWith("diamond_")) value += 28;
        else if (stack.is(Items.GOLD_INGOT) || stack.is(Items.IRON_INGOT)) value += 8;
        if (stack.isEnchanted()) value += 16;
        if (stack.isDamageableItem()) value += 12 * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
        return value;
    }

    private static final class BeggarSitGoal extends Goal {
        private final BeggarEntity beggar;
        private int stateTicks;
        private int standCooldown;

        private BeggarSitGoal(BeggarEntity beggar) {
            this.beggar = beggar;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return !beggar.isRobber()
                && beggar.getTarget() == null
                && !DialogueNetworking.isSpeaking(beggar)
                && beggar.onGround()
                && beggar.tickCount >= standCooldown;
        }

        @Override
        public boolean canContinueToUse() {
            return !beggar.isRobber()
                && beggar.getTarget() == null
                && !DialogueNetworking.isSpeaking(beggar)
                && stateTicks > 0;
        }

        @Override
        public void start() {
            beggar.getNavigation().stop();
            stateTicks = 260 + beggar.random.nextInt(340);
            pickPosture();
        }

        private void pickPosture() {
            boolean night = !beggar.level().isDay();
            boolean playerNear = beggar.level().hasNearbyAlivePlayer(
                beggar.getX(), beggar.getY(), beggar.getZ(), 7.0D);
            Gesture chosen;
            if (night && !playerNear) {
                chosen = SLEEP_VARIATIONS[(beggar.idleStyle() + beggar.random.nextInt(SLEEP_VARIATIONS.length))
                    % SLEEP_VARIATIONS.length];
            } else if (!playerNear && beggar.random.nextInt(3) == 0) {
                chosen = SLEEP_VARIATIONS[(beggar.idleStyle() + beggar.random.nextInt(SLEEP_VARIATIONS.length))
                    % SLEEP_VARIATIONS.length];
            } else {
                chosen = BEG_VARIATIONS[(beggar.idleStyle() + beggar.random.nextInt(BEG_VARIATIONS.length))
                    % BEG_VARIATIONS.length];
            }
            beggar.startGesture(chosen, 0);
        }

        @Override
        public void tick() {
            stateTicks--;
            beggar.getNavigation().stop();
            if (stateTicks % 90 == 0) {
                pickPosture();
            }
            if (!beggar.isBeggarSleeping()) {
                Player nearest = beggar.level().getNearestPlayer(beggar, 7.0D);
                if (nearest != null) {
                    beggar.getLookControl().setLookAt(nearest, 25.0F, 25.0F);
                }
            }
        }

        @Override
        public void stop() {
            if (beggar.isBeggarSeated()) {
                beggar.startGesture(Gesture.IDLE, 0);
            }
            standCooldown = beggar.tickCount + 80 + beggar.random.nextInt(120);
        }
    }

    private static final class RobberApproachGoal extends Goal {
        private final BeggarEntity robber;
        private ServerPlayer victim;
        private int waitTicks;
        private int nextScan;

        private RobberApproachGoal(BeggarEntity robber) {
            this.robber = robber;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!robber.isRobber() || !(robber.level() instanceof ServerLevel server)
                || robber.getTarget() != null || robber.tickCount < nextScan) {
                return false;
            }
            nextScan = robber.tickCount + 12;
            victim = server.getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && !CastleSecurity.isHidden(p)
                    && robber.acceptsVictim(p)
                    && !robber.isRobberyOnCooldown(p)
                    && !DialogueNetworking.isInDialogue(p)
                    && robber.distanceToSqr(p) <= 12.0D * 12.0D
                    && robber.hasLineOfSight(p))
                .stream()
                .min(java.util.Comparator.comparingDouble(robber::distanceToSqr))
                .orElse(null);
            return victim != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (!robber.isAlive() || !robber.isRobber() || robber.getTarget() != null
                || victim == null || !victim.isAlive() || victim.isCreative() || victim.isSpectator()) {
                return false;
            }
            if (robber.activeRobberyPlayer != null) {
                return robber.distanceToSqr(victim) <= 7.0D * 7.0D && waitTicks < 900;
            }
            return !robber.isRobberyOnCooldown(victim) && robber.distanceToSqr(victim) <= 16.0D * 16.0D;
        }

        @Override
        public void start() {
            waitTicks = 0;
            robber.startGesture(Gesture.IDLE, 0);
            robber.getNavigation().moveTo(victim, 1.18D);
        }

        @Override
        public void tick() {
            if (victim == null) return;
            robber.getLookControl().setLookAt(victim, 40.0F, 40.0F);
            if (robber.activeRobberyPlayer != null) {
                waitTicks++;
                robber.getNavigation().stop();
                faceVictim(victim);
                if (!DialogueNetworking.isSpeakingTo(robber, victim)) {
                    robber.onRobberyAborted(victim);
                }
                return;
            }

            double distSqr = robber.distanceToSqr(victim);
            if (distSqr <= 3.6D * 3.6D && robber.hasLineOfSight(victim)) {
                robber.getNavigation().stop();
                faceVictim(victim);
                robber.startGesture(Gesture.ROBBER_AIM, 0);
                robber.level().playSound(null, robber.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(),
                    SoundSource.HOSTILE, 0.9F, 0.85F);
                robber.activeRobberyPlayer = victim.getUUID();
                robber.triedTalking = false;
                DialogueNetworking.openRobbery(victim, robber);
                return;
            }

            if (robber.getNavigation().isDone() || robber.tickCount % 10 == 0) {
                robber.getNavigation().moveTo(victim, 1.18D);
            }
        }

        private void faceVictim(ServerPlayer player) {
            Vec3 delta = player.position().subtract(robber.position());
            float yaw = (float) (Mth.atan2(delta.z, delta.x) * (180.0D / Math.PI)) - 90.0F;
            robber.setYRot(yaw);
            robber.setYBodyRot(yaw);
            robber.setYHeadRot(yaw);
        }

        @Override
        public void stop() {
            if (robber.activeRobberyPlayer != null && victim != null && robber.getTarget() == null) {
                robber.onRobberyAborted(victim);
            }
            if (robber.gesture() == Gesture.ROBBER_AIM && robber.getTarget() == null) {
                robber.startGesture(Gesture.IDLE, 0);
            }
            victim = null;
            waitTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    private static final class RobberCombatGoal extends Goal {
        private final BeggarEntity robber;
        private int fireCooldown;
        private int meleeCooldown;

        private RobberCombatGoal(BeggarEntity robber) {
            this.robber = robber;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return robber.isRobber() && robber.getTarget() != null && robber.getTarget().isAlive();
        }

        @Override
        public void start() {
            fireCooldown = 10;
            meleeCooldown = 0;
            robber.startGesture(Gesture.ROBBER_AIM, 0);
        }

        @Override
        public void tick() {
            LivingEntity target = robber.getTarget();
            if (target == null || !(robber.level() instanceof ServerLevel server)) return;

            robber.getLookControl().setLookAt(target, 45.0F, 45.0F);
            double dist = robber.distanceTo(target);
            boolean hasLos = robber.hasLineOfSight(target);

            if (dist > 9.0D || !hasLos) {
                robber.getNavigation().moveTo(target, 1.2D);
            } else if (dist < 3.5D) {
                robber.getNavigation().stop();
                robber.getMoveControl().strafe(-0.3F, 0.2F);
            } else {
                robber.getNavigation().stop();
            }

            if (fireCooldown > 0) fireCooldown--;
            if (meleeCooldown > 0) meleeCooldown--;

            if (fireCooldown <= 0 && dist <= 16.0D && hasLos) {
                robber.startGesture(Gesture.ROBBER_AIM, 0);
                IronsArtificeCompat.fireRobberShot(server, robber, target);
                fireCooldown = 42;
            } else if (meleeCooldown <= 0 && dist <= 2.4D && hasLos) {
                robber.swing(InteractionHand.MAIN_HAND);
                robber.doHurtTarget(target);
                meleeCooldown = 18;
            }
        }

        @Override
        public void stop() {
            robber.getNavigation().stop();
            if (robber.gesture() == Gesture.ROBBER_AIM) robber.startGesture(Gesture.IDLE, 0);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }
}
