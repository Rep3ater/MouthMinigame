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
    public static final DeferredBlock<Block> CRISTAL_BALL = BLOCKS.register(
        "cristal_ball", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).sound(SoundType.GLASS)));
    public static final DeferredBlock<Block> PARTY_CARPET = BLOCKS.register(
        "party_carpet", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.WHITE_WOOL)));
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
    public static final DeferredItem<BlockItem> CRISTAL_BALL_ITEM = ITEMS.register(
        "cristal_ball", () -> new BlockItem(CRISTAL_BALL.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> PARTY_CARPET_ITEM = ITEMS.register(
        "party_carpet", () -> new BlockItem(PARTY_CARPET.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> UPSIDE_DOWN_IRON_DOOR_ITEM = ITEMS.register(
        "upside_down_iron_door", () -> new BlockItem(UPSIDE_DOWN_IRON_DOOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> VODKA_SHOT_ITEM = ITEMS.register(
        "vodka_shot", () -> new BlockItem(VODKA_SHOT.get(), new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> BELETH_SPAWN_EGG = ITEMS.register(
        "beleth_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.BELETH, 0x5E296E, 0xF3C75D, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> PURSON_SPAWN_EGG = ITEMS.register(
        "purson_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.PURSON, 0x203C37, 0xA7BF79, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MAID_SPAWN_EGG = ITEMS.register(
        "maid_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.MAID, 0xE8DCCB, 0x6B355A, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> KNIGHT_SPAWN_EGG = ITEMS.register(
        "knight_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.KNIGHT, 0x454B55, 0xC6A65B, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> BULL_DEMON_SPAWN_EGG = ITEMS.register(
        "bull_demon_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.BULL_DEMON, 0xD96B14, 0xF5D142, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SWORD_SHIELD_SPAWN_EGG = ITEMS.register(
        "sword_shield_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.SWORD_SHIELD, 0x3A3D52, 0xE67E22, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MACE_PVPER_SPAWN_EGG = ITEMS.register(
        "mace_pvper_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.MACE_PVPER, 0xF5D142, 0x3B4C73, new Item.Properties()));

    private MouthBlocks() {}
}
