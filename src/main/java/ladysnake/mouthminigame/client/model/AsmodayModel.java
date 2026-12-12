package ladysnake.mouthminigame.client.model;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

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