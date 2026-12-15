package ladysnake.mouthminigame.common.castle;

import ladysnake.mouthminigame.common.dialogue.PartnerHousehold;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A civilian who stays around a palace office, court or workshop. */
public final class BaalCitizen extends DialogueNpc {
    private BlockPos home;
    private BaalWorkshopGoal.Job job = BaalWorkshopGoal.Job.CITIZEN;

    public BaalCitizen(EntityType<? extends BaalCitizen> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
    }

    BlockPos home() {
        return home == null ? blockPosition() : home;
    }

    BaalWorkshopGoal.Job job() {
        return job;
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide() && !hasRestriction()) {
            home = home();
            restrictTo(home, job == BaalWorkshopGoal.Job.CITIZEN ? 9 : 5);
        }
        super.aiStep();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 6, 1.0, 1.2));
        goalSelector.addGoal(2, new LaborRestGoal());
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(3, new PartnerHousehold.TaskGoal(this));
        goalSelector.addGoal(4, new BaalWorkshopGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72, 0.001F));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 5));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("CitizenHome", home.asLong());
        tag.putString("WorkshopJob", job.id);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = tag.contains("CitizenHome", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("CitizenHome")) : null;
        job = BaalWorkshopGoal.Job.fromId(tag.getString("WorkshopJob"));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return super.mobInteract(player, hand);
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (!level().isClientSide()) {
            player.displayClientMessage(Component.translatable("entity.kingsrequiem.baal_citizen." + job.id), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }
}
