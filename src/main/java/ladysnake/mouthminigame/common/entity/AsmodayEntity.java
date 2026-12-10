package ladysnake.mouthminigame.common.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
    private static final RawAnimation SQUIRM = RawAnimation.begin().thenLoop("squirm");
    private static final RawAnimation EXTEND = RawAnimation.begin().thenPlayAndHold("hold_out");
    private final AnimatableInstanceCache animations = new SingletonAnimatableInstanceCache(this);

    public AsmodayEntity(EntityType<? extends AsmodayEntity> type, Level level) {
        super(type, level);
        refreshDimensions();
    }

    public boolean isFinaleForm() {
        return entityData != null && entityData.get(FINALE);
    }

    public void setFinaleForm(boolean value) {
        entityData.set(FINALE, value);
        setNoAi(value);
        setNoGravity(value);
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
        if (!isFinaleForm() || !player.isShiftKeyDown() || hand != InteractionHand.MAIN_HAND) {
            return super.interactAt(player, hit, hand);
        }
        if (!level().isClientSide()) entityData.set(HOLD_OUT, !entityData.get(HOLD_OUT));
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FINALE, false);
        builder.define(HOLD_OUT, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("FinaleForm", isFinaleForm());
        tag.putBoolean("HoldOut", entityData.get(HOLD_OUT));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setFinaleForm(tag.getBoolean("FinaleForm"));
        entityData.set(HOLD_OUT, tag.getBoolean("HoldOut"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<>(this, "asmoday", 2,
            state -> state.setAndContinue(entityData.get(HOLD_OUT) ? EXTEND : SQUIRM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animations;
    }
}
