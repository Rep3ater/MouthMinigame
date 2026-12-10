package ladysnake.mouthminigame.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.entity.SlidingShotEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** Renders the vodka shot block model at the sliding entity's position. */
public class SlidingShotRenderer extends EntityRenderer<SlidingShotEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public SlidingShotRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.2F;
    }

    @Override
    public void render(SlidingShotEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(-0.5, 0.0, -0.5);
        blockRenderer.renderSingleBlock(MouthBlocks.VODKA_SHOT.get().defaultBlockState(),
            poseStack, buffers, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SlidingShotEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
