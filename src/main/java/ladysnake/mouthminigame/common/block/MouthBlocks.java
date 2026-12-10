package ladysnake.mouthminigame.common.block;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MouthBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MouthMinigameMod.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MouthMinigameMod.MOD_ID);

    public static final DeferredBlock<Block> FLOOR = BLOCKS.register(
        "floor", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredBlock<Block> WALL = BLOCKS.register(
        "wall", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredBlock<Block> TOP_WALL = BLOCKS.register(
        "top_wall", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredBlock<Block> CEILING = BLOCKS.register(
        "ceiling", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredBlock<UpsideDownIronDoorBlock> UPSIDE_DOWN_IRON_DOOR = BLOCKS.register(
        "upside_down_iron_door", () -> new UpsideDownIronDoorBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_DOOR)));

    public static final DeferredBlock<VodkaShotBlock> VODKA_SHOT = BLOCKS.register(
        "vodka_shot",
        () -> new VodkaShotBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)
            .strength(0.3F)
            .sound(SoundType.GLASS)
            .noOcclusion())
    );

    public static final DeferredItem<BlockItem> FLOOR_ITEM = ITEMS.register(
        "floor", () -> new BlockItem(FLOOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> WALL_ITEM = ITEMS.register(
        "wall", () -> new BlockItem(WALL.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> TOP_WALL_ITEM = ITEMS.register(
        "top_wall", () -> new BlockItem(TOP_WALL.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> CEILING_ITEM = ITEMS.register(
        "ceiling", () -> new BlockItem(CEILING.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> UPSIDE_DOWN_IRON_DOOR_ITEM = ITEMS.register(
        "upside_down_iron_door", () -> new BlockItem(UPSIDE_DOWN_IRON_DOOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> VODKA_SHOT_ITEM = ITEMS.register(
        "vodka_shot", () -> new BlockItem(VODKA_SHOT.get(), new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> BULL_DEMON_SPAWN_EGG = ITEMS.register(
        "bull_demon_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.BULL_DEMON, 0xD96B14, 0xF5D142, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SWORD_SHIELD_SPAWN_EGG = ITEMS.register(
        "sword_shield_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.SWORD_SHIELD, 0x3A3D52, 0xE67E22, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MACE_PVPER_SPAWN_EGG = ITEMS.register(
        "mace_pvper_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.MACE_PVPER, 0xF5D142, 0x3B4C73, new Item.Properties()));

    private MouthBlocks() {}
}
