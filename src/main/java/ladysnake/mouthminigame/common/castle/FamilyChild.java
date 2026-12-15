package ladysnake.mouthminigame.common.castle;

import java.util.EnumSet;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class FamilyChild extends DialogueNpc {
    private UUID motherId;
    private UUID coParentId;

    public FamilyChild(EntityType<? extends FamilyChild> type, Level level) {
        super(type, level);
    }

    void setParents(DialogueNpc mother, UUID coParent) {
        motherId = mother.getUUID();
        coParentId = coParent;
        setSkin(mother.familySkin());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FollowParentGoal());
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 5));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        // Let vanilla item interactions (including name tags) handle the child.
        return InteractionResult.PASS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (motherId != null) tag.putUUID("Mother", motherId);
        if (coParentId != null) tag.putUUID("CoParent", coParentId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        motherId = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
        coParentId = tag.hasUUID("CoParent") ? tag.getUUID("CoParent") : null;
    }

    private final class FollowParentGoal extends Goal {
        private LivingEntity parent;
        private int nextPath;

        private FollowParentGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!(level() instanceof ServerLevel server)) return false;
            if (motherId != null && server.getEntity(motherId) instanceof DialogueNpc mother
                && mother.isAlive() && distanceToSqr(mother) <= 144) {
                parent = mother;
            } else {
                parent = coParentId == null ? null : server.getPlayerByUUID(coParentId);
            }
            return canContinueToUse() && distanceToSqr(parent) >= 9;
        }

        @Override
        public boolean canContinueToUse() {
            return parent != null && parent.isAlive() && !parent.isSpectator() && parent.level() == level()
                && distanceToSqr(parent) > 2.25 && distanceToSqr(parent) <= 144;
        }

        @Override
        public void start() {
            nextPath = 0;
        }

        @Override
        public void tick() {
            getLookControl().setLookAt(parent);
            if (--nextPath <= 0) {
                nextPath = adjustedTickDelay(10);
                getNavigation().moveTo(parent, 0.9);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            parent = null;
        }
    }
}
