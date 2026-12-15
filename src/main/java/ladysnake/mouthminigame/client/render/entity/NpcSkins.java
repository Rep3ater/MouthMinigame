package ladysnake.mouthminigame.client.render.entity;

import java.util.Map;
import java.util.concurrent.Future;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

final class NpcSkins {
    private static final String DIRECTORY = "textures/entity/fresh_moves/";
    private static final String OLD_DIRECTORY = "textures/entity/";
    private static final Map<String, Appearance> STAFF = Map.ofEntries(
        staff("asmoday_player", false), staff("beleth", true),
        staff("guarda_asmoday", false), staff("guard_purson", false),
        staff("maid", true), staff("maid_masculino", true),
        staff("maid_bethany_fem", true), staff("maid_masc_beth", true),
        staff("maid_female_purson", true), staff("maid_male_purson", true),
        staff("guard_beleth", false), staff("guard_baal", false),
        staff("baal_knight", false), staff("baal_maid", true),
        staff("baal_citizen", true), staff("baal_citizen2", true), staff("baal_citizen3", false),
        staff("baal_citizen4", false), staff("baal_citizen5", false),
        staff("beggar_1", false), staff("beggar_2", true), staff("beggar_3", false),
        staff("beggar_robber", false),
        staff("beggar_female_1", true), staff("beggar_female_2", true),
        staff("beggar_punk_female", true), staff("beggar_punk_male", false)
    );

    private NpcSkins() {}

    static Appearance resolve(DialogueNpc npc, ResourceLocation fallback, boolean fallbackSlim) {
        var profile = npc.getRestoredSkinProfile();
        if (profile != null) {
            var loading = Minecraft.getInstance().getSkinManager().getOrLoad(profile);
            PlayerSkin skin = loading.state() == Future.State.SUCCESS ? loading.resultNow() : null;
            if (skin != null && skin.textureUrl() != null) {
                return new Appearance(skin.texture(), skin.model() == PlayerSkin.Model.SLIM, null);
            }
        }
        ResourceLocation selected = npc.getCustomSkin();
        if (selected == null) {
            if (npc.getType() == MouthEntities.MAID.get()) return STAFF.get("maid.png");
            if (npc.getType() == MouthEntities.KNIGHT.get()) return STAFF.get("guarda_asmoday.png");
            selected = fallback;
        }
        String path = selected.getPath();
        if (MouthMinigameMod.MOD_ID.equals(selected.getNamespace()) && path.startsWith(OLD_DIRECTORY)) {
            String file = path.startsWith(DIRECTORY) ? path.substring(DIRECTORY.length())
                : path.substring(OLD_DIRECTORY.length());
            if (npc.getType() == MouthEntities.KNIGHT.get() && file.equals("guard_baal.png")) {
                return STAFF.get("baal_knight.png");
            }
            if (npc.getType() == MouthEntities.MAID.get()
                && (file.equals("maid_female_baal.png") || file.equals("maid_male_baal.png"))) {
                return STAFF.get("baal_maid.png");
            }
            Appearance staff = STAFF.get(file);
            if (staff != null) return staff;
            if (path.startsWith(DIRECTORY)) {
                return new Appearance(selected, file.startsWith("slim/") || file.contains("/slim/"), fresh("blink/" + file));
            }
        }
        return new Appearance(selected, fallbackSlim, null);
    }

    private static Map.Entry<String, Appearance> staff(String name, boolean slim) {
        String file = name + ".png";
        return Map.entry(file, new Appearance(fresh(file), slim, fresh("blink/" + file)));
    }

    private static ResourceLocation fresh(String file) {
        return MouthMinigameMod.id(DIRECTORY + file);
    }

    record Appearance(ResourceLocation texture, boolean slim, ResourceLocation blink) {
        ResourceLocation textureFor(DialogueNpc npc) {
            if (blink == null) return texture;
            int seed = npc.getUUID().hashCode();
            int phase = Math.floorMod(npc.tickCount + seed, 53 + Math.floorMod(seed, 31));
            return phase < 2 && Minecraft.getInstance().getResourceManager().getResource(blink).isPresent()
                ? blink : texture;
        }
    }
}
