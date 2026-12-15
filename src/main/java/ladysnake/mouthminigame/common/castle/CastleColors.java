package ladysnake.mouthminigame.common.castle;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

final class CastleColors {
    private static final int HALL_RADIUS = 32;

    private CastleColors() {}

    static int recolor(ServerLevel level, CastleReign reign, CastleReign.Court court, DyeColor color) {
        if (court.color == color) return 0;

        Map<Block, Block> replacements = Map.of(
            fabric(court.color, "carpet"), fabric(color, "carpet"),
            fabric(court.color, "banner"), fabric(color, "banner"),
            fabric(court.color, "wall_banner"), fabric(color, "wall_banner")
        );
        BlockPos throne = court.throne;
        int changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(throne.offset(-HALL_RADIUS, -5, -HALL_RADIUS),
            throne.offset(HALL_RADIUS, 10, HALL_RADIUS))) {
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            BlockState old = level.getBlockState(pos);
            Block replacement = replacements.get(old.getBlock());
            if (replacement == null || reign.courtAt(pos) != court) continue;

            BlockState next = replacement.defaultBlockState();
            for (Property<?> property : old.getProperties()) {
                next = copyProperty(old, next, property);
            }
            var data = level.getBlockEntity(pos) instanceof BannerBlockEntity banner
                ? banner.saveWithoutMetadata(level.registryAccess()) : null;
            if (!level.setBlock(pos, next, Block.UPDATE_ALL)) continue;
            if (data != null && level.getBlockEntity(pos) instanceof BannerBlockEntity recolored) {
                recolored.loadWithComponents(data, level.registryAccess());
                recolored.setChanged();
                level.sendBlockUpdated(pos, next, next, Block.UPDATE_CLIENTS);
            }
            changed++;
        }
        return changed;
    }

    private static Block fabric(DyeColor color, String decoration) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(color.getName() + "_" + decoration));
    }

    private static <T extends Comparable<T>> BlockState copyProperty(BlockState old, BlockState next, Property<T> property) {
        return next.setValue(property, old.getValue(property));
    }
}
