package ladysnake.mouthminigame.client.render.entity;

import ladysnake.mouthminigame.client.model.PvpPlayerModel;
import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders humanoid PvP mobs using their player skin texture and held items,
 * intentionally omitting any armor layer so their diamond-level protection is invisible.
 */
public class PvpPlayerRenderer extends MobRenderer<AbstractPvpPlayerMob, PvpPlayerModel> {
    private final ResourceLocation texture;

    public PvpPlayerRenderer(EntityRendererProvider.Context context, ResourceLocation texture) {
        super(context, new PvpPlayerModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        this.texture = texture;
        this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractPvpPlayerMob entity) {
        return texture;
    }
}
