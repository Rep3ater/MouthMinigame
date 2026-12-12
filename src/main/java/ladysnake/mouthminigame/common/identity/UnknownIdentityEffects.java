package ladysnake.mouthminigame.common.identity;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.effect.DrunkStatusEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class UnknownIdentityEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
        DeferredRegister.create(Registries.MOB_EFFECT, MouthMinigameMod.MOD_ID);

    public static final DeferredHolder<MobEffect, MobEffect> UNKNOWN_IDENTITY =
        MOB_EFFECTS.register("unknown_identity", UnknownIdentityStatusEffect::new);
    public static final DeferredHolder<MobEffect, MobEffect> DRUNK =
        MOB_EFFECTS.register("drunk", DrunkStatusEffect::new);

    private UnknownIdentityEffects() {}
}