package ladysnake.mouthminigame.common.castle;

import java.util.Comparator;
import java.util.EnumSet;

import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.entity.BeggarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class NpcDailyLife extends Goal {
    private final DialogueNpc npc;
    private DialogueNpc partner;
    private BlockPos site;
    private BlockPos standAt;
    private int nextTry;
    private int ends;
    private boolean arrived;

    NpcDailyLife(DialogueNpc npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private static boolean available(DialogueNpc npc) {
        return npc.canChatter() && npc.gesture() == DialogueNpc.Gesture.IDLE && !npc.hasThroneDuty()
            && !npc.isBaby() && !PursonUprising.isRecruited(npc) && !npc.hasStolenItems()
            && (!(npc instanceof BeggarEntity beggar) || !beggar.isRobber());
    }

    @Override
    public boolean canUse() {
        if (!(npc.level() instanceof ServerLevel level) || npc.tickCount < nextTry) return false;
        nextTry = npc.tickCount + 240 + npc.getRandom().nextInt(300);
        if (!available(npc)) return false;
        if (npc instanceof BeggarEntity && npc.getRandom().nextBoolean() && findSite(level)) return true;
        partner = level.getEntitiesOfClass(DialogueNpc.class, npc.getBoundingBox().inflate(5),
                other -> other != npc && available(other) && npc.hasLineOfSight(other))
            .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
        return partner != null;
    }

    private boolean findSite(ServerLevel level) {
        for (BlockPos pos : BlockPos.withinManhattan(npc.blockPosition(), 5, 2, 5)) {
            var state = level.getBlockState(pos);
            if (!state.is(MouthBlocks.BURN_BARREL.get()) && !state.is(MouthBlocks.MILK_CRATE_SEAT.get())
                && !state.is(MouthBlocks.BEGGAR_SIGN.get()) && !state.is(Blocks.CAMPFIRE)
                && !state.is(Blocks.WATER_CAULDRON)) continue;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos spot = pos.relative(direction);
                if (level.getBlockState(spot).isAir() && level.getBlockState(spot.above()).isAir()
                    && level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)
                    && npc.getNavigation().createPath(spot, 0) != null) {
                    site = pos.immutable();
                    standAt = spot;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void start() {
        arrived = false;
        ends = npc.tickCount + 100;
        if (partner == null) {
            npc.getNavigation().moveTo(standAt.getX() + 0.5, standAt.getY(), standAt.getZ() + 0.5, 0.8);
        } else {
            npc.getNavigation().stop();
            partner.getNavigation().stop();
            partner.getLookControl().setLookAt(npc);
            int topic = npc.getRandom().nextInt(3);
            DialogueNpc.Gesture opening = switch (topic) {
                case 0 -> DialogueNpc.Gesture.POINT;
                case 1 -> DialogueNpc.Gesture.WATCH_SKY;
                default -> DialogueNpc.Gesture.NOD;
            };
            npc.startGesture(opening, 36);
            partner.startGesture(topic == 1 ? DialogueNpc.Gesture.WATCH_SKY : DialogueNpc.Gesture.NOD, 34);
            ends = npc.tickCount + 38;
            String line = "daily.exchange." + topic;
            var level = (ServerLevel) npc.level();
            for (var listener : level.getPlayers(player -> player.distanceToSqr(npc) <= 49
                    && !DialogueNetworking.isInDialogue(player) && player.hasLineOfSight(npc))) {
                listener.sendSystemMessage(Component.translatable("dialogue.kingsrequiem.chatter.message",
                    npc.getDisplayName(), Component.translatable("dialogue.kingsrequiem." + line)));
                listener.sendSystemMessage(Component.translatable("dialogue.kingsrequiem.chatter.message",
                    partner.getDisplayName(), Component.translatable("dialogue.kingsrequiem." + line + ".reply")));
            }
        }
    }

    @Override
    public boolean canContinueToUse() {
        return npc.tickCount < ends && npc.getTarget() == null && !DialogueNetworking.isSpeaking(npc)
            && (partner == null || partner.isAlive() && partner.getTarget() == null && npc.distanceToSqr(partner) <= 36);
    }

    @Override
    public void tick() {
        if (partner != null) {
            npc.getLookControl().setLookAt(partner);
            partner.getLookControl().setLookAt(npc);
            return;
        }
        npc.getLookControl().setLookAt(site.getX() + 0.5, site.getY() + 0.5, site.getZ() + 0.5);
        if (!arrived && npc.distanceToSqr(Vec3.atBottomCenterOf(standAt)) < 1.5) {
            arrived = true;
            npc.getNavigation().stop();
            var state = npc.level().getBlockState(site);
            var gesture = state.is(MouthBlocks.MILK_CRATE_SEAT.get()) ? DialogueNpc.Gesture.BEGGAR_SIT_BEG
                : state.is(MouthBlocks.BEGGAR_SIGN.get()) ? DialogueNpc.Gesture.POINT
                : state.is(Blocks.WATER_CAULDRON) ? DialogueNpc.Gesture.DRINK : DialogueNpc.Gesture.TEND;
            npc.startGesture(gesture, 60);
            ends = npc.tickCount + 60;
        }
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
        partner = null;
        site = null;
        standAt = null;
    }
}
