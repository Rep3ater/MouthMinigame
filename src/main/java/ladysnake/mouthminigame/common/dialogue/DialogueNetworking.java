package ladysnake.mouthminigame.common.dialogue;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import ladysnake.mouthminigame.common.dialogue.LingoDictionary.Category;
import ladysnake.mouthminigame.common.entity.DialogueNpc;
import ladysnake.mouthminigame.common.network.VodkaShotNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class DialogueNetworking {
    private static final String FRIENDSHIPS = "kingsrequiem_friendships";
    private static final Map<ServerPlayer, Session> SESSIONS = new HashMap<>();
    private static Consumer<View> clientHandler = view -> {};
    private static int nextToken;

    private DialogueNetworking() {}

    public static void setClientHandler(Consumer<View> handler) {
        clientHandler = handler;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("4.0.0");
        registrar.playToClient(View.TYPE, View.CODEC, (view, context) -> clientHandler.accept(view));
        registrar.playToServer(Choice.TYPE, Choice.CODEC, (choice, context) -> {
            if (context.player() instanceof ServerPlayer player) choose(player, choice);
        });
    }

    public static boolean canTalk(Entity player, Entity npc) {
        if (!player.isAlive() || player.isSpectator() || !npc.isAlive() || player.level() != npc.level()) return false;
        if (npc instanceof DialogueNpc speaker && speaker.getTarget() != null) return false;
        Vec3 eye = player.getEyePosition();
        return npc.getBoundingBox().distanceToSqr(eye) <= 25;
    }

    public static boolean isSpeaking(DialogueNpc npc) {
        return SESSIONS.entrySet().stream()
            .anyMatch(entry -> entry.getValue().npc() == npc && canTalk(entry.getKey(), npc));
    }

    public static void open(ServerPlayer player, Entity npc) {
        DialogueProfile profile = DialogueProfile.of(npc);
        if (profile == null || !canTalk(player, npc)) return;
        int score = friendship(player, npc);
        int variation = npc.getRandom().nextInt(DialogueProfile.GREETINGS_PER_STANDING);
        int[] lastLines = new int[Tone.values().length];
        Arrays.fill(lastLines, -1);
        var lingo = npc.getRandom().nextInt(4) == 0
            ? LingoDictionary.get(player.getServer()).sample(npc.getRandom(), Category.PERSON) : null;
        String reply = lingo == null ? profile.key() + DialogueProfile.standing(score) + ".hello." + variation
            : lingoKey(profile, "daily", lingo);
        send(player, npc, score, reply, "", "", lingo, 0, lastLines);
    }

    private static void choose(ServerPlayer player, Choice choice) {
        Session session = SESSIONS.get(player);
        if (session == null) return;
        if (choice.tone() == -1) {
            if (choice.token() == session.token() || choice.token() == session.previousToken()) {
                SESSIONS.remove(player);
            }
            return;
        }
        if (session.token() != choice.token()) return;
        Entity npc = session.npc();
        if (!canTalk(player, npc) || player.serverLevel().getEntity(npc.getId()) != npc) {
            SESSIONS.remove(player);
            return;
        }
        Tone[] tones = Tone.values();
        if (choice.tone() < 0 || choice.tone() >= tones.length) return;

        DialogueProfile profile = DialogueProfile.of(npc);
        Tone tone = tones[choice.tone()];
        int score = friendship(player, npc);
        if (tone == Tone.TOAST && (profile != DialogueProfile.BELETH || score < 8)) return;
        int[] lastLines = session.lastLines();
        int last = lastLines[choice.tone()];
        int count = profile.linesPerTone();
        int option = npc.getRandom().nextInt(last == -1 ? count : count - 1);
        if (last != -1 && option >= last) option++;
        lastLines[choice.tone()] = option;

        String suffix = choice.tone() + "." + option;
        String response = profile.key() + DialogueProfile.responseStanding(score) + "." + suffix;
        String aside = score >= 22 ? profile.key() + DialogueProfile.standing(score)
            + ".aside." + tone.ordinal() + "." + option % 3 : "";
        String playerLine = profile.key() + "choice." + suffix;
        String context = switch (tone) {
            case HOSTILE -> "argument";
            case QUESTION, STORY -> "story";
            case TOAST -> "gift";
            case FRIENDLY, PRAISE -> "bond";
            case NEUTRAL -> "daily";
        };
        Category preferred = switch (tone) {
            case HOSTILE, PRAISE -> Category.PERSON;
            case TOAST -> Category.THING;
            case STORY, FRIENDLY -> Category.ACTIVITY;
            case NEUTRAL, QUESTION -> Category.OTHER;
        };
        var lingo = npc.getRandom().nextInt(tone == Tone.STORY ? 2 : 4) == 0
            ? LingoDictionary.get(player.getServer()).sample(npc.getRandom(), preferred) : null;
        int bonus = 0;
        if (lingo != null) {
            response = lingoKey(profile, context, lingo);
            if (tone == Tone.FRIENDLY || tone == Tone.PRAISE) {
                var used = player.getPersistentData().getCompound("kingsrequiem_lingo_known");
                if (used.getInt(lingo.id()) != lingo.serial()) {
                    used.putInt(lingo.id(), lingo.serial());
                    player.getPersistentData().put("kingsrequiem_lingo_known", used);
                    bonus = 2;
                }
            }
        }
        if (tone == Tone.TOAST) {
            boolean offered = npc instanceof DialogueNpc beleth && beleth.offerShots(player);
            if (!offered) {
                response = profile.key() + "toast_wait";
                lingo = null;
            }
        }
        if (npc instanceof DialogueNpc speaker) speaker.react(tone);
        VodkaShotNetworking.playGesture(player, switch (tone) {
            case HOSTILE -> "dialogue_point";
            case FRIENDLY, PRAISE, TOAST -> "dialogue_greet";
            default -> "dialogue_explain";
        });
        var history = npc.getPersistentData().getCompound("kingsrequiem_bond_history");
        var progress = history.getCompound(player.getStringUUID());
        if (tone == Tone.HOSTILE && profile.enjoysProvocation(score)) {
            response = profile.key() + "banter." + option;
            lingo = null;
        }
        boolean revealsLore = tone == Tone.STORY && switch (profile) {
            case ASMODAY -> score == DialogueProfile.MAX_BOND;
            case BELETH -> npc instanceof DialogueNpc speaker && speaker.isVeryDrunk();
<<<<<<< Updated upstream
            case PURSON, MAID, KNIGHT -> score >= 22;
=======
            case PURSON -> score >= 22;
>>>>>>> Stashed changes
        };
        if (revealsLore) {
            int fragments = profile.loreFragments();
            int chapter = Mth.clamp(progress.getInt("chapter"), 0, fragments - 1);
            response = profile.key() + "lore." + chapter;
            playerLine = profile.key() + "lore.prompt." + (chapter == 0 ? 0 : 1 + (chapter - 1) % 3);
            progress.putInt("chapter", (chapter + 1) % fragments);
            lingo = null;
            aside = "";
        }
        int change = profile.influence(tone, option, score) + bonus;
        if (tone == Tone.TOAST && response.endsWith("toast_wait")) change = 0;
        if (change > 0) {
            long now = npc.level().getGameTime();
            String cooldown = "tone_" + tone.name();
            if (now < progress.getLong(cooldown)) {
                change = 0;
            } else {
                progress.putLong(cooldown, now + (score >= 20 ? 2400 : 400));
                if (score >= 20) change = Math.min(change, 1);
            }
        }
        history.put(player.getStringUUID(), progress);
        npc.getPersistentData().put("kingsrequiem_bond_history", history);
        int updated = Mth.clamp(score + change, -20, DialogueProfile.MAX_BOND);
        CompoundTag friendships = npc.getPersistentData().getCompound(FRIENDSHIPS);
        friendships.putInt(player.getStringUUID(), updated);
        npc.getPersistentData().put(FRIENDSHIPS, friendships);
        send(player, npc, updated, response, playerLine, aside, lingo, choice.token(), lastLines);
    }

    private static String lingoKey(DialogueProfile profile, String context, LingoDictionary.Entry entry) {
        return profile.key() + "lingo." + context + "." + entry.category().key();
    }

    private static int friendship(ServerPlayer player, Entity npc) {
        return npc.getPersistentData().getCompound(FRIENDSHIPS).getInt(player.getStringUUID());
    }

    private static void send(ServerPlayer player, Entity npc, int score, String reply, String playerLine, String aside,
                             LingoDictionary.Entry lingo, int previousToken, int[] lastLines) {
        int token = ++nextToken;
        if (token == 0) token = ++nextToken;
        SESSIONS.put(player, new Session(npc, token, previousToken, lastLines));
        PacketDistributor.sendToPlayer(player, new View(npc.getId(), token, previousToken, score, reply, playerLine, aside,
            lingo == null ? "" : lingo.displayText(), lingo == null ? "" : lingo.spokenText()));
    }

    public static void tick(MinecraftServer server) {
        SESSIONS.entrySet().removeIf(entry -> {
            ServerPlayer player = entry.getKey();
            Entity npc = entry.getValue().npc();
            return player.getServer() != server || server.getPlayerList().getPlayer(player.getUUID()) != player
                || !canTalk(player, npc);
        });
    }

    private record Session(Entity npc, int token, int previousToken, int[] lastLines) {}

    public record View(int entityId, int token, int previousToken, int score, String reply,
                       String playerLine, String aside, String lingo, String pronunciation) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(MouthMinigameMod.id("dialogue_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of(
            (buf, view) -> {
                buf.writeVarInt(view.entityId()).writeVarInt(view.token()).writeVarInt(view.previousToken())
                    .writeVarInt(view.score()).writeUtf(view.reply()).writeUtf(view.playerLine()).writeUtf(view.aside())
                    .writeUtf(view.lingo(), 64).writeUtf(view.pronunciation(), 64);
            },
            buf -> new View(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(64), buf.readUtf(64)));

        @Override
        public Type<View> type() {
            return TYPE;
        }
    }

    public record Choice(int token, int tone) implements CustomPacketPayload {
        public static final Type<Choice> TYPE = new Type<>(MouthMinigameMod.id("dialogue_choice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choice> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Choice::token,
            ByteBufCodecs.VAR_INT, Choice::tone,
            Choice::new
        );

        @Override
        public Type<Choice> type() {
            return TYPE;
        }
    }
}
