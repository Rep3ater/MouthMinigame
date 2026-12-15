package ladysnake.mouthminigame.common.wake;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Convenience base {@link Block} class for custom blocks that react like water in the Wakes mod.
 */
public class WakeReactiveBlock extends Block implements WakeReactiveSurface {
    private final WakeSurfaceProperties wakeProperties;

    public WakeReactiveBlock(BlockBehaviour.Properties properties) {
        this(properties, WakeSurfaceProperties.WATER_LIKE);
    }

    public WakeReactiveBlock(BlockBehaviour.Properties properties, WakeSurfaceProperties wakeProperties) {
        super(properties);
        this.wakeProperties = wakeProperties;
    }

    @Override
    public WakeSurfaceProperties getWakeProperties(BlockState state, BlockGetter level, BlockPos pos) {
        return wakeProperties;
    }
}
