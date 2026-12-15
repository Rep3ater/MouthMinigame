package ladysnake.mouthminigame.client.dialogue;

import java.text.Normalizer;
import java.util.Locale;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

enum DialogueVoice {
    ASMODAY(0xFFFFA88D, 0.78F, 4, 1, new float[]{1.13F, 0.99F, 0.90F}),
    BELETH(0xFFF4CA7A, 1.34F, 3, 1, new float[]{0.92F, 1.16F, 1.06F, 0.96F}),
    PURSON(0xFFB1D9BC, 0.98F, 3, 2, new float[]{1.01F, 0.96F, 0.87F, 1.02F}),
    MAID(0xFFE8C9A8, 1.08F, 4, 2, new float[]{1.04F, 1.12F, 0.98F, 1.06F}),
    KNIGHT(0xFFC6D0E0, 0.84F, 3, 2, new float[]{0.88F, 0.96F, 0.91F, 1.02F}),
    BAAL(0xFFDAB66B, 0.82F, 3, 2, new float[]{1.00F, 0.95F, 1.06F}),
    CITIZEN(0xFFE3CF9E, 1.10F, 4, 1, new float[]{1.00F, 1.06F, 0.98F}),
    COURT_DEMON(0xFFE6A5AE, 1.17F, 3, 2, new float[]{1.00F, 1.09F, 0.94F}),
    BEGGAR(0xFFB8B4AC, 0.88F, 3, 2, new float[]{0.94F, 0.88F, 0.99F, 0.91F});

    private final int color;
    private final float pitch;
    private final int letters;
    private final int spacing;
    private final float[] melody;

    DialogueVoice(int color, float pitch, int letters, int spacing, float[] melody) {
        this.color = color;
        this.pitch = pitch;
        this.letters = letters;
        this.spacing = spacing;
        this.melody = melody;
    }

    int color() {
        return color;
    }

    int letters() {
        return letters;
    }

    int pause(String reply, int end) {
        return switch (reply.charAt(end - 1)) {
            case ',' , ';', ':' -> spacing + 2;
            case '.', '!', '?', '…' -> spacing + (this == PURSON ? 6 : 3);
            default -> spacing + (this == BELETH && end % 5 == 0 ? 1 : 0);
        };
    }

    void speak(SoundManager sounds, String reply, int start, int end) {
        String letters = Normalizer.normalize(reply.substring(start, end), Normalizer.Form.NFD)
            .toLowerCase(Locale.ROOT);
        if (letters.codePoints().noneMatch(Character::isLetter)) return;
        int vowel = letters.chars().filter(c -> "aeiou".indexOf(c) >= 0).findFirst().orElse('e');
        float note = melody[(start / this.letters) % melody.length];
        if (reply.charAt(end - 1) == '?') note *= 1.12F;
        var sound = new SimpleSoundInstance(MouthMinigameMod.id("dialogue." + (char) vowel),
            SoundSource.VOICE, this == PURSON ? 0.23F : 0.31F, pitch * note,
            RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        sounds.play(sound);
    }
}
