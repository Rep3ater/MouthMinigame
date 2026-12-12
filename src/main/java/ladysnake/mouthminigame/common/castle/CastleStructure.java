package ladysnake.mouthminigame.common.castle;

import java.util.Arrays;
import java.util.Optional;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CastleStructure extends Structure {
    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, MouthMinigameMod.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES =
        DeferredRegister.create(Registries.STRUCTURE_PIECE, MouthMinigameMod.MOD_ID);

    private static final MapCodec<CastleStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        settingsCodec(instance),
        ResourceLocation.CODEC.fieldOf("template").forGetter(structure -> structure.templateId),
        Codec.intRange(0, 48).fieldOf("ground_offset").forGetter(structure -> structure.groundOffset),
        BlockPos.CODEC.fieldOf("entrance").forGetter(structure -> structure.entrance)
    ).apply(instance, CastleStructure::new));

    private static final Supplier<StructureType<CastleStructure>> TYPE = TYPES.register("castle", () -> () -> CODEC);
    private static final Supplier<StructurePieceType> PIECE = PIECES.register("castle", () -> Piece::new);

    private final ResourceLocation templateId;
    private final int groundOffset;
    private final BlockPos entrance;

    private CastleStructure(StructureSettings settings, ResourceLocation templateId, int groundOffset, BlockPos entrance) {
        super(settings);
        this.templateId = templateId;
        this.groundOffset = groundOffset;
        this.entrance = entrance;
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
        CastleFurniture.register(bus);
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return context.structureTemplateManager().get(templateId).flatMap(template -> findSite(context, template));
    }

    private Optional<GenerationStub> findSite(GenerationContext context, StructureTemplate template) {
        Rotation rotation = Rotation.getRandom(context.random());
        BoundingBox bounds = template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), BlockPos.ZERO);
        BlockPos center = context.chunkPos().getMiddleBlockPosition(0);
        BlockPos origin = center.subtract(bounds.getCenter());
        BlockPos door = origin.offset(entrance.rotate(rotation));

        // Fit the whole footprint, then keep the entrance within a step of its approach.
        int[] heights = new int[25];
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                int sampleX = origin.getX() + bounds.minX() + (bounds.getXSpan() - 1) * x / 4;
                int sampleZ = origin.getZ() + bounds.minZ() + (bounds.getZSpan() - 1) * z / 4;
                heights[5 * x + z] = groundHeight(context, sampleX, sampleZ);
            }
        }
        Arrays.sort(heights);
        int approach = groundHeight(context, door.getX(), door.getZ());
        int floor = Math.clamp(heights[12], approach - 1, approach + 1);
        int base = floor - groundOffset;
        if (floor - heights[0] > 12 || heights[24] - floor > 8
            || approach < context.chunkGenerator().getSeaLevel() - 1
            || base < context.heightAccessor().getMinBuildHeight()
            || base + template.getSize().getY() > context.heightAccessor().getMaxBuildHeight()) {
            return Optional.empty();
        }

        BlockPos position = new BlockPos(origin.getX(), base, origin.getZ());
        return Optional.of(new GenerationStub(center.atY(floor), builder ->
            builder.addPiece(new Piece(templateId, template, position, rotation))));
    }

    private static int groundHeight(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
            context.heightAccessor(), context.randomState());
    }

    private static final class Piece extends StructurePiece {
        private final ResourceLocation templateId;
        private final StructureTemplate template;
        private final Rotation rotation;
        private BlockPos origin;

        private Piece(ResourceLocation templateId, StructureTemplate template, BlockPos origin, Rotation rotation) {
            super(PIECE.get(), 0, template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), origin));
            this.templateId = templateId;
            this.template = template;
            this.origin = origin;
            this.rotation = rotation;
        }

        private Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(PIECE.get(), tag);
            templateId = ResourceLocation.parse(tag.getString("Template"));
            template = context.structureTemplateManager().getOrCreate(templateId);
            origin = BlockPos.of(tag.getLong("Origin"));
            rotation = Rotation.valueOf(tag.getString("Rotation"));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putString("Template", templateId.toString());
            tag.putLong("Origin", origin.asLong());
            tag.putString("Rotation", rotation.name());
        }

        @Override
        public void move(int x, int y, int z) {
            super.move(x, y, z);
            origin = origin.offset(x, y, z);
        }

        @Override
        public Rotation getRotation() {
            return rotation;
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                RandomSource random, BoundingBox chunkBounds, ChunkPos chunk, BlockPos pivot) {
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation)
                .setBoundingBox(chunkBounds).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                .setIgnoreEntities(false);
            CastleFurniture.addToPlacement(settings);
            template.placeInWorld(level, origin, pivot, settings, random, 2);
        }
    }
}
