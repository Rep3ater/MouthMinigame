package ladysnake.mouthminigame.common.block;

import ladysnake.mouthminigame.common.network.VodkaShotAnimationPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

public class VodkaShotBlock extends Block {
    public static final BooleanProperty EMPTY = BooleanProperty.create("empty");
    public static final BooleanProperty DRINKING = BooleanProperty.create("drinking");

    public VodkaShotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(EMPTY, false).setValue(DRINKING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(EMPTY, DRINKING);
    }

    @Override
    public InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {
        if (state.getValue(EMPTY) || state.getValue(DRINKING)) {
            return InteractionResult.SUCCESS;
        }

        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    serverPlayer,
                    new VodkaShotAnimationPayload(serverPlayer.getId())
            );
            level.setBlockAndUpdate(pos, state.setValue(DRINKING, true));
            level.scheduleTick(pos, this, 20);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(EMPTY)) {
            level.setBlockAndUpdate(pos, state.setValue(EMPTY, true).setValue(DRINKING, false));
        }
    }

    private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE =
            Block.box(5, 0, 5, 11, 10, 11);

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(
            BlockState state,
            net.minecraft.world.level.BlockGetter level,
            BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context
    ) {
        return SHAPE;
    }

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(
            BlockState state,
            net.minecraft.world.level.BlockGetter level,
            BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context
    ) {
        return SHAPE;
    }
}
