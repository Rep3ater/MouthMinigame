package ladysnake.mouthminigame.common.block;

import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.network.VodkaShotNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class VodkaShotBlock extends Block {
    public VodkaShotBlock(Properties properties) {
        super(properties);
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
            // The placed glass is picked up without dropping its block item.
            level.removeBlock(pos, false);

            // This temporary item uses the filled-glass model while the player raises it.
            serverPlayer.setItemInHand(
                    InteractionHand.MAIN_HAND,
                    new ItemStack(MouthItems.VODKA_SHOT_IN_HAND.get())
            );
            serverPlayer.inventoryMenu.broadcastChanges();
            serverPlayer.containerMenu.broadcastChanges();

            VodkaShotNetworking.startDrink(serverPlayer);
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
