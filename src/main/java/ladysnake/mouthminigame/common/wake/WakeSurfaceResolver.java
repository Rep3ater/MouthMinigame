package ladysnake.mouthminigame.common.wake;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/**
 * Resolves whether a block position exposes an active, uncovered wake-reactive surface.
 */
public final class WakeSurfaceResolver {
    private WakeSurfaceResolver() {}

    @Nullable
    public static WakeSurfaceProperties resolve(BlockGetter level, BlockPos pos, BlockState state) {
        WakeSurfaceProperties props = rawProperties(level, pos, state);
        if (props == null) return null;

        BlockPos abovePos = pos.above();
        BlockState above = level.getBlockState(abovePos);
        if (above.isFaceSturdy(level, abovePos, Direction.DOWN)) return null;
        if (rawProperties(level, abovePos, above) != null) return null;
        return props;
    }

    @Nullable
    private static WakeSurfaceProperties rawProperties(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof WakeReactiveSurface surface) {
            return surface.isWakeSurfaceActive(state, level, pos)
                ? surface.getWakeProperties(state, level, pos)
                : null;
        }
        if (state.is(WakeTags.WAKE_REACTIVE)) {
            return WakeSurfaceProperties.WATER_LIKE;
        }
        return null;
    }
}
