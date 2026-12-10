package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.common.block.MouthBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A filled shot glass sliding along the floor toward {@link #TARGET}. Both sides compute
 * the position from the synced start/target and the tick count, so the motion is smooth
 * without relying on server position packets. On arrival the server places the block.
 */
public class SlidingShotEntity extends Entity {
    public static final int SLIDE_TICKS = 14;

    private static final EntityDataAccessor<Vector3f> START =
        SynchedEntityData.defineId(SlidingShotEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<BlockPos> TARGET =
        SynchedEntityData.defineId(SlidingShotEntity.class, EntityDataSerializers.BLOCK_POS);

    public SlidingShotEntity(EntityType<? extends SlidingShotEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static SlidingShotEntity create(Level level, Vec3 start, BlockPos target) {
        SlidingShotEntity entity = new SlidingShotEntity(MouthEntities.SLIDING_SHOT.get(), level);
        entity.entityData.set(START, start.toVector3f());
        entity.entityData.set(TARGET, target);
        entity.setPos(start);
        return entity;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(START, new Vector3f());
        builder.define(TARGET, BlockPos.ZERO);
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 start = new Vec3(entityData.get(START));
        BlockPos target = entityData.get(TARGET);
        Vec3 end = Vec3.atBottomCenterOf(target);

        float t = Math.min(1.0F, tickCount / (float) SLIDE_TICKS);
        float eased = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t); // ease-out cubic
        setPos(start.lerp(end, eased));

        Level level = level();
        if (level.isClientSide) {
            if (t < 1.0F && tickCount % 2 == 0) {
                level.addParticle(ParticleTypes.CLOUD, getX(), getY() + 0.02, getZ(), 0, 0.01, 0);
            }
            return;
        }

        if (tickCount >= SLIDE_TICKS) {
            if (level.getBlockState(target).canBeReplaced()) {
                level.setBlockAndUpdate(target, MouthBlocks.VODKA_SHOT.get().defaultBlockState());
                level.playSound(null, target, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 1.0F, 1.4F);
            } else {
                spawnAtLocation(MouthBlocks.VODKA_SHOT_ITEM.get());
            }
            discard();
        }
    }

    /** Ignore server position updates; the client computes the path itself. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {}

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
