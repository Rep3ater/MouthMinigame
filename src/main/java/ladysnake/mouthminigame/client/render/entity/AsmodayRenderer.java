package ladysnake.mouthminigame.client.render.entity;

import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;

public class AsmodayRenderer extends GeoEntityRenderer<AsmodayEntity> {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(AsmodayRenderer.class);

    public AsmodayRenderer(EntityRendererProvider.Context context) {
        super(context, new AsmodayModel());
    }

    @Override
    public void render(AsmodayEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        if (entity.tickCount % 20 == 0) {
            LOGGER.info("[AsmodayRender] id={} pos={} tick={}", entity.getId(), entity.position(), entity.tickCount);
        }
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }
}