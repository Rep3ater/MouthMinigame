package ladysnake.mouthminigame.common.sound;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MouthSoundEvents {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
        DeferredRegister.create(Registries.SOUND_EVENT, MouthMinigameMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> ENTITY_MOUTH_OPEN =
        register("entity.mouth.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> ENTITY_MOUTH_CLOSE_IMPACT =
        register("entity.mouth.close_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> ENTITY_MOUTH_TENSE_MUSIC =
        register("entity.mouth.tense_music");
    public static final DeferredHolder<SoundEvent, SoundEvent> ENTITY_MOUTH_HEARTBEAT =
        register("entity.mouth.heartbeat");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String path) {
        return SOUND_EVENTS.register(path, () -> SoundEvent.createVariableRangeEvent(MouthMinigameMod.id(path)));
    }

    private MouthSoundEvents() {}
}
