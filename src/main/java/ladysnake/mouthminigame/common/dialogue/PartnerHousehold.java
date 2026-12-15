package ladysnake.mouthminigame.common.dialogue;

import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.castle.DialogueNpc.Gesture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

public final class PartnerHousehold {
    public static final int MARRIAGE_BOND = 85;
    private static final String DATA = "kingsrequiem_household";
    private static final String OWNER = "spouse";
    private static final int RANGE = 32;

    public enum Action {
        COURT, FRIENDSHIP, PROPOSE, SET_HOME, RETURN_HOME, FOLLOW, STAY, RESUME, SEPARATE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public int choice() {
            return -20 - ordinal();
        }

        public static Action fromChoice(int choice) {
            for (Action action : values()) {
                if (action.choice() == choice) return action;
            }
            return null;
        }
    }

    public enum Activity {
        COURT_REHEARSAL(Gesture.SALUTE, "partner_bow", 28),
        TRUMPET_DUET(Gesture.DUET, "partner_music", 40),
        CHECK_LEDGER(Gesture.INVENTORY, "partner_work", 40),
        SWEEP_HALL(Gesture.SWEEP, "partner_sweep", 40),
        FOLD_LINEN(Gesture.LAUNDRY, "partner_work", 40),
        GUARD_DRILL(Gesture.DRILL, "partner_drill", 40),
        RELIEVE_WATCH(Gesture.SALUTE, "partner_salute", 28),
        SORT_COINS(Gesture.INVENTORY, "partner_work", 40),
        SORT_STOCK(Gesture.TEND, "partner_work", 40),
        GREET_DELEGATION(Gesture.SALUTE, "partner_bow", 28),
        SHARE_SCRAPS(Gesture.NOD, "partner_work", 40),
        HOLD_HANDS(Gesture.HOLD_HANDS, "date_hold_hands", 48),
        SLOW_DANCE(Gesture.SLOW_DANCE, "date_slow_dance", 64),
        SHARE_SNACK(Gesture.SHARE_SNACK, "date_share_snack", 48),
        WATCH_CLOUDS(Gesture.WATCH_SKY, "date_watch_sky", 52),
        SHARE_STORY(Gesture.NOD, "dialogue_explain", 19);

        final Gesture gesture;
        final String playerAnimation;
        final int ticks;

        Activity(Gesture gesture, String playerAnimation, int ticks) {
            this.gesture = gesture;
            this.playerAnimation = playerAnimation;
            this.ticks = ticks;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public int choice() {
            return -40 - ordinal();
        }

        public static List<Activity> forProfile(DialogueProfile profile) {
            return switch (profile) {
                case ASMODAY -> List.of(COURT_REHEARSAL);
                case BELETH -> List.of(TRUMPET_DUET);
                case PURSON -> List.of(CHECK_LEDGER);
                case MAID -> List.of(SWEEP_HALL, FOLD_LINEN);
                case KNIGHT -> List.of(GUARD_DRILL, RELIEVE_WATCH);
                case BAAL -> List.of(SORT_COINS);
                case CITIZEN -> List.of(SORT_STOCK);
                case COURT_DEMON -> List.of(GREET_DELEGATION);
                case BEGGAR -> List.of(SHARE_SCRAPS);
            };
        }

        public static List<Activity> hangouts() {
            return List.of(HOLD_HANDS, SLOW_DANCE, SHARE_SNACK, WATCH_CLOUDS, SHARE_STORY);
        }

        static Activity fromChoice(DialogueProfile profile, int choice) {
            int index = -40 - choice;
            Activity[] activities = values();
            if (index < 0 || index >= activities.length) return null;
            Activity activity = activities[index];
            return hangouts().contains(activity) || forProfile(profile).contains(activity) ? activity : null;
        }
    }

    private PartnerHousehold() {}

    public static boolean hasSpouse(DialogueNpc npc) {
        return data(npc).hasUUID(OWNER);
    }

    public static boolean isSpouse(DialogueNpc npc, ServerPlayer player) {
        CompoundTag data = data(npc);
        return data.hasUUID(OWNER) && data.getUUID(OWNER).equals(player.getUUID());
    }

    static boolean isSpouse(DialogueNpc npc, String playerId) {
        CompoundTag data = data(npc);
        return data.hasUUID(OWNER) && data.getUUID(OWNER).toString().equals(playerId);
    }

    static void marry(DialogueNpc npc, ServerPlayer player) {
        CompoundTag data = new CompoundTag();
        data.putUUID(OWNER, player.getUUID());
        npc.getPersistentData().put(DATA, data);
    }

