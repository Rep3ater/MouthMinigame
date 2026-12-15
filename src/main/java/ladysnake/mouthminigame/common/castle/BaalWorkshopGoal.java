package ladysnake.mouthminigame.common.castle;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Uses real mod blocks and their item handlers when the corresponding mod is installed. */
final class BaalWorkshopGoal extends Goal {
    enum Job {
        CITIZEN("citizen", null, 0),
        PRESS_OPERATOR("press_operator", "create:hand_crank", 2),
        PRESS_FEEDER("press_feeder", "create:depot", 0),
        DISPATCHER("dispatcher", "immersiveengineering:conveyor_basic", 0);

        final String id;
        final ResourceLocation station;
        final int height;

        Job(String id, String station, int height) {
            this.id = id;
            this.station = station == null ? null : ResourceLocation.parse(station);
            this.height = height;
        }

        static Job fromId(String id) {
            for (Job job : values()) if (job.id.equals(id)) return job;
            return CITIZEN;
        }
    }

    private static final ResourceLocation COPPER_SHEET = ResourceLocation.parse("create:copper_sheet");
    private final BaalCitizen citizen;
    private BlockPos station;
    private Path approach;
    private int nextAttempt;
    private int remaining;
    private int workTicks;

    BaalWorkshopGoal(BaalCitizen citizen) {
        this.citizen = citizen;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        nextAttempt = citizen.getRandom().nextInt(40);
    }

    @Override
    public boolean canUse() {
        Job job = citizen.job();
        if (job.station == null || citizen.hasPartnerGesture() || citizen.tickCount < nextAttempt
            || !(citizen.level() instanceof ServerLevel level)
            || !BuiltInRegistries.BLOCK.containsKey(job.station)) return false;
        nextAttempt = citizen.tickCount + 45 + citizen.getRandom().nextInt(40);
        station = BlockPos.findClosestMatch(citizen.home().above(job.height), 6, 0,
            pos -> isStation(level, pos, job)).orElse(null);
        if (station == null) return false;

        var steps = new HashSet<BlockPos>();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos feet = station.below(job.height).relative(direction);
            if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) {
                steps.add(feet);
            }
        }
        approach = steps.isEmpty() ? null : citizen.getNavigation().createPath(steps, 0);
        return approach != null && approach.canReach();
    }

    private static boolean isStation(ServerLevel level, BlockPos pos, Job job) {
        return level.hasChunkAt(pos) && job.station.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))
            && (job == Job.PRESS_OPERATOR || barrel(level, pos, true) != null);
    }

    @Override
    public void start() {
        remaining = 160;
        workTicks = 0;
        citizen.getNavigation().moveTo(approach, 0.95);
    }

    @Override
    public boolean canContinueToUse() {
        return remaining > 0 && !citizen.hasPartnerGesture()
            && citizen.level() instanceof ServerLevel level && isStation(level, station, citizen.job());
    }

    @Override
    public void tick() {
        remaining--;
        if (citizen.distanceToSqr(Vec3.atBottomCenterOf(approach.getTarget())) > 0.75) return;
        citizen.getNavigation().stop();
        Vec3 center = Vec3.atCenterOf(station);
        citizen.getLookControl().setLookAt(center.x, center.y, center.z);
        var level = (ServerLevel) citizen.level();
        if (citizen.job() == Job.PRESS_OPERATOR) {
            if (workTicks % 6 == 0) {
                var state = level.getBlockState(station);
                Direction face = state.getValue(BlockStateProperties.FACING);
                var hit = new BlockHitResult(center.relative(face, 0.5), face, station, false);
                var operator = FakePlayerFactory.getMinecraft(level);
                state.useItemOn(ItemStack.EMPTY, level, operator, InteractionHand.MAIN_HAND, hit);
                citizen.swing(InteractionHand.MAIN_HAND, true);
                citizen.startGesture(DialogueNpc.Gesture.STRIKE, 6);
            }
            if (++workTicks >= 90) remaining = 0;
            return;
        }

        if (moveStock(level, citizen.job())) {
            citizen.swing(InteractionHand.MAIN_HAND, true);
            citizen.startGesture(DialogueNpc.Gesture.INVENTORY, 22);
        }
        remaining = 0;
    }

    @Override
    public void stop() {
        citizen.getNavigation().stop();
        nextAttempt = citizen.tickCount + 30 + citizen.getRandom().nextInt(55);
        station = null;
        approach = null;
    }

    private boolean moveStock(ServerLevel level, Job job) {
        IItemHandler machine = level.getCapability(Capabilities.ItemHandler.BLOCK, station, Direction.UP);
        if (machine == null) return false;
        if (job == Job.PRESS_FEEDER) {
            IItemHandler output = itemsAt(level, barrel(level, station, false));
            if (moveOne(machine, output, stack -> COPPER_SHEET.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())))) {
                return true;
            }
            for (int slot = 0; slot < machine.getSlots(); slot++) {
                if (!machine.getStackInSlot(slot).isEmpty()) return false;
            }
        }
        IItemHandler supply = itemsAt(level, barrel(level, station, true));
        return moveOne(supply, machine, stack -> job == Job.PRESS_FEEDER ? stack.is(Items.COPPER_INGOT) : stack.is(Items.IRON_INGOT));
    }

    private static IItemHandler itemsAt(ServerLevel level, BlockPos pos) {
        return pos == null ? null : level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
    }

    /** A barrel two blocks away points toward the machine for stock or away for finished work. */
    private static BlockPos barrel(ServerLevel level, BlockPos station, boolean input) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos candidate = station.relative(direction, 2);
            if (!level.hasChunkAt(candidate)) continue;
            var state = level.getBlockState(candidate);
            if (state.is(Blocks.BARREL) && state.getValue(BarrelBlock.FACING) == (input ? direction.getOpposite() : direction)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean moveOne(IItemHandler from, IItemHandler to, Predicate<ItemStack> accepts) {
        if (from == null || to == null) return false;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            ItemStack sample = from.extractItem(slot, 1, true);
            if (sample.isEmpty() || !accepts.test(sample) || !ItemHandlerHelper.insertItemStacked(to, sample, true).isEmpty()) {
                continue;
            }
            ItemStack moved = from.extractItem(slot, 1, false);
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(to, moved, false);
            if (!remainder.isEmpty()) {
                ItemStack unreturned = from.insertItem(slot, remainder, false);
                if (!unreturned.isEmpty()) citizen.spawnAtLocation(unreturned);
                return false;
            }
            return !moved.isEmpty();
        }
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
