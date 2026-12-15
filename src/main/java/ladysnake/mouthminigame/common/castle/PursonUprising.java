package ladysnake.mouthminigame.common.castle;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.UUID;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.entity.BeggarEntity;
import ladysnake.mouthminigame.common.entity.PursonEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class PursonUprising {
    private static final String RECRUITER = "PursonRecruiter";
    private static final String LEADER = "PursonUprisingLeader";
    private static final String BOSS = "PursonUprisingBoss";
    private static final String ESCORT = "PursonEscortGuard";
    private static final String ESCORT_PLAYER = "PursonEscortPlayer";
    private static final String ESCORT_BOSS = "PursonEscortBoss";
    private static final String ESCORT_UNTIL = "PursonEscortUntil";
    private static final String MUSTERED = "PursonUprisingMustered";
    private static final double MUSTER_RANGE = 26;
    private static final int REQUIRED_STRENGTH = 50;

    private PursonUprising() {}

    public static boolean offer(ServerPlayer player, DialogueNpc npc, int relation) {
        if (npc instanceof PursonEntity purson) {
            challenge(player, purson);
            return true;
        }
        boolean beggar = npc instanceof BeggarEntity homeless && !homeless.isRobber();
        CastleReign.Court court = CastleReign.get(player.serverLevel()).courtAt(npc.blockPosition());
        boolean staff = (npc.isKnight() || npc.isMaid()) && court != null && court.ruler.equals(player.getUUID());
        if (!beggar && !staff) return false;

        if (npc.getPersistentData().hasUUID(RECRUITER)) {
            say(player, npc, recruitedBy(npc, player.getUUID()) ? "already_joined" : "other_leader");
        } else if (relation > 10 || staff) {
            recruit(player, npc, beggar);
            say(player, npc, "joined");
        } else if (npc.getRandom().nextInt(3) == 0 && callGuards(player, npc)) {
            say(player, npc, "reported");
        } else {
            npc.startGesture(DialogueNpc.Gesture.TREMBLE, 40);
            say(player, npc, npc.getRandom().nextBoolean() ? "leave" : "afraid");
        }
        return true;
    }

    public static void recruitMugger(ServerPlayer player, BeggarEntity mugger) {
        mugger.setRobber(false);
        recruit(player, mugger, true);
    }

    private static void recruit(ServerPlayer player, DialogueNpc npc, boolean punkOutfit) {
        npc.getPersistentData().putUUID(RECRUITER, player.getUUID());
        npc.setTarget(null);
        npc.setPose(Pose.STANDING);
        npc.startGesture(DialogueNpc.Gesture.IDLE, 0);
        npc.setPersistenceRequired();
        if (punkOutfit) {
            npc.setSkin(MouthMinigameMod.id("textures/entity/fresh_moves/beggar_punk_"
                + (npc.isFemale() ? "female" : "male") + ".png"));
        }
    }

    private static void say(ServerPlayer player, DialogueNpc npc, String line) {
        player.sendSystemMessage(Component.translatable("dialogue.kingsrequiem.uprising." + line, npc.getDisplayName()));
    }

    private static boolean callGuards(ServerPlayer player, DialogueNpc witness) {
        if (player.getPersistentData().hasUUID(ESCORT)) return true;
        PursonEntity boss = CastleSecurity.findNearbyPurson(witness, 96);
        if (boss == null) return false;
        DialogueNpc guard = player.serverLevel().getEntitiesOfClass(DialogueNpc.class,
                witness.getBoundingBox().inflate(20), npc -> npc.isAlive() && npc.isKnight()
                    && !isRecruited(npc) && !npc.getPersistentData().hasUUID(ESCORT_PLAYER))
            .stream().min(Comparator.comparingDouble(witness::distanceToSqr)).orElse(null);
        if (guard == null) return false;
        var pending = player.getPersistentData();
        guard.getPersistentData().putUUID(ESCORT_PLAYER, player.getUUID());
        pending.putUUID(ESCORT, guard.getUUID());
        pending.putUUID(ESCORT_BOSS, boss.getUUID());
        pending.putLong(ESCORT_UNTIL, player.level().getGameTime() + 2400);
        say(player, guard, "escort");
        return true;
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        var pending = player.getPersistentData();
        if (!player.isAlive() || !pending.hasUUID(ESCORT)) return;
        ServerLevel level = player.serverLevel();
        if (pending.getLong(ESCORT_UNTIL) < level.getGameTime()
            || !(level.getEntity(pending.getUUID(ESCORT)) instanceof DialogueNpc guard) || !guard.isAlive()
            || !(level.getEntity(pending.getUUID(ESCORT_BOSS)) instanceof PursonEntity boss) || !boss.isAlive()) {
            pending.remove(ESCORT);
            return;
        }
        if (player.distanceToSqr(boss) <= 64 && player.hasLineOfSight(boss)) {
            pending.remove(ESCORT);
            guard.getPersistentData().remove(ESCORT_PLAYER);
            challenge(player, boss);
            return;
        }
    }

    public static final class EscortGoal extends Goal {
        private final DialogueNpc guard;
        private ServerPlayer player;
        private PursonEntity boss;

        public EscortGoal(DialogueNpc guard) {
            this.guard = guard;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            var data = guard.getPersistentData();
            if (!data.hasUUID(ESCORT_PLAYER) || !(guard.level() instanceof ServerLevel level)) return false;
            if (level.getPlayerByUUID(data.getUUID(ESCORT_PLAYER)) instanceof ServerPlayer suspect
                && suspect.isAlive() && suspect.getPersistentData().hasUUID(ESCORT)
                && suspect.getPersistentData().getUUID(ESCORT).equals(guard.getUUID())
                && suspect.getPersistentData().hasUUID(ESCORT_BOSS)
                && level.getEntity(suspect.getPersistentData().getUUID(ESCORT_BOSS)) instanceof PursonEntity purson
                && purson.isAlive() && suspect.getPersistentData().getLong(ESCORT_UNTIL) >= level.getGameTime()) {
                player = suspect;
                boss = purson;
                return true;
            }
            data.remove(ESCORT_PLAYER);
            return false;
        }

        @Override
        public void tick() {
            guard.setTarget(null);
            if (guard.distanceToSqr(player) > 100) {
                guard.getNavigation().stop();
                guard.getLookControl().setLookAt(player);
            } else {
                guard.getNavigation().moveTo(boss, 1.0);
                guard.getLookControl().setLookAt(boss);
            }
        }

        @Override
        public void stop() {
            guard.getNavigation().stop();
            player = null;
            boss = null;
        }
    }

    private static void challenge(ServerPlayer player, PursonEntity boss) {
        if (player.isCreative() || player.isSpectator()) return;
        var state = boss.getPersistentData();
        if (state.hasUUID(LEADER) && !state.getUUID(LEADER).equals(player.getUUID())
            && boss.level().getPlayerByUUID(state.getUUID(LEADER)) instanceof ServerPlayer leader
            && leader.isAlive() && boss.distanceToSqr(leader) <= 4096) {
            say(player, boss, "challenge_busy");
            return;
        }
        if (!state.hasUUID(LEADER) || !state.getUUID(LEADER).equals(player.getUUID())) state.remove(MUSTERED);
        state.putUUID(LEADER, player.getUUID());
        player.getPersistentData().putUUID(BOSS, boss.getUUID());
        boss.setTarget(player);
        say(player, boss, "challenge");
    }

    public static boolean isRecruited(DialogueNpc npc) {
        return npc.getPersistentData().hasUUID(RECRUITER);
    }

    private static boolean recruitedBy(DialogueNpc npc, UUID player) {
        return isRecruited(npc) && npc.getPersistentData().getUUID(RECRUITER).equals(player);
    }

    public static boolean canFinish(PursonEntity boss, Entity attacker) {
        var state = boss.getPersistentData();
        if (!state.hasUUID(LEADER)) return false;
        UUID leader = state.getUUID(LEADER);
        if (attacker instanceof ServerPlayer player && leader.equals(player.getUUID())) return true;
        if (!(attacker instanceof DialogueNpc recruit) || !recruitedBy(recruit, leader)) return false;
        return hasMustered(boss, leader);
    }

    public static boolean isCoordinatedStrike(PursonEntity boss, Entity attacker) {
        var state = boss.getPersistentData();
        return state.hasUUID(LEADER) && attacker instanceof DialogueNpc recruit
            && recruitedBy(recruit, state.getUUID(LEADER)) && hasMustered(boss, state.getUUID(LEADER));
    }

    private static boolean hasMustered(PursonEntity boss, UUID leader) {
        var state = boss.getPersistentData();
        if (state.getBoolean(MUSTERED)) return true;
        int strength = boss.level().getEntitiesOfClass(DialogueNpc.class, boss.getBoundingBox().inflate(MUSTER_RANGE),
                npc -> npc.isAlive() && recruitedBy(npc, leader)
                    && npc.distanceToSqr(boss) <= MUSTER_RANGE * MUSTER_RANGE
                    && Math.abs(npc.getY() - boss.getY()) <= 5)
            .stream().mapToInt(npc -> npc.isKnight() ? 5 : npc.isMaid() ? 2 : 1).sum();
        if (strength < REQUIRED_STRENGTH) return false;
        state.putBoolean(MUSTERED, true);
        return true;
    }

    public static final class RecruitGoal extends Goal {
        private final DialogueNpc npc;
        private ServerPlayer player;
        private PursonEntity boss;
        private int attackDelay;

        public RecruitGoal(DialogueNpc npc) {
            this.npc = npc;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!isRecruited(npc) || npc.isDefendingSelf() || !(npc.level() instanceof ServerLevel level)) return false;
            player = level.getPlayerByUUID(npc.getPersistentData().getUUID(RECRUITER)) instanceof ServerPlayer owner
                ? owner : null;
            if (player == null || !player.isAlive() || player.isSpectator() || npc.distanceToSqr(player) > 16384) {
                return false;
            }
            var orders = player.getPersistentData();
            boss = orders.hasUUID(BOSS) && level.getEntity(orders.getUUID(BOSS)) instanceof PursonEntity target
                && target.isAlive() && target.getPersistentData().hasUUID(LEADER)
                && target.getPersistentData().getUUID(LEADER).equals(player.getUUID()) ? target : null;
            return true;
        }

        @Override
        public void start() {
            npc.startGesture(DialogueNpc.Gesture.IDLE, 0);
            npc.setTarget(null);
            npc.setPose(Pose.STANDING);
        }

        @Override
        public void tick() {
            npc.setTarget(null);
            Entity destination = boss == null ? player : boss;
            double distance = npc.distanceToSqr(destination);
            if (attackDelay > 0) attackDelay--;
            npc.getLookControl().setLookAt(destination);
            if (boss != null && distance <= 6.25 && npc.hasLineOfSight(boss)) {
                npc.getNavigation().stop();
                if (attackDelay == 0) {
                    npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    npc.doHurtTarget(boss);
                    attackDelay = 12 + npc.getRandom().nextInt(5);
                }
            } else if (distance > (boss == null ? 25 : 4) && npc.tickCount % 5 == 0) {
                npc.getNavigation().moveTo(destination, 1.1);
            } else if (boss == null && distance <= 25) {
                npc.getNavigation().stop();
            }
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
            player = null;
            boss = null;
        }
    }
}
