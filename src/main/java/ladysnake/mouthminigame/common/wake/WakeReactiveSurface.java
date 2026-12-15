package ladysnake.mouthminigame.common.wake;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Implemented by custom blocks that react with Wakes-style surface ripples and splashes.
 */
public interface WakeReactiveSurface {
    default WakeSurfaceProperties getWakeProperties(BlockState state, BlockGetter level, BlockPos pos) {
        return WakeSurfaceProperties.WATER_LIKE;
    }

    default boolean isWakeSurfaceActive(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
