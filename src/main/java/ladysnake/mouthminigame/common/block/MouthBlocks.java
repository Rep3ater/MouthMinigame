package ladysnake.mouthminigame.common.block;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.block.BeggarDecorBlock.Preset;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.wake.WakeReactiveBlock;
import ladysnake.mouthminigame.common.wake.WakeSurfaceProperties;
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
    public static final DeferredBlock<WakeReactiveBlock> RIPPLE_FLOOR = BLOCKS.register(
        "ripple_floor",
        () -> new WakeReactiveBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).sound(SoundType.GLASS),
            WakeSurfaceProperties.WATER_LIKE
        )
    );

    public static final DeferredBlock<BeggarDecorBlock> CARDBOARD_BED = registerBeggarDecor(
        "cardboard_bed", Preset.CARDBOARD_BED, SoundType.WOOL, 0.4F, 0);
    public static final DeferredBlock<BeggarDecorBlock> CARDBOARD_BOX_PILE = registerBeggarDecor(
        "cardboard_box_pile", Preset.CARDBOARD_BOX_PILE, SoundType.WOOD, 0.5F, 0);
    public static final DeferredBlock<BeggarDecorBlock> BEGGAR_TIN_CUP = registerBeggarDecor(
        "beggar_tin_cup", Preset.BEGGAR_TIN_CUP, SoundType.METAL, 0.4F, 0);
    public static final DeferredBlock<BeggarDecorBlock> BEGGAR_SIGN = registerBeggarDecor(
        "beggar_sign", Preset.BEGGAR_SIGN, SoundType.WOOD, 0.4F, 0);
    public static final DeferredBlock<BeggarDecorBlock> TRASH_BAG_PILE = registerBeggarDecor(
        "trash_bag_pile", Preset.TRASH_BAG_PILE, SoundType.WOOL, 0.5F, 0);
    public static final DeferredBlock<BeggarDecorBlock> BURN_BARREL = registerBeggarDecor(
        "burn_barrel", Preset.BURN_BARREL, SoundType.METAL, 1.5F, 11);
    public static final DeferredBlock<BeggarDecorBlock> DIRTY_MATTRESS = registerBeggarDecor(
        "dirty_mattress", Preset.DIRTY_MATTRESS, SoundType.WOOL, 0.5F, 0);
    public static final DeferredBlock<BeggarDecorBlock> BROKEN_SHOPPING_CART = registerBeggarDecor(
        "broken_shopping_cart", Preset.BROKEN_SHOPPING_CART, SoundType.METAL, 1.2F, 0);
    public static final DeferredBlock<BeggarDecorBlock> SCRAP_TARP_SHELTER = registerBeggarDecor(
        "scrap_tarp_shelter", Preset.SCRAP_TARP_SHELTER, SoundType.WOOL, 0.6F, 0);
    public static final DeferredBlock<BeggarDecorBlock> LITTER_SCATTER = registerBeggarDecor(
        "litter_scatter", Preset.LITTER_SCATTER, SoundType.WOOL, 0.2F, 0);
    public static final DeferredBlock<BeggarDecorBlock> EVICTION_NOTICE_BOARD = registerBeggarDecor(
        "eviction_notice_board", Preset.EVICTION_NOTICE_BOARD, SoundType.WOOD, 0.8F, 0);
    public static final DeferredBlock<BeggarDecorBlock> MILK_CRATE_SEAT = registerBeggarDecor(
        "milk_crate_seat", Preset.MILK_CRATE_SEAT, SoundType.WOOD, 0.6F, 0);
    public static final DeferredBlock<RawConcreteBlock> RAW_CONCRETE = BLOCKS.register(
        "raw_concrete", () -> new RawConcreteBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GRAY_CONCRETE)));
    public static final DeferredItem<BlockItem> RAW_CONCRETE_ITEM = ITEMS.register(
        "raw_concrete", () -> new BlockItem(RAW_CONCRETE.get(), new Item.Properties()));

    public static final DeferredBlock<Block> STAINED_CONCRETE = BLOCKS.register(
        "stained_concrete", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.GRAY_CONCRETE)));
    public static final DeferredBlock<Block> CRACKED_SLUM_CONCRETE = BLOCKS.register(
        "cracked_slum_concrete", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.GRAY_CONCRETE)));
    public static final DeferredBlock<Block> EXPOSED_BAIANO_BRICK = BLOCKS.register(
        "exposed_baiano_brick", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.BRICKS)));
    public static final DeferredBlock<Block> CORRUGATED_ZINC_BLOCK = BLOCKS.register(
        "corrugated_zinc_block", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.5F, 6.0F)));
    public static final DeferredBlock<BeggarDecorBlock> PIXACAO_GRAFFITI = registerBeggarDecor(
        "pixacao_graffiti", Preset.PIXACAO_GRAFFITI, SoundType.STONE, 0.1F, 0);
    public static final DeferredBlock<BeggarDecorBlock> STREET_GRIME_DECAL = registerBeggarDecor(
        "street_grime_decal", Preset.STREET_GRIME_DECAL, SoundType.STONE, 0.1F, 0);
    public static final DeferredBlock<BeggarDecorBlock> POSTER_LAMBE_DECAL = registerBeggarDecor(
        "poster_lambe_decal", Preset.POSTER_LAMBE_DECAL, SoundType.WOOL, 0.1F, 0);
    public static final DeferredBlock<BeggarDecorBlock> SEWER_GRATE_DECAL = registerBeggarDecor(
        "sewer_grate_decal", Preset.SEWER_GRATE_DECAL, SoundType.METAL, 1.2F, 0);
    public static final DeferredBlock<BeggarDecorBlock> TANGLED_WIRES = registerBeggarDecor(
        "tangled_wires", Preset.TANGLED_WIRES, SoundType.METAL, 0.3F, 0);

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
    public static final DeferredItem<BlockItem> RIPPLE_FLOOR_ITEM = ITEMS.register(
        "ripple_floor", () -> new BlockItem(RIPPLE_FLOOR.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> CARDBOARD_BED_ITEM = registerDecorItem("cardboard_bed", CARDBOARD_BED);
    public static final DeferredItem<BlockItem> CARDBOARD_BOX_PILE_ITEM = registerDecorItem("cardboard_box_pile", CARDBOARD_BOX_PILE);
    public static final DeferredItem<BlockItem> BEGGAR_TIN_CUP_ITEM = registerDecorItem("beggar_tin_cup", BEGGAR_TIN_CUP);
    public static final DeferredItem<BlockItem> BEGGAR_SIGN_ITEM = registerDecorItem("beggar_sign", BEGGAR_SIGN);
    public static final DeferredItem<BlockItem> TRASH_BAG_PILE_ITEM = registerDecorItem("trash_bag_pile", TRASH_BAG_PILE);
    public static final DeferredItem<BlockItem> BURN_BARREL_ITEM = registerDecorItem("burn_barrel", BURN_BARREL);
    public static final DeferredItem<BlockItem> DIRTY_MATTRESS_ITEM = registerDecorItem("dirty_mattress", DIRTY_MATTRESS);
    public static final DeferredItem<BlockItem> BROKEN_SHOPPING_CART_ITEM = registerDecorItem("broken_shopping_cart", BROKEN_SHOPPING_CART);
    public static final DeferredItem<BlockItem> SCRAP_TARP_SHELTER_ITEM = registerDecorItem("scrap_tarp_shelter", SCRAP_TARP_SHELTER);
    public static final DeferredItem<BlockItem> LITTER_SCATTER_ITEM = registerDecorItem("litter_scatter", LITTER_SCATTER);
    public static final DeferredItem<BlockItem> EVICTION_NOTICE_BOARD_ITEM = registerDecorItem("eviction_notice_board", EVICTION_NOTICE_BOARD);
    public static final DeferredItem<BlockItem> MILK_CRATE_SEAT_ITEM = registerDecorItem("milk_crate_seat", MILK_CRATE_SEAT);
    public static final DeferredItem<BlockItem> STAINED_CONCRETE_ITEM = ITEMS.register(
        "stained_concrete", () -> new BlockItem(STAINED_CONCRETE.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> CRACKED_SLUM_CONCRETE_ITEM = ITEMS.register(
        "cracked_slum_concrete", () -> new BlockItem(CRACKED_SLUM_CONCRETE.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> EXPOSED_BAIANO_BRICK_ITEM = ITEMS.register(
        "exposed_baiano_brick", () -> new BlockItem(EXPOSED_BAIANO_BRICK.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> CORRUGATED_ZINC_BLOCK_ITEM = ITEMS.register(
        "corrugated_zinc_block", () -> new BlockItem(CORRUGATED_ZINC_BLOCK.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> PIXACAO_GRAFFITI_ITEM = registerDecorItem("pixacao_graffiti", PIXACAO_GRAFFITI);
    public static final DeferredItem<BlockItem> STREET_GRIME_DECAL_ITEM = registerDecorItem("street_grime_decal", STREET_GRIME_DECAL);
    public static final DeferredItem<BlockItem> POSTER_LAMBE_DECAL_ITEM = registerDecorItem("poster_lambe_decal", POSTER_LAMBE_DECAL);
    public static final DeferredItem<BlockItem> SEWER_GRATE_DECAL_ITEM = registerDecorItem("sewer_grate_decal", SEWER_GRATE_DECAL);
    public static final DeferredItem<BlockItem> TANGLED_WIRES_ITEM = registerDecorItem("tangled_wires", TANGLED_WIRES);

    public record Poster(DeferredBlock<BeggarDecorBlock> block, DeferredItem<BlockItem> item) {}

    private static Poster poster(String id) {
        var block = registerBeggarDecor(id, Preset.POSTER_LAMBE_DECAL, SoundType.WOOL, 0.1F, 0);
        return new Poster(block, registerDecorItem(id, block));
    }

    public static final Poster DESTRUA_PURSON = poster("destrua_purson");
    public static final java.util.List<Poster> ART_POSTERS = java.util.stream.IntStream.rangeClosed(1, 9)
        .mapToObj(index -> poster("purson_art_" + index))
        .collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(), posters -> {
            posters.add(DESTRUA_PURSON);
            return java.util.List.copyOf(posters);
        }));

    private static DeferredBlock<BeggarDecorBlock> registerBeggarDecor(
        String id, Preset preset, SoundType sound, float strength, int lightLevel
    ) {
        return BLOCKS.register(id, () -> new BeggarDecorBlock(
            BlockBehaviour.Properties.of()
                .strength(strength)
                .sound(sound)
                .noOcclusion()
                .lightLevel(state -> lightLevel),
            preset
        ));
    }

    private static DeferredItem<BlockItem> registerDecorItem(String id, DeferredBlock<BeggarDecorBlock> block) {
        return ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static final DeferredItem<DeferredSpawnEggItem> BELETH_SPAWN_EGG = ITEMS.register(
        "beleth_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.BELETH, 0x5E296E, 0xF3C75D, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> PURSON_SPAWN_EGG = ITEMS.register(
        "purson_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.PURSON, 0x203C37, 0xA7BF79, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MAID_SPAWN_EGG = ITEMS.register(
        "maid_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.MAID, 0xE8DCCB, 0x6B355A, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> KNIGHT_SPAWN_EGG = ITEMS.register(
        "knight_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.KNIGHT, 0x454B55, 0xC6A65B, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BEGGAR_SPAWN_EGG = ITEMS.register(
        "beggar_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.BEGGAR, 0x4E4C49, 0x9C9890, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> BULL_DEMON_SPAWN_EGG = ITEMS.register(
        "bull_demon_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.BULL_DEMON, 0xD96B14, 0xF5D142, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SWORD_SHIELD_SPAWN_EGG = ITEMS.register(
        "sword_shield_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.SWORD_SHIELD, 0x3A3D52, 0xE67E22, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MACE_PVPER_SPAWN_EGG = ITEMS.register(
        "mace_pvper_spawn_egg", () -> new DeferredSpawnEggItem(MouthEntities.MACE_PVPER, 0xF5D142, 0x3B4C73, new Item.Properties()));

    private MouthBlocks() {}
}
