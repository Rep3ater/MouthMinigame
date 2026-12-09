package ladysnake.mouthminigame.common.arena;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/**
 * Places the static school arena ({@code data/mouthminigame/structure/mouth_arena.nbt}) centered on a player.
 *
 * <p>The structure is deliberately not registered as a worldgen structure or structure set, so the only way
 * to spawn it is the {@code /mouth arena start} command.</p>
 */
public final class MouthArena {
    private static final ResourceLocation ARENA_TEMPLATE_ID = MouthMinigameMod.id("mouth_arena");

    private MouthArena() {}

    public static boolean start(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Optional<StructureTemplate> optTemplate = level.getStructureManager().get(ARENA_TEMPLATE_ID);
        if (optTemplate.isEmpty()) {
            player.sendSystemMessage(Component.literal("Missing arena structure: " + ARENA_TEMPLATE_ID));
            return false;
        }

        StructureTemplate template = optTemplate.get();
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            player.sendSystemMessage(Component.literal("Arena structure has an invalid size"));
            return false;
        }

        // Center the 22x22 footprint on the player and put the template floor one block below their feet.
        int originX = Mth.floor(player.getX()) - size.getX() / 2;
        int minY = level.getMinBuildHeight() + 1;
        int maxY = level.getMaxBuildHeight() - size.getY() - 1;
        int originY = Mth.clamp(Mth.floor(player.getY()) - 1, minY, maxY);
        int originZ = Mth.floor(player.getZ()) - size.getZ() / 2;
        BlockPos origin = new BlockPos(originX, originY, originZ);

        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);
        template.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS);

        double centerX = origin.getX() + (size.getX() - 1) / 2.0D;
        double centerY = origin.getY() + 1.0D;
        double centerZ = origin.getZ() + (size.getZ() - 1) / 2.0D;
        player.teleportTo(level, centerX, centerY, centerZ, 0.0F, 0.0F);
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);

        level.playSound(null, centerX, centerY, centerZ,
            SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }
}