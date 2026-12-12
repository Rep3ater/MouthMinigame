package ladysnake.mouthminigame.common.effect;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.identity.UnknownIdentityEffects;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MouthPotions {
    public static final DeferredRegister<Potion> POTIONS =
        DeferredRegister.create(Registries.POTION, MouthMinigameMod.MOD_ID);

    /** Drunk I for 2 minutes. */
    public static final DeferredHolder<Potion, Potion> DRUNK = POTIONS.register("drunk",
        () -> new Potion("drunk", new MobEffectInstance(UnknownIdentityEffects.DRUNK, 20 * 120, 0)));
    /** Drunk V for 1.5 minutes. Shares the "drunk" name so it reuses the same translations. */
    public static final DeferredHolder<Potion, Potion> STRONG_DRUNK = POTIONS.register("strong_drunk",
        () -> new Potion("drunk", new MobEffectInstance(UnknownIdentityEffects.DRUNK, 20 * 90, 4)));

    private MouthPotions() {}

    public static void registerBrewing(RegisterBrewingRecipesEvent event) {
        // Awkward potion + potato = vodka.
        event.getBuilder().addMix(Potions.AWKWARD, Items.POTATO, DRUNK);
        event.getBuilder().addMix(DRUNK, Items.GLOWSTONE_DUST, STRONG_DRUNK);
    }
}
