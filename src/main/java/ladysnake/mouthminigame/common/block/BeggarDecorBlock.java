package ladysnake.mouthminigame.common.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Directional decorative blocks representing street poverty, eviction notices, and makeshift
 * beggar camps around Purson's castle.
 */
public final class BeggarDecorBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<BeggarDecorBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            propertiesCodec(),
            StringRepresentable.fromEnum(Preset::values).fieldOf("preset").forGetter(block -> block.preset)
        ).apply(instance, BeggarDecorBlock::new)
    );

    public enum Preset implements StringRepresentable {
        CARDBOARD_BED("cardboard_bed", pxBox(0.5, 0.0, 0.5, 15.5, 2.5, 15.5), true, false),
        CARDBOARD_BOX_PILE("cardboard_box_pile", pxBox(1.0, 0.0, 2.0, 15.5, 14.5, 14.0), true, false),
        BEGGAR_TIN_CUP("beggar_tin_cup", pxBox(3.0, 0.0, 3.5, 13.0, 5.5, 12.5), true, false),
        BEGGAR_SIGN("beggar_sign", pxBox(2.0, 0.0, 5.5, 14.0, 11.5, 11.0), true, false),
        TRASH_BAG_PILE("trash_bag_pile", pxBox(1.5, 0.0, 3.0, 15.0, 10.5, 13.5), true, false),
        BURN_BARREL("burn_barrel", pxBox(2.0, 0.0, 2.0, 14.0, 15.0, 14.0), true, true),
        DIRTY_MATTRESS("dirty_mattress", pxBox(1.0, 0.0, 0.5, 15.0, 4.5, 15.5), true, false),
        BROKEN_SHOPPING_CART("broken_shopping_cart", pxBox(2.5, 0.0, 2.0, 13.5, 14.2, 15.0), true, false),
        SCRAP_TARP_SHELTER("scrap_tarp_shelter", pxBox(0.5, 0.0, 0.5, 15.5, 14.0, 15.5), true, false),
        LITTER_SCATTER("litter_scatter", pxBox(1.0, 0.0, 1.0, 15.0, 1.6, 15.0), false, false),
        EVICTION_NOTICE_BOARD("eviction_notice_board", pxBox(3.0, 0.0, 5.8, 13.0, 15.0, 8.8), true, false),
        MILK_CRATE_SEAT("milk_crate_seat", pxBox(2.4, 0.0, 2.4, 13.6, 9.2, 13.6), true, false),
        PIXACAO_GRAFFITI("pixacao_graffiti", pxBox(0.5, 0.5, 15.5, 15.5, 15.5, 16.0), false, false),
        STREET_GRIME_DECAL("street_grime_decal", pxBox(0.0, 0.0, 15.6, 16.0, 15.0, 16.0), false, false),
        POSTER_LAMBE_DECAL("poster_lambe_decal", pxBox(1.2, 2.0, 15.5, 14.8, 14.2, 16.0), false, false),
        SEWER_GRATE_DECAL("sewer_grate_decal", pxBox(1.0, 0.0, 1.0, 15.0, 0.7, 15.0), false, false),
        TANGLED_WIRES("tangled_wires", pxBox(0.0, 10.6, 0.0, 16.0, 15.0, 16.0), false, false);

        private final String serializedName;
        private final VoxelShape[] shapes;
        private final boolean collidable;
        private final boolean burning;

        Preset(String serializedName, VoxelShape northShape, boolean collidable, boolean burning) {
            this.serializedName = serializedName;
            this.collidable = collidable;
            this.burning = burning;
            this.shapes = new VoxelShape[4];
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                this.shapes[dir.get2DDataValue()] = rotateNorthShape(northShape, dir);
            }
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }

        VoxelShape shapeFor(Direction facing) {
            return shapes[facing.get2DDataValue()];
        }

        private static VoxelShape pxBox(double x1, double y1, double z1, double x2, double y2, double z2) {
            return Shapes.box(x1 / 16.0D, y1 / 16.0D, z1 / 16.0D, x2 / 16.0D, y2 / 16.0D, z2 / 16.0D);
        }

        private static VoxelShape rotateNorthShape(VoxelShape northShape, Direction direction) {
            if (direction == Direction.NORTH) return northShape;
            VoxelShape[] buffer = new VoxelShape[]{Shapes.empty()};
            northShape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
                double rMinX, rMinZ, rMaxX, rMaxZ;
                switch (direction) {
                    case EAST -> {
                        rMinX = 1.0D - maxZ;
                        rMinZ = minX;
                        rMaxX = 1.0D - minZ;
                        rMaxZ = maxX;
                    }
                    case SOUTH -> {
                        rMinX = 1.0D - maxX;
                        rMinZ = 1.0D - maxZ;
                        rMaxX = 1.0D - minX;
                        rMaxZ = 1.0D - minZ;
                    }
                    case WEST -> {
                        rMinX = minZ;
                        rMinZ = 1.0D - maxX;
                        rMaxX = maxZ;
                        rMaxZ = 1.0D - minX;
                    }
                    default -> {
                        rMinX = minX;
                        rMinZ = minZ;
                        rMaxX = maxX;
                        rMaxZ = maxZ;
                    }
                }
                buffer[0] = Shapes.or(buffer[0], Shapes.box(rMinX, minY, rMinZ, rMaxX, maxY, rMaxZ));
            });
            return buffer[0];
        }
    }

    private final Preset preset;

    public BeggarDecorBlock(Properties properties, Preset preset) {
        super(properties);
        this.preset = preset;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return preset.shapeFor(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return preset.collidable ? preset.shapeFor(state.getValue(FACING)) : Shapes.empty();
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!preset.burning) return;
        double x = pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.25D;
        double y = pos.getY() + 0.92D;
        double z = pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.25D;
        if (random.nextInt(10) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS,
                0.35F + random.nextFloat() * 0.2F, 0.85F + random.nextFloat() * 0.3F, false);
        }
        level.addParticle(ParticleTypes.SMOKE, x, y + 0.08D, z, 0.0D, 0.035D, 0.0D);
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.FLAME, x, y, z, 0.0D, 0.015D, 0.0D);
        }
    }
}
