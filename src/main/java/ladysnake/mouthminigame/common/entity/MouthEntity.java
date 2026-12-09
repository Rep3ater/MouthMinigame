package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Freestanding, non-moving mouth interior. The upper jaw is static and the lower jaw is
 * interpolated between the exported closed/open poses. There is no AI or pathfinding.
 */
public class MouthEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_JAW_OPEN =
        SynchedEntityData.defineId(MouthEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_MOUTH_SCALE =
        SynchedEntityData.defineId(MouthEntity.class, EntityDataSerializers.FLOAT);
    private static final int OPEN_TRANSITION_TICKS = 28;
    private static final int CLOSE_TRANSITION_TICKS = 14;

    private float jawStart = 1.0F;
    private float jawTarget = 1.0F;
    private float jawCurrent = 1.0F;
    private int animTicks = 0;
    private int animDuration = OPEN_TRANSITION_TICKS;
    private boolean closing = false;
    private boolean pendingCloseImpactSound = false;
    private boolean autoAnimate = false;

    private float prevClientJawOpen = 1.0F;
    private float clientJawOpen = 1.0F;

    public MouthEntity(EntityType<? extends MouthEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_JAW_OPEN, 1.0F);
        builder.define(DATA_MOUTH_SCALE, 1.0F);
    }

    public float getMouthScale() {
        return this.entityData.get(DATA_MOUTH_SCALE);
    }

    public void setMouthScale(float scale) {
        this.entityData.set(DATA_MOUTH_SCALE, Mth.clamp(scale, 0.1F, 4.0F));
    }

    public float getJawOpen() {
        return this.entityData.get(DATA_JAW_OPEN);
    }

    public float getRenderJawOpen(float partialTick) {
        return Mth.lerp(partialTick, this.prevClientJawOpen, this.clientJawOpen);
    }

    /**
     * Smoothly animates the jaw opening toward {@code open} (0 = closed, 1 = fully open).
     * Opening is smooth and deliberate; closing accelerates heavily into an impact slam.
     */
    public void setJawOpen(float open) {
        float clamped = Mth.clamp(open, 0.0F, 1.0F);
        this.autoAnimate = false;
        this.jawStart = this.jawCurrent;
        this.jawTarget = clamped;
        this.animTicks = 0;
        if (Math.abs(this.jawTarget - this.jawStart) < 1.0E-4F) {
            this.closing = false;
            this.pendingCloseImpactSound = false;
            this.animDuration = 1;
            this.jawCurrent = this.jawTarget;
            this.entityData.set(DATA_JAW_OPEN, this.jawCurrent);
        } else {
            boolean isClosing = clamped < this.jawCurrent;
            this.closing = isClosing;
            int baseTicks = isClosing ? CLOSE_TRANSITION_TICKS : OPEN_TRANSITION_TICKS;
            this.animDuration = Math.max(1, Math.round(Math.abs(this.jawTarget - this.jawStart) * baseTicks));
            if (!this.level().isClientSide()) {
                if (isClosing) {
                    this.pendingCloseImpactSound = true;
                } else {
                    this.pendingCloseImpactSound = false;
                    this.level().playSound(
                        null,
                        this.getX(),
                        this.getY() + 6.0,
                        this.getZ(),
                        MouthSoundEvents.ENTITY_MOUTH_OPEN.get(),
                        SoundSource.HOSTILE,
                        2.2F,
                        0.72F + this.random.nextFloat() * 0.1F
                    );
                }
            }
        }
    }

    public void setJawOpenImmediate(float open) {
        float clamped = Mth.clamp(open, 0.0F, 1.0F);
        this.autoAnimate = false;
        this.closing = false;
        this.pendingCloseImpactSound = false;
        this.jawStart = clamped;
        this.jawTarget = clamped;
        this.jawCurrent = clamped;
        this.animTicks = 0;
        this.animDuration = OPEN_TRANSITION_TICKS;
        this.prevClientJawOpen = clamped;
        this.clientJawOpen = clamped;
        this.entityData.set(DATA_JAW_OPEN, clamped);
    }

    public boolean isAutoAnimating() {
        return this.autoAnimate;
    }

    public void setAutoAnimating(boolean autoAnimate) {
        this.autoAnimate = autoAnimate;
        if (!autoAnimate) {
            this.closing = false;
            this.pendingCloseImpactSound = false;
            this.jawStart = this.jawCurrent;
            this.jawTarget = this.jawCurrent;
            this.animTicks = 0;
            this.entityData.set(DATA_JAW_OPEN, this.jawCurrent);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.prevClientJawOpen = this.clientJawOpen;
            this.clientJawOpen = this.getJawOpen();
            return;
        }
        if (this.autoAnimate) {
            double cycle = (this.tickCount % 120) / 120.0;
            float wave = (float) Math.sin(cycle * Math.PI * 2.0);
            this.jawCurrent = Mth.clamp(0.5F + 0.5F * wave, 0.0F, 1.0F);
            this.jawTarget = this.jawCurrent;
        } else if (this.animTicks < this.animDuration) {
            this.animTicks++;
            float t = (float) this.animTicks / (float) this.animDuration;
            float eased = this.closing
                ? t * t * t * t
                : t * t * (3.0F - 2.0F * t);
            this.jawCurrent = Mth.lerp(eased, this.jawStart, this.jawTarget);
            if (this.animTicks >= this.animDuration && this.pendingCloseImpactSound) {
                this.pendingCloseImpactSound = false;
                this.level().playSound(
                    null,
                    this.getX(),
                    this.getY() + 6.0,
                    this.getZ(),
                    MouthSoundEvents.ENTITY_MOUTH_CLOSE_IMPACT.get(),
                    SoundSource.HOSTILE,
                    2.8F,
                    0.78F + this.random.nextFloat() * 0.08F
                );
            }
        } else {
            this.jawCurrent = this.jawTarget;
        }
        this.entityData.set(DATA_JAW_OPEN, this.jawCurrent);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("JawOpen", this.jawCurrent);
        tag.putFloat("JawTarget", this.jawTarget);
        tag.putFloat("MouthScale", this.getMouthScale());
        tag.putBoolean("AutoAnimate", this.autoAnimate);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        float savedOpen = tag.contains("JawOpen") ? Mth.clamp(tag.getFloat("JawOpen"), 0.0F, 1.0F) : 1.0F;
        float savedTarget = tag.contains("JawTarget") ? Mth.clamp(tag.getFloat("JawTarget"), 0.0F, 1.0F) : savedOpen;
        this.setJawOpenImmediate(savedOpen);
        if (Math.abs(savedTarget - savedOpen) >= 1.0E-4F) {
            this.setJawOpen(savedTarget);
        }
        if (tag.contains("MouthScale")) {
            this.setMouthScale(tag.getFloat("MouthScale"));
        }
        if (tag.contains("AutoAnimate")) {
            this.autoAnimate = tag.getBoolean("AutoAnimate");
        }
    }
}