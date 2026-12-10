package ladysnake.mouthminigame.common.block;

import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.network.VodkaShotNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class VodkaShotBlock extends Block {
    // Retained so shot glasses placed by older versions keep their saved appearance.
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
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && !VodkaShotNetworking.isDrinking(serverPlayer)) {
            level.removeBlock(pos, false);

            if (state.getValue(EMPTY)) {
                // Pick up an already-empty glass left by an older version.
                serverPlayer.setItemInHand(
                        InteractionHand.MAIN_HAND,
                        new ItemStack(MouthItems.EMPTY_VODKA_SHOT.get())
                );
            } else {
                // This temporary item uses the filled-glass model while the player raises it.
                serverPlayer.setItemInHand(
                        InteractionHand.MAIN_HAND,
                        new ItemStack(MouthItems.VODKA_SHOT_IN_HAND.get())
                );
            }

            serverPlayer.inventoryMenu.broadcastChanges();
            serverPlayer.containerMenu.broadcastChanges();

            if (!state.getValue(EMPTY)) {
                VodkaShotNetworking.startDrink(serverPlayer);
            }
        }

        return InteractionResult.SUCCESS;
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
