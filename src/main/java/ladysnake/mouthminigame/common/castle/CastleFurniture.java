package ladysnake.mouthminigame.common.castle;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** Fits packs' furniture over the vanilla version stored in the castle template. */
public final class CastleFurniture extends StructureProcessor {
    static final CastleFurniture INSTANCE = new CastleFurniture();
    private static final DeferredRegister<StructureProcessorType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, MouthMinigameMod.MOD_ID);
    private static final Supplier<StructureProcessorType<CastleFurniture>> TYPE =
        TYPES.register("castle_furniture", () -> () -> MapCodec.unit(INSTANCE));
    private static final String FURNITURE = "KingsRequiemFurniture";
    private static final Logger LOGGER = LogUtils.getLogger();
    private final Map<String, Optional<BlockState>> furnitureStates = new ConcurrentHashMap<>();

    static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    public static void addToPlacement(StructurePlaceSettings settings) {
        if (!settings.getProcessors().contains(INSTANCE)) settings.addProcessor(INSTANCE);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE.get();
    }

    @Override
    public StructureTemplate.StructureBlockInfo process(
        LevelReader level, BlockPos origin, BlockPos pivot,
        StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo current,
        StructurePlaceSettings settings, StructureTemplate template
    ) {
        if (current.nbt() == null || !current.nbt().contains(FURNITURE)
            || (settings.getBoundingBox() != null && !settings.getBoundingBox().isInside(current.pos()))) {
            return current;
        }
        BlockState state = furnitureStates.computeIfAbsent(current.nbt().getString(FURNITURE),
            CastleFurniture::findFurniture).orElse(current.state());
        return new StructureTemplate.StructureBlockInfo(current.pos(), state, null);
    }

    private static Optional<BlockState> findFurniture(String furniture) {
        String blockName = furniture.split("\\[", 2)[0];
        ResourceLocation id = ResourceLocation.tryParse(blockName);
        if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
            try {
                return Optional.of(BlockStateParser.parseForBlock(
                    BuiltInRegistries.BLOCK.asLookup(), furniture, false).blockState());
            } catch (CommandSyntaxException e) {
                LOGGER.warn("Using the vanilla castle furnishing for {}: {}", furniture, e.getMessage());
            }
        }
        return Optional.empty();
    }
}
