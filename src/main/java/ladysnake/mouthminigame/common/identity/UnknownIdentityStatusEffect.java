package ladysnake.mouthminigame.common.identity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Temporary effect that replaces the wearer's rendered skin with the unknown identity skin.
 */
public class UnknownIdentityStatusEffect extends MobEffect {
    public UnknownIdentityStatusEffect() {
        super(MobEffectCategory.NEUTRAL, 0x7B4BD6);
    }
}