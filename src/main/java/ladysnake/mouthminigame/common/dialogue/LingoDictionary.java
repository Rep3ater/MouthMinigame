package ladysnake.mouthminigame.common.dialogue;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class LingoDictionary extends SavedData {
    public static final int CAPACITY = 50;
    private static final Factory<LingoDictionary> FACTORY =
        new Factory<>(LingoDictionary::new, LingoDictionary::load);
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private int nextSerial = 1;
    private int celebrated;

    public enum Category {
        PERSON, THING, ACTIVITY, OTHER;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Entry(String id, Category category, String spelling, String pronunciation, String article,
                        int serial) {
        public String spokenText() {
            return withArticle(pronunciation);
        }

        public String displayText() {
            return withArticle(spelling);
        }

        private String withArticle(String text) {
            return article.isEmpty() ? text : article + " " + text;
        }
    }

    public static LingoDictionary get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "kingsrequiem_lingo");
    }

    public Entry get(String id) {
        return entries.get(id);
    }

    public Collection<Entry> entries() {
        return entries.values();
    }

    public int add(String id, Category category, String spelling, String pronunciation, String article) {
        entries.put(id, new Entry(id, category, spelling, pronunciation, article, nextSerial++));
        int count = entries.size();
        int milestone = count >= 50 ? 50 : count >= 20 ? 20 : 0;
        int unlocked = milestone > celebrated ? milestone : 0;
        celebrated = Math.max(celebrated, milestone);
        setDirty();
        return unlocked;
    }

    public void pronounce(Entry entry, String pronunciation) {
        entries.put(entry.id(), new Entry(entry.id(), entry.category(), entry.spelling(), pronunciation,
            entry.article(), entry.serial()));
        setDirty();
    }

    public void changeArticle(Entry entry, String article) {
        entries.put(entry.id(), new Entry(entry.id(), entry.category(), entry.spelling(), entry.pronunciation(),
            article, entry.serial()));
        setDirty();
    }

    public void awardMilestones(ServerPlayer player) {
        if (celebrated >= 20) award(player, "lingo_silver");
        if (celebrated >= 50) award(player, "lingo_gold");
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            get(player.serverLevel().getServer()).awardMilestones(player);
        }
    }

    private static void award(ServerPlayer player, String goal) {
        var advancement = player.serverLevel().getServer().getAdvancements().get(MouthMinigameMod.id(goal));
        if (advancement != null) player.getAdvancements().award(advancement, "milestone");
    }

    public boolean delete(String id) {
        if (entries.remove(id) == null) return false;
        setDirty();
        return true;
    }

    public Entry sample(RandomSource random, Category preferred) {
        if (entries.isEmpty()) return null;
        var candidates = new ArrayList<Entry>();
        for (Entry entry : entries.values()) {
            if (entry.category() == preferred) candidates.add(entry);
        }
        if (candidates.isEmpty()) candidates.addAll(entries.values());
        return candidates.get(random.nextInt(candidates.size()));
    }

    private static LingoDictionary load(CompoundTag tag, HolderLookup.Provider registries) {
        var dictionary = new LingoDictionary();
        dictionary.nextSerial = Math.max(1, tag.getInt("NextSerial"));
        dictionary.celebrated = tag.getInt("Celebrated");
        for (Tag element : tag.getList("Entries", Tag.TAG_COMPOUND)) {
            CompoundTag data = (CompoundTag) element;
            Category category = Category.valueOf(data.getString("Category"));
            String id = data.getString("Id");
            dictionary.entries.put(id, new Entry(id, category, data.getString("Spelling"),
                data.getString("Pronunciation"), data.getString("Article"), data.getInt("Serial")));
        }
        return dictionary;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : entries.values()) {
            CompoundTag data = new CompoundTag();
            data.putString("Id", entry.id());
            data.putString("Category", entry.category().name());
            data.putString("Spelling", entry.spelling());
            data.putString("Pronunciation", entry.pronunciation());
            data.putString("Article", entry.article());
            data.putInt("Serial", entry.serial());
            list.add(data);
        }
        tag.put("Entries", list);
        tag.putInt("NextSerial", nextSerial);
        tag.putInt("Celebrated", celebrated);
        return tag;
    }
}
