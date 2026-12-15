package ladysnake.mouthminigame.common.wake;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * Block tags for opting blocks into Wakes-style surface reactions without subclassing.
 */
public final class WakeTags {
    public static final TagKey<Block> WAKE_REACTIVE =
        TagKey.create(Registries.BLOCK, MouthMinigameMod.id("wake_reactive"));

    private WakeTags() {}
}
