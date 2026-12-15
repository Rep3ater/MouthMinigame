package ladysnake.mouthminigame.common.castle;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ladysnake.mouthminigame.common.block.BeggarDecorBlock;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PursonAndBeggarSystemTest {
    private static final List<String> MENDIGO_BLOCKS = List.of(
        "cardboard_bed",
        "cardboard_box_pile",
        "beggar_tin_cup",
        "beggar_sign",
        "trash_bag_pile",
        "burn_barrel",
        "dirty_mattress",
        "broken_shopping_cart",
        "scrap_tarp_shelter",
        "litter_scatter",
        "eviction_notice_board",
        "milk_crate_seat",
        "stained_concrete",
        "cracked_slum_concrete",
        "exposed_baiano_brick",
        "corrugated_zinc_block",
        "pixacao_graffiti",
        "street_grime_decal",
        "poster_lambe_decal",
        "sewer_grate_decal",
        "tangled_wires"
    );

    @Test
    void pursonStartsWaryWithNegativeDefaultRelationAndBeggarProfileIsConfigured() {
        assertEquals(-6, DialogueNetworking.DEFAULT_PURSON_BOND);
        assertEquals(-6, DialogueNetworking.defaultFriendship(DialogueProfile.PURSON));
        assertEquals(0, DialogueNetworking.defaultFriendship(DialogueProfile.BEGGAR));
        assertEquals(0, DialogueNetworking.defaultFriendship(DialogueProfile.ASMODAY));
        assertEquals("wary", DialogueProfile.responseStanding(DialogueNetworking.DEFAULT_PURSON_BOND));
        assertEquals("neutral", DialogueProfile.responseStanding(0));
        assertEquals(6, DialogueProfile.BEGGAR.loreFragments());
        assertFalse(PartnerHousehold.Activity.forProfile(DialogueProfile.BEGGAR).isEmpty());
        assertEquals(17, BeggarDecorBlock.Preset.values().length);
    }

    @Test
    void allThreeLangFilesContainCompleteBeggarRobberyPursonAndMendigoKeys() throws IOException {
        List<String> requiredKeys = new java.util.ArrayList<>(List.of(
            "entity.kingsrequiem.beggar",
            "entity.kingsrequiem.beggar_robber",
            "item.kingsrequiem.beggar_spawn_egg",
            "item.kingsrequiem.pursons_sword",
            "item.kingsrequiem.pursons_shield",
            "dialogue.kingsrequiem.activity.button.share_scraps",
            "dialogue.kingsrequiem.activity.share_scraps",
            "dialogue.kingsrequiem.beggar.relationship.ask",
            "dialogue.kingsrequiem.beggar.relationship.accept.friendship",
            "dialogue.kingsrequiem.beggar.relationship.accept.romance",
            "dialogue.kingsrequiem.robbery.button.comply",
            "dialogue.kingsrequiem.robbery.button.talk_down",
            "dialogue.kingsrequiem.robbery.button.resist",
            "dialogue.kingsrequiem.robbery.comply_reply",
            "dialogue.kingsrequiem.robbery.comply_broke_reply",
            "dialogue.kingsrequiem.robbery.talk_down_reply",
            "dialogue.kingsrequiem.robbery.resist_reply",
            "dialogue.kingsrequiem.purson.maid_mug_attempt",
            "dialogue.kingsrequiem.purson.maid_mug_resisted",
            "dialogue.kingsrequiem.purson.maid_mug_stole",
            "dialogue.kingsrequiem.purson.maid_mug_recovered",
            "dialogue.kingsrequiem.purson.cleared",
            "dialogue.kingsrequiem.purson.bailout",
            "container.kingsrequiem.npc_inventory",
            "dialogue.kingsrequiem.favor.button.give_item",
            "dialogue.kingsrequiem.gift.beggar.food",
            "dialogue.kingsrequiem.gift.beggar.gear",
            "dialogue.kingsrequiem.gift.purson.valuable",
            "dialogue.kingsrequiem.gift.purson.trash",
            "dialogue.kingsrequiem.gift.knight.gear"
        ));
        for (int i = 0; i < 3; i++) {
            requiredKeys.add("dialogue.kingsrequiem.robbery.intro." + i);
            requiredKeys.add("dialogue.kingsrequiem.guard.execute_robber." + i);
        }
        for (int i = 0; i < 6; i++) {
            requiredKeys.add("dialogue.kingsrequiem.beggar.lore." + i);
            requiredKeys.add("dialogue.kingsrequiem.generated.beggar.lore_answer." + i);
            requiredKeys.add("dialogue.kingsrequiem.generated.beggar.lore_roast." + i);
        }
        for (String block : MENDIGO_BLOCKS) {
            requiredKeys.add("block.kingsrequiem." + block);
            requiredKeys.add("item.kingsrequiem." + block);
        }

        for (String lang : List.of("en_us.json", "en_gb.json", "pt_br.json")) {
            JsonObject obj = readJson("assets/kingsrequiem/lang/" + lang);
            for (String key : requiredKeys) {
                assertTrue(obj.has(key), lang + " missing key: " + key);
                assertFalse(obj.get(key).getAsString().isBlank(), lang + " blank key: " + key);
            }
        }
    }

    @Test
    void animationsModelsBlockstatesLootTablesAndTexturesAreValid() throws IOException {
        JsonObject beggarAnims = readJson("assets/kingsrequiem/player_animations/beggar_animations.json")
            .getAsJsonObject("animations");
        for (String expected : List.of(
            "beggar_sit_beg", "beggar_sleep", "beggar_sit_beg_plead", "beggar_sit_shiver",
            "beggar_sit_cough", "beggar_sit_sign_hold", "beggar_sleep_curled", "beggar_sleep_head_knees",
            "beggar_robber_aim", "guard_spit"
        )) {
            assertTrue(beggarAnims.has(expected), "Missing animation: " + expected);
        }
        for (String animKey : beggarAnims.keySet()) {
            assertEquals(animKey.toLowerCase(Locale.ROOT), animKey, "Animation key must be lowercase: " + animKey);
        }

        JsonObject pursonAnims = readJson("assets/kingsrequiem/player_animations/purson_animations.json")
            .getAsJsonObject("animations");
        assertTrue(pursonAnims.has("purson_arrogant_sit"));

        assertResourceExists("assets/kingsrequiem/textures/item/pursons_sword.png");
        assertResourceExists("assets/kingsrequiem/textures/item/pursons_shield.png");
        assertNotNull(readJson("assets/kingsrequiem/models/item/pursons_sword.json"));
        JsonObject shield = readJson("assets/kingsrequiem/models/item/pursons_shield.json");
        assertTrue(shield.has("overrides"));
        assertNotNull(readJson("assets/kingsrequiem/models/item/pursons_shield_blocking.json"));

        for (String skin : List.of("beggar_1", "beggar_2", "beggar_3", "beggar_robber")) {
            assertResourceExists("assets/kingsrequiem/textures/entity/" + skin + ".png");
            assertResourceExists("assets/kingsrequiem/textures/entity/fresh_moves/" + skin + ".png");
            assertResourceExists("assets/kingsrequiem/textures/entity/fresh_moves/blink/" + skin + ".png");
        }

        for (String block : MENDIGO_BLOCKS) {
            assertResourceExists("assets/kingsrequiem/textures/block/" + block + ".png");
            assertNotNull(readJson("assets/kingsrequiem/blockstates/" + block + ".json"));
            JsonObject blockModel = readJson("assets/kingsrequiem/models/block/" + block + ".json");
            assertValid121Rotations(block, blockModel);
            assertNotNull(readJson("assets/kingsrequiem/models/item/" + block + ".json"));
            assertNotNull(readJson("assets/kingsrequiem/items/" + block + ".json"));
            assertNotNull(readJson("data/kingsrequiem/loot_table/blocks/" + block + ".json"));
        }
    }

    private static void assertValid121Rotations(String modelName, JsonObject model) {
        if (!model.has("elements")) return;
        for (JsonElement element : model.getAsJsonArray("elements")) {
            JsonObject obj = element.getAsJsonObject();
            if (!obj.has("rotation")) continue;
            JsonObject rot = obj.getAsJsonObject("rotation");
            assertTrue(rot.has("axis"), modelName + " rotation missing axis");
            assertTrue(rot.has("angle"), modelName + " rotation missing angle");
            String axis = rot.get("axis").getAsString();
            assertTrue(axis.equals("x") || axis.equals("y") || axis.equals("z"),
                modelName + " invalid rotation axis: " + axis);
            double angle = rot.get("angle").getAsDouble();
            assertTrue(
                angle == -45.0 || angle == -22.5 || angle == 0.0 || angle == 22.5 || angle == 45.0,
                modelName + " invalid 1.21.1 rotation angle: " + angle);
        }
    }

    @Test
    void pursonCastleStructureContainsDecorBlocksPursonBeggarsAndRobbers() throws IOException {
        try (InputStream stream = resource("data/kingsrequiem/structure/purson_castle.nbt")) {
            CompoundTag nbt = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
            ListTag palette = nbt.getList("palette", Tag.TAG_COMPOUND);
            Set<String> blockIds = new HashSet<>();
            for (int i = 0; i < palette.size(); i++) {
                blockIds.add(palette.getCompound(i).getString("Name"));
            }
            for (String block : MENDIGO_BLOCKS) {
                if (!block.endsWith("_concrete")) {
                    assertTrue(blockIds.contains("kingsrequiem:" + block),
                        "purson_castle.nbt missing decorative block: " + block);
                }
            }
            assertTrue(blockIds.contains("kingsrequiem:raw_concrete"));
            assertFalse(blockIds.stream().anyMatch(id -> id.endsWith("_concrete")
                && !id.equals("kingsrequiem:raw_concrete")));
            assertTrue(blockIds.contains("kingsrequiem:destrua_purson"));
            for (int i = 1; i <= 9; i++) assertTrue(blockIds.contains("kingsrequiem:purson_art_" + i));

            ListTag blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
            Set<Integer> concreteColors = new HashSet<>();
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag block = blocks.getCompound(i);
                if (palette.getCompound(block.getInt("state")).getString("Name").equals("kingsrequiem:raw_concrete")) {
                    CompoundTag tint = block.getCompound("nbt");
                    assertEquals("kingsrequiem:raw_concrete", tint.getString("id"));
                    assertTrue(tint.contains("Color", Tag.TAG_INT));
                    concreteColors.add(tint.getInt("Color"));
                }
            }
            assertTrue(concreteColors.size() >= 12);

            ListTag entities = nbt.getList("entities", Tag.TAG_COMPOUND);
            boolean hasPurson = false;
            int beggars = 0;
            int robbers = 0;
            int femaleBeggars = 0;
            int maids = 0;
            for (int i = 0; i < entities.size(); i++) {
                CompoundTag entityTag = entities.getCompound(i).getCompound("nbt");
                String id = entityTag.getString("id");
                if ("kingsrequiem:purson".equals(id)) hasPurson = true;
                if ("kingsrequiem:maid".equals(id)) maids++;
                if ("kingsrequiem:beggar".equals(id)) {
                    beggars++;
                    if (entityTag.getBoolean("BeggarRobber")) robbers++;
                    if (entityTag.getBoolean("NpcFemale")) femaleBeggars++;
                }
            }
            assertTrue(hasPurson, "purson_castle.nbt must contain Purson");
            assertTrue(maids >= 5, "Expected at least 5 Purson maids, got " + maids);
            assertTrue(beggars - robbers >= 50, "Expected at least 50 recruitable beggars");
            assertTrue(femaleBeggars >= 20, "Expected a mix of male and female beggars");
            assertTrue(robbers >= 2, "Expected at least 2 beggar robbers, got " + robbers);
        }
    }

    private static InputStream resource(String path) {
        InputStream stream = PursonAndBeggarSystemTest.class.getClassLoader().getResourceAsStream(path);
        assertNotNull(stream, "Missing classpath resource: " + path);
        return stream;
    }

    private static void assertResourceExists(String path) throws IOException {
        try (InputStream stream = resource(path)) {
            assertTrue(stream.readAllBytes().length > 0, "Empty resource: " + path);
        }
    }

    private static JsonObject readJson(String path) throws IOException {
        try (InputStream stream = resource(path);
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            assertTrue(parsed.isJsonObject(), "Expected JSON object at " + path);
            return parsed.getAsJsonObject();
        }
    }
}
