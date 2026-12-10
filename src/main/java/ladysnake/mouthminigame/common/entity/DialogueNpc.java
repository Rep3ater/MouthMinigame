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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import java.util.EnumSet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class DialogueNpc extends PathfinderMob {
    private static final EntityDataAccessor<Integer> GESTURE =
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

    public enum Gesture { IDLE, NOD, POINT, TRUMPET, DRINK }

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
        builder.define(SKIN, "");
    }

    public Gesture gesture() {
        return Gesture.values()[entityData.get(GESTURE)];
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("NpcSkin")) entityData.set(SKIN, tag.getString("NpcSkin"));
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
        if (gesture() == Gesture.TRUMPET || gesture() == Gesture.DRINK) return;
        startGesture(tone == Tone.HOSTILE ? Gesture.POINT : Gesture.NOD, 18);
    }

    private void startGesture(Gesture gesture, int ticks) {
        entityData.set(GESTURE, gesture.ordinal());
        gestureTicks = ticks;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;
        rememberHome();
        if (getType() == MouthEntities.KNIGHT.get() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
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
        if (getType() != MouthEntities.MAID.get() && getType() != MouthEntities.KNIGHT.get()) return;
        if (getPersistentData().contains(HOME_X)) return;
        BlockPos spawn = blockPosition();
        getPersistentData().putInt(HOME_X, spawn.getX());
        getPersistentData().putInt(HOME_Y, spawn.getY());
        getPersistentData().putInt(HOME_Z, spawn.getZ());
        restrictTo(spawn, 32);
    }

    private BlockPos homePosition() {
        var data = getPersistentData();
        return data.contains(HOME_X)
            ? new BlockPos(data.getInt(HOME_X), data.getInt(HOME_Y), data.getInt(HOME_Z))
            : blockPosition();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));

        if (getType() == MouthEntities.KNIGHT.get()) {
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Monster.class, true));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true));
            goalSelector.addGoal(3, new ReturnHomeGoal(this, false));
        } else if (getType() == MouthEntities.MAID.get()) {
            goalSelector.addGoal(2, new ReturnHomeGoal(this, true));
            goalSelector.addGoal(3, new RandomStrollGoal(this, 0.9D, 80));
            goalSelector.addGoal(4, new MaidBrushGoal(this));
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
            if (onlyAtNight && npc.level().isDay()) return false;
            if (!onlyAtNight && npc.getTarget() != null && npc.getTarget().isAlive()) return false;
            BlockPos home = npc.homePosition();
            return npc.distanceToSqr(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D) > 4.0D;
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
        }
    }

    private static final class MaidBrushGoal extends Goal {
        private final DialogueNpc maid;
        private BlockPos brushedBlock;
        private int remaining;
        private int particleCooldown;
        private ItemStack previousItem = ItemStack.EMPTY;

        private MaidBrushGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!maid.level().isDay() || maid.getTarget() != null
                || maid.getRandom().nextInt(100) != 0) return false;
            Vec3 look = maid.getLookAngle();
            for (int distance = 1; distance <= 3; distance++) {
                BlockPos candidate = BlockPos.containing(
                    maid.getX() + look.x * distance,
                    maid.getEyeY() - 0.15D,
                    maid.getZ() + look.z * distance);
                var state = maid.level().getBlockState(candidate);
                if (!state.isAir() && state.getFluidState().isEmpty()) {
                    brushedBlock = candidate;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return remaining > 0 && maid.level().isDay() && maid.getTarget() == null;
        }

        @Override
        public void start() {
            previousItem = maid.getMainHandItem().copy();
            maid.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BRUSH));
            remaining = 50;
            particleCooldown = 0;
            maid.swing(InteractionHand.MAIN_HAND);
        }

        @Override
        public void tick() {
            remaining--;
            if (--particleCooldown > 0) return;
            particleCooldown = 8;
            maid.swing(InteractionHand.MAIN_HAND);
            if (maid.level() instanceof ServerLevel server && brushedBlock != null) {
                var state = server.getBlockState(brushedBlock);
                if (!state.isAir()) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        brushedBlock.getX() + 0.5D, brushedBlock.getY() + 0.55D, brushedBlock.getZ() + 0.5D,
                        5, 0.22D, 0.18D, 0.22D, 0.04D);
                }
            }
        }

        @Override
        public void stop() {
            maid.setItemSlot(EquipmentSlot.MAINHAND, previousItem);
            brushedBlock = null;
            remaining = 0;
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer && DialogueNetworking.canTalk(player, this)) {
            lookAt(Anchor.EYES, player.getEyePosition());
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
            DialogueNetworking.open(serverPlayer, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }
}