    static String assign(DialogueNpc npc, ServerPlayer player, Action action) {
        CompoundTag data = data(npc);
        return switch (action) {
            case SET_HOME -> setHome(npc, player, data);
            case RETURN_HOME -> {
                BlockPos home = home(npc, data);
                if (home == null) yield "missing_home";
                if (npc.distanceToSqr(Vec3.atBottomCenterOf(home)) > RANGE * RANGE
                    || !reachable(npc, home)) yield "unreachable";
                data.putString("task", action.key());
                yield action.key();
            }
            case FOLLOW, STAY -> {
                data.putString("task", action.key());
                yield action.key();
            }
            case RESUME -> {
                data.remove("task");
                yield action.key();
            }
            case SEPARATE -> {
                npc.getPersistentData().remove(DATA);
                yield action.key();
            }
            default -> throw new IllegalArgumentException(action.name());
        };
    }

    private static String setHome(DialogueNpc npc, ServerPlayer player, CompoundTag data) {
        BlockPos home = player.blockPosition();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos bed = home.relative(direction);
            if (player.serverLevel().hasChunkAt(bed) && player.serverLevel().getBlockState(bed).is(BlockTags.BEDS)) {
                if (!reachable(npc, home)) return "unreachable";
                data.putLong("home", home.asLong());
                data.putLong("bed", bed.asLong());
                data.putString("dimension", player.level().dimension().location().toString());
                return "set_home";
            }
        }
        return "need_bed";
    }

    private static CompoundTag data(DialogueNpc npc) {
        return npc.getPersistentData().getCompound(DATA);
    }

    private static BlockPos home(DialogueNpc npc, CompoundTag data) {
        if (!data.contains("home", Tag.TAG_LONG) || !data.contains("bed", Tag.TAG_LONG)
            || !data.getString("dimension").equals(npc.level().dimension().location().toString())) return null;
        BlockPos bed = BlockPos.of(data.getLong("bed"));
        BlockPos home = BlockPos.of(data.getLong("home"));
        return npc.level().hasChunkAt(home) && npc.level().hasChunkAt(bed)
            && npc.level().getBlockState(bed).is(BlockTags.BEDS) ? home : null;
    }

    private static boolean reachable(DialogueNpc npc, BlockPos position) {
        if (npc.distanceToSqr(Vec3.atBottomCenterOf(position)) <= 1.0D) return true;
        Path path = npc.getNavigation().createPath(position, 0);
        return path != null && path.canReach();
    }

    public static final class TaskGoal extends Goal {
        private final DialogueNpc npc;
        private long nextMove;

        public TaskGoal(DialogueNpc npc) {
            this.npc = npc;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private ServerPlayer nearbySpouse(ServerLevel level, CompoundTag data) {
            var player = level.getServer().getPlayerList().getPlayer(data.getUUID(OWNER));
            return player != null && player.level() == level && player.isAlive() && !player.isSpectator()
                && npc.distanceToSqr(player) <= RANGE * RANGE ? player : null;
        }

        @Override
        public boolean canUse() {
            if (!(npc.level() instanceof ServerLevel level) || npc.getTarget() != null || npc.hasPartnerGesture()
                || DialogueNetworking.isSpeaking(npc)) return false;
            CompoundTag data = data(npc);
            if (!data.hasUUID(OWNER)) return false;
            return switch (data.getString("task")) {
                case "stay", "return_home" -> true;
                case "follow" -> nearbySpouse(level, data) != null;
                default -> false;
            };
        }

        @Override
        public void start() {
            nextMove = 0;
            npc.getNavigation().stop();
        }

        @Override
        public void tick() {
            long now = npc.level().getGameTime();
            if (now < nextMove) return;
            nextMove = now + 20;
            CompoundTag data = data(npc);
            switch (data.getString("task")) {
                case "follow" -> {
                    ServerPlayer spouse = nearbySpouse((ServerLevel) npc.level(), data);
                    if (spouse != null && npc.distanceToSqr(spouse) > 9.0D) {
                        npc.getNavigation().moveTo(spouse, 1.1D);
                    } else {
                        npc.getNavigation().stop();
                    }
                }
                case "return_home" -> {
                    BlockPos home = home(npc, data);
                    if (home != null && npc.distanceToSqr(Vec3.atBottomCenterOf(home)) <= 1.0D) {
                        stay(data);
                    } else if (home == null || npc.distanceToSqr(Vec3.atBottomCenterOf(home)) > RANGE * RANGE) {
                        stay(data);
                    } else if (npc.getNavigation().isDone()) {
                        Path path = npc.getNavigation().createPath(home, 0);
                        if (path == null || !path.canReach() || !npc.getNavigation().moveTo(path, 1.0D)) stay(data);
                    }
                }
                default -> npc.getNavigation().stop();
            }
        }

        private void stay(CompoundTag data) {
            data.putString("task", Action.STAY.key());
            npc.getNavigation().stop();
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
        }
    }
}
