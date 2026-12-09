package ladysnake.mouthminigame.client.render.entity;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import net.minecraft.resources.ResourceLocation;

public class AsmodayModel extends DefaultedEntityGeoModel<AsmodayEntity> {
    public AsmodayModel() {
        super(MouthMinigameMod.id("asmoday"));
    }

    @Override
    public ResourceLocation getModelResource(AsmodayEntity entity) {
        return MouthMinigameMod.id("geo/asmoday.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(AsmodayEntity entity) {
        return MouthMinigameMod.id("textures/entity/asmoday.png");
    }

    @Override
    public ResourceLocation getAnimationResource(AsmodayEntity entity) {
        return MouthMinigameMod.id("animation/asmoday.animation.json");
    }
}