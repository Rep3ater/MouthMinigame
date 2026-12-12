package ladysnake.mouthminigame.common.entity.pvp;

import java.util.UUID;

import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.item.QuizPaperItem;
import ladysnake.mouthminigame.common.quiz.PaperOpenPayload;
import ladysnake.mouthminigame.common.quiz.QuizPaper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * A physical paper floating in front of a PvP mob. Right-clicking opens the answer GUI;
 * attacking it destroys the paper and starts the fight with the mob.
 */
public class PaperEntity extends Entity {
    @Nullable
    private UUID ownerMobUuid;
    @Nullable
    private AbstractPvpPlayerMob ownerMob;

    public PaperEntity(EntityType<? extends PaperEntity> entityType, Level level) {
        super(entityType, level);
    }

    public static PaperEntity spawn(Level level, AbstractPvpPlayerMob mob, double x, double y, double z) {
        PaperEntity paper = new PaperEntity(MouthEntities.PAPER.get(), level);
        paper.setItem(mob.getPaper().createItem());
        paper.setOwnerMob(mob);
        paper.setPos(x, y, z);
        return paper;
    }

    public void setOwnerMob(AbstractPvpPlayerMob mob) {
        this.ownerMob = mob;
        this.ownerMobUuid = mob.getUUID();
    }

    @Nullable
    public AbstractPvpPlayerMob getOwnerMob() {
        if (this.ownerMob != null && !this.ownerMob.isRemoved()
            && this.ownerMobUuid != null && this.ownerMob.getUUID().equals(this.ownerMobUuid)) {
            return this.ownerMob;
        }
        this.ownerMob = null;
        if (this.ownerMobUuid == null) {
            return null;
        }
        for (AbstractPvpPlayerMob mob : this.level().getEntitiesOfClass(
            AbstractPvpPlayerMob.class,
            this.getBoundingBox().inflate(64.0D)
        )) {
            if (mob.getUUID().equals(this.ownerMobUuid)) {
                this.ownerMob = mob;
                break;
            }
        }
        return this.ownerMob;
    }

    public QuizPaper getPaper() {
        ItemStack stack = this.getItem();
        return stack.getItem() instanceof QuizPaperItem item ? item.getPaper() : null;
    }

    public ItemStack getItem() {
        return this.entityData.get(DATA_ITEM);
    }

    public void setItem(ItemStack stack) {
        this.entityData.set(DATA_ITEM, stack);
    }

    private static final net.minecraft.network.syncher.EntityDataAccessor<ItemStack> DATA_ITEM =
        net.minecraft.network.syncher.SynchedEntityData.defineId(PaperEntity.class, net.minecraft.network.syncher.EntityDataSerializers.ITEM_STACK);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ITEM, ItemStack.EMPTY);
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    @Override
    public InteractionResult interactAt(Player player, Vec3 hitVec, InteractionHand hand) {
        if (this.level().isClientSide) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        QuizPaper paper = this.getPaper();
        AbstractPvpPlayerMob mob = this.getOwnerMob();
        if (paper == null || mob == null || mob.isFightStarted()) {
            return InteractionResult.PASS;
        }
        PacketDistributor.sendToPlayer(serverPlayer, new PaperOpenPayload(mob.getId(), paper.ordinal()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && source.getEntity() instanceof Player player
            && source.is(DamageTypeTags.IS_PLAYER_ATTACK)) {
            AbstractPvpPlayerMob mob = this.getOwnerMob();
            if (mob != null) {
                mob.startFight(player);
            }
        }
        this.discard();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        AbstractPvpPlayerMob mob = this.getOwnerMob();
        if (mob == null || !mob.isAlive()) {
            this.discard();
            return;
        }
        this.setPos(
            mob.getX() + 0.8D,
            mob.getY() + 1.2D,
            mob.getZ()
        );
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.ownerMobUuid != null) {
            tag.putUUID("OwnerMob", this.ownerMobUuid);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.ownerMob = null;
        this.ownerMobUuid = tag.hasUUID("OwnerMob") ? tag.getUUID("OwnerMob") : null;
    }
}