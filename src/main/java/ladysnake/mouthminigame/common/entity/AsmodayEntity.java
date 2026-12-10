package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.instance.SingletonAnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Asmoday entity from the /asmodeus finale. It loops the squirm animation and
 * switches to hold_out when the player sneaks and right clicks it.
 */
public class AsmodayEntity extends Entity implements GeoEntity {
    private static final Logger LOGGER = LoggerFactory.getLogger(AsmodayEntity.class);
    private static final EntityDataAccessor<Boolean> DATA_HOLD_OUT =
        SynchedEntityData.defineId(AsmodayEntity.class, EntityDataSerializers.BOOLEAN);

    private final SingletonAnimatableInstanceCache animatableCache = new SingletonAnimatableInstanceCache(this);
    private AnimationController<AsmodayEntity> controller;
    private boolean lastHoldState;

    public AsmodayEntity(EntityType<? extends AsmodayEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        this.controller = new AnimationController<>(this, "asmoday", 2, state -> PlayState.CONTINUE);
        this.controller.triggerableAnim("hold_out", RawAnimation.begin().thenPlayAndHold("hold_out"));
        this.controller.setAnimation(RawAnimation.begin().thenLoop("squirm"));
        this.lastHoldState = this.entityData.get(DATA_HOLD_OUT);
        registrar.add(this.controller);
        LOGGER.info("[Asmoday] registerControllers client={} id={} pos={} tick={} hold={} current={} state={}",
            this.level().isClientSide(), this.getId(), this.position(), this.tickCount, this.lastHoldState,
            this.controller.getCurrentAnimation(), this.controller.getAnimationState());
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableCache;
    }

    @Override
    public double getTick(Object id) {
        return this.tickCount;
    }

    @Override
    public void tick() {
        super.tick();
        boolean hold = this.entityData.get(DATA_HOLD_OUT);
        if (hold != this.lastHoldState) {
            this.lastHoldState = hold;
            this.triggerAnim("asmoday", hold ? "hold_out" : "squirm");
            LOGGER.info("[Asmoday] {} -> {} tick={}", this.level().isClientSide() ? "client" : "server", hold ? "hold_out" : "squirm", this.tickCount);
        }
        if (this.tickCount % 20 == 0) {
            LOGGER.info("[Asmoday] id={} pos={} tick={} client={} hold={} current={} state={}", this.getId(), this.position(),
                this.tickCount, this.level().isClientSide(), hold,
                this.controller == null ? "none" : this.controller.getCurrentAnimation(),
                this.controller == null ? "none" : this.controller.getAnimationState());
        }
    }

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public InteractionResult interactAt(Player player, Vec3 hitVec, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            if (player.isShiftKeyDown()) {
                this.entityData.set(DATA_HOLD_OUT, !this.entityData.get(DATA_HOLD_OUT));
            } else {
                DialogueNetworking.open(serverPlayer, this);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_HOLD_OUT, false);
    }
}