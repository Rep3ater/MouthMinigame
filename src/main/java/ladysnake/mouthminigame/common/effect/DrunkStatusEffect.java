package ladysnake.mouthminigame.common.effect;

import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Drunkenness. The amplifier is the drunk level (0 = one shot). The client reads it
 * to drive the balance minigame; the server plays random hiccups.
 */
public class DrunkStatusEffect extends MobEffect {
    public DrunkStatusEffect() {
        super(MobEffectCategory.HARMFUL, 0xC9A227);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && amplifier >= 1) {
            // Roughly every 30s at level 2, every ~8s when very drunk.
            int chance = Math.max(160, 600 - amplifier * 50);
            if (entity.getRandom().nextInt(chance) == 0) {
                entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    MouthSoundEvents.PLAYER_HICCUP.get(), SoundSource.PLAYERS,
                    0.8F, 1.3F + entity.getRandom().nextFloat() * 0.3F);
            }
        }
        return true;
    }
}
