package ladysnake.mouthminigame.common.dialogue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.castle.DialogueNpc.Gesture;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold.Activity;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import ladysnake.mouthminigame.common.dialogue.LingoDictionary.Category;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold.Action;
import ladysnake.mouthminigame.common.dialogue.ProceduralDialogue.Exchange;
import ladysnake.mouthminigame.common.dialogue.ProceduralDialogue.LastReply;
import ladysnake.mouthminigame.common.dialogue.ProceduralDialogue.TopicTurn;
import ladysnake.mouthminigame.common.drunk.VodkaShotNetworking;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.BeggarEntity;
import ladysnake.mouthminigame.common.entity.PursonEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

public final class DialogueNetworking {
    private static final String FRIENDSHIPS = "kingsrequiem_friendships";
    private static final String RELATIONSHIPS = "kingsrequiem_relationships";
    private static final String RELATIONSHIP_NAMES = "kingsrequiem_relationship_names";
    private static final String INJURIES = "kingsrequiem_injuries";
    public static final int DEFAULT_PURSON_BOND = -6;
    public static final int FRIENDSHIP_CHOICE = -2;
    public static final int ROMANCE_CHOICE = -3;
    public static final int KEEP_TALKING = -4;
    public static final int KISS = -5;
    public static final int GIVE_GIFT = -6;
    public static final int RECEIVE_GIFT = -7;
    public static final int START_FAMILY = -8;
    public static final int CHECK_PREGNANCY = -9;
    public static final int DISCUSS_FAMILY = -10;
    public static final int DEFER_FAMILY = -11;
    public static final int GREET = -12;
    public static final int ROBBERY_COMPLY = -13;
    public static final int ROBBERY_TALK_DOWN = -14;
    public static final int ROBBERY_RESIST = -15;
    public static final int REPLIES_PER_TONE = 3;
    private static final int MAX_REPLIES = Tone.values().length * REPLIES_PER_TONE;
    private static final String FAVOR_TIMERS = "kingsrequiem_favor_timers";
    private static final String ACTIVITY_TIMER = "partner_activity";
    private static final Map<ServerPlayer, Session> SESSIONS = new HashMap<>();
    private static Consumer<View> clientHandler = view -> {};
    private static int nextToken;

    private DialogueNetworking() {}

    public static void setClientHandler(Consumer<View> handler) {
        clientHandler = handler;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("18.0.0");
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

    public static boolean isSpeakingTo(DialogueNpc npc, Player player) {
        if (npc == null || !(player instanceof ServerPlayer serverPlayer)) return false;
        Session session = SESSIONS.get(serverPlayer);
        return session != null && session.npc() == npc && canTalk(serverPlayer, npc);
    }

    public static void closeForNpc(Entity npc) {
        if (npc == null) return;
        SESSIONS.entrySet().removeIf(entry -> entry.getValue().npc() == npc);
    }

    public static boolean isInDialogue(ServerPlayer player) {
        Session session = SESSIONS.get(player);
        return session != null && canTalk(player, session.npc());
    }

    public static void open(ServerPlayer player, Entity npc) {
        DialogueProfile profile = DialogueProfile.of(npc);
        if (profile == null || !canTalk(player, npc)) return;
        int score = friendship(player, npc);
        var random = npc.getRandom();
        String register = register(player, npc, score);
        boolean injured = hasRecentInjury(npc, player);
        Component greeting = ProceduralDialogue.greeting(profile, register, injured, random);
        var conversation = new ProceduralDialogue.Conversation();
        conversation.remember(injured || register.equals("guarded") ? LastReply.GUARDED_GREETING : LastReply.GREETING);
        send(player, npc, score, greeting, Component.empty(), null, 0, conversation);
    }

    public static void openRobbery(ServerPlayer player, BeggarEntity robber) {
        if (robber == null) return;
        openRobbery(player, robber, "dialogue.kingsrequiem.robbery.intro." + robber.getRandom().nextInt(3));
    }

    private static void openRobbery(ServerPlayer player, BeggarEntity robber, String line) {
        if (robber == null || !canTalk(player, robber)) return;
        int token = ++nextToken;
        if (token == 0) token = ++nextToken;
        int score = friendship(player, robber);
        var conversation = new ProceduralDialogue.Conversation();
        Component prompt = Component.translatable(line);
        SESSIONS.put(player, new Session(robber, token, 0, conversation, ItemStack.EMPTY,
            List.of(), FamilyOption.NONE, false, true));
        PacketDistributor.sendToPlayer(player, new View(
            robber.getId(), token, 0, score, prompt, Component.empty(), "", "",
            false, false, 0, false, false, "", FamilyOption.NONE, false, true, List.of()));
    }

    private static void choose(ServerPlayer player, Choice choice) {
        Session session = SESSIONS.get(player);
        if (session == null) return;
        if (choice.option() == -1) {
            if (choice.token() == session.token() || choice.token() == session.previousToken()) {
                SESSIONS.remove(player);
                if (session.robbery() && session.npc() instanceof BeggarEntity robber) {
                    robber.onRobberyAborted(player);
                }
            }
            return;
        }
        if (session.token() != choice.token()) return;
        Entity npc = session.npc();
        if (!canTalk(player, npc) || player.serverLevel().getEntity(npc.getId()) != npc) {
            SESSIONS.remove(player);
            return;
        }
        if (session.robbery() && npc instanceof BeggarEntity robber) {
            if (!robber.isMugging(player)) return;
            if (choice.option() == ROBBERY_COMPLY || choice.option() == ROBBERY_TALK_DOWN
                || choice.option() == ROBBERY_RESIST) {
                SESSIONS.remove(player);
                String replyKey = robber.handleRobberyChoice(player, choice.option(), choice.slot(), choice.offered());
                if (robber.isMugging(player)) {
                    openRobbery(player, robber, replyKey);
                    return;
                }
                player.sendSystemMessage(Component.translatable(
                    DialogueProfile.KEY + "chatter.message",
                    robber.getDisplayName(),
                    Component.translatable(replyKey)));
            }
            return;
        }
        DialogueProfile profile = DialogueProfile.of(npc);
        if (profile == null) return;
        int score = friendship(player, npc);
        if (session.previousToken() == 0 && choice.option() < 0) {
            if (choice.option() == GREET) {
                var random = npc.getRandom();
                var conversation = session.conversation();
                Component greeting = conversation.greet(random);
                var turn = conversation.preview(profile, Tone.QUESTION, register(player, npc, score), random, new HashSet<>());
                conversation.accept(turn);
                if (npc instanceof DialogueNpc speaker) speaker.react(Tone.FRIENDLY);
                VodkaShotNetworking.playGesture(player, "dialogue_greet");
                send(player, npc, score, turn.exchange().reply(), greeting, null, session.token(), conversation);
            }
            return;
        }
        if (session.asksRelationship() && choice.option() < 0) {
            if (choice.option() == KEEP_TALKING) {
                session.conversation().deferRelationship();
                session.conversation().remember(LastReply.EVENT);
                send(player, npc, score, ProceduralDialogue.text("relationship.keep_talking.reply"),
                    ProceduralDialogue.text("relationship.keep_talking"), null, session.token(), session.conversation());
                return;
            }
            if (!needsRelationshipChoice(score, relationship(player, npc))) return;
            String answer = switch (choice.option()) {
                case FRIENDSHIP_CHOICE -> "friendship";
                case ROMANCE_CHOICE -> "romance";
                default -> "";
            };
            if (answer.isEmpty()) return;
            if (answer.equals("romance") && npc instanceof DialogueNpc speaker
                && PartnerHousehold.hasSpouse(speaker)) return;
            setRelationship(player, npc, answer);
            if (npc instanceof DialogueNpc speaker) {
                playRelationshipChange(player, speaker, answer.equals("romance") ? Action.COURT : Action.FRIENDSHIP);
            }
            sendEvent(player, session, score, profile.key() + "relationship.accept." + answer);
            return;
        }
        Action action = Action.fromChoice(choice.option());
        if (action != null && npc instanceof DialogueNpc speaker) {
            String reply = householdAction(player, speaker, score, action);
            if (reply.equals(action.key())) playRelationshipChange(player, speaker, action);
            sendEvent(player, session, score, DialogueProfile.KEY + "household." + reply);
            return;
        }
        Activity activity = Activity.fromChoice(profile, choice.option());
        if (activity != null && npc instanceof DialogueNpc speaker) {
            shareActivity(player, speaker, session, score, activity);
            return;
        }
        if (choice.option() >= DEFER_FAMILY && choice.option() <= START_FAMILY && npc instanceof DialogueNpc speaker) {
            familyChoice(player, speaker, session, score, choice.option());
            return;
        }
        if (choice.option() == KISS || choice.option() == GIVE_GIFT || choice.option() == RECEIVE_GIFT) {
            if (npc instanceof DialogueNpc) shareFavor(player, session, score, choice.option());
            return;
        }
        if (choice.option() < 0 || choice.option() >= session.options().size()) return;

        ReplyOption option = session.options().get(choice.option());
        Tone tone = option.tone();
        var random = npc.getRandom();
        int change = profile.influence(tone, score, random);
        LingoDictionary.Entry lingo = option.lingo();
        Exchange exchange = option.exchange();
        long now = npc.level().getGameTime();
        var history = npc.getPersistentData().getCompound("kingsrequiem_bond_history");
        var progress = history.getCompound(player.getStringUUID());
        if (option.lorePrompt() >= 0) {
            if (canHearLore(npc, profile, score)) {
                int fragments = profile.loreFragments();
                int chapter = Mth.clamp(progress.getInt("chapter"), 0, fragments - 1);
                progress.putInt("lore_prompt", option.lorePrompt());
                progress.putInt("chapter", (chapter + 1) % fragments);
                session.conversation().rememberLore(chapter);
            } else {
                exchange = new Exchange(exchange.prompt(), ProceduralDialogue.text("lore.wait"));
                session.conversation().remember(LastReply.LORE_WAIT);
                change = 0;
            }
        } else if (tone == Tone.TOAST) {
            boolean offered = score >= 8 && npc instanceof DialogueNpc beleth && beleth.offerShots(player);
            exchange = new Exchange(exchange.prompt(),
                ProceduralDialogue.text("beleth." + (offered ? "toast." : "toast_wait.") + random.nextInt(2)));
            session.conversation().remember(offered ? LastReply.TOAST : LastReply.TOAST_WAIT);
            if (!offered) change = 0;
        } else if (option.related()) {
            progress.putLong("next_relationship_story", now + 1200);
            session.conversation().remember(LastReply.RELATIONSHIP);
        } else if (lingo != null) {
            session.conversation().rememberSlang(lingo.displayText());
            if (tone == Tone.FRIENDLY || tone == Tone.PRAISE) {
                var used = player.getPersistentData().getCompound("kingsrequiem_lingo_known");
                if (used.getInt(lingo.id()) != lingo.serial()) {
                    used.putInt(lingo.id(), lingo.serial());
                    player.getPersistentData().put("kingsrequiem_lingo_known", used);
                    change += 2;
                }
            }
        } else if (option.topic() != null) {
            session.conversation().accept(option.topic());
        } else {
            session.conversation().remember(switch (tone) {
                case HOSTILE -> LastReply.ROAST;
                case FRIENDLY, PRAISE -> option.setup() ? LastReply.COMPLIMENT : LastReply.ACKNOWLEDGED;
                default -> LastReply.ACKNOWLEDGED;
            });
        }
        if (npc instanceof DialogueNpc speaker) speaker.react(tone);
        VodkaShotNetworking.playGesture(player, switch (tone) {
            case HOSTILE -> "dialogue_point";
            case FRIENDLY, PRAISE, TOAST -> "dialogue_greet";
            default -> "dialogue_explain";
        });
        if (change > 0) {
            String cooldown = "tone_" + tone.name();
            if (now < progress.getLong(cooldown)) {
                change = 0;
            } else {
                boolean established = score >= DialogueProfile.RELATIONSHIP_BOND;
                progress.putLong(cooldown, now + (established ? 1200 : 400));
                if (established) change = Math.min(change, 2);
            }
        }
        int updated = Mth.clamp(score + change, -20, DialogueProfile.MAX_BOND);
        setFriendship(player, npc, updated);
        history.put(player.getStringUUID(), progress);
        npc.getPersistentData().put("kingsrequiem_bond_history", history);
        session.conversation().recordSelection(option.setup());
        Component playerLine = tone == Tone.HOSTILE ? exchange.prompt().copy().withStyle(ChatFormatting.RED) : exchange.prompt();
        send(player, npc, updated, exchange.reply(), playerLine, lingo, choice.token(), session.conversation());
    }

    private static boolean canHearLore(Entity npc, DialogueProfile profile, int score) {
        return switch (profile) {
            case ASMODAY -> score == DialogueProfile.MAX_BOND;
            case BELETH -> npc instanceof DialogueNpc speaker && speaker.isVeryDrunk();
            case PURSON, MAID, KNIGHT -> score >= DialogueProfile.RELATIONSHIP_BOND;
            case BEGGAR -> score >= 8;
            case BAAL, CITIZEN, COURT_DEMON -> false;
        };
    }

    private static List<ReplyOption> offerReplies(ServerPlayer player, Entity npc, DialogueProfile profile, int score,
                                                  ProceduralDialogue.Conversation conversation, boolean roastOnly) {
        var progress = npc.getPersistentData().getCompound("kingsrequiem_bond_history")
            .getCompound(player.getStringUUID());
        String register = register(player, npc, score);
        if (!roastOnly) conversation.prepareSetup(npc.getRandom());
        var options = new ArrayList<ReplyOption>(MAX_REPLIES);
        for (Tone tone : Tone.values()) {
            if (roastOnly && tone != Tone.HOSTILE) break;
            if (tone == Tone.TOAST && (profile != DialogueProfile.BELETH || score < 8)) break;
            var offeredTopics = new HashSet<Integer>();
            var group = new ArrayList<ReplyOption>(REPLIES_PER_TONE);
            for (int slot = 0; slot < REPLIES_PER_TONE; slot++) {
                group.add(prepareReply(player, npc, profile, score, conversation, progress, register, tone, offeredTopics, group));
            }
            options.addAll(group);
        }
        return List.copyOf(options);
    }

    private static ReplyOption prepareReply(ServerPlayer player, Entity npc, DialogueProfile profile, int score,
                                             ProceduralDialogue.Conversation conversation, CompoundTag progress,
                                             String register, Tone tone, Set<Integer> offeredTopics,
                                             List<ReplyOption> offered) {
        var random = npc.getRandom();
        int slot = offered.size();
        if (tone == Tone.NEUTRAL && slot == 2) {
            return new ReplyOption(Tone.HOSTILE, conversation.roastLastReply(profile, profile.enjoysProvocation(score), random));
        }
        if (tone == Tone.NEUTRAL && slot == 1) {
            TopicTurn turn = conversation.changeTopic(profile, register, random, offeredTopics);
            return new ReplyOption(tone, turn.exchange(), turn, null, -1, false, false);
        }
        if (slot == 0 && (tone == Tone.NEUTRAL || tone == Tone.QUESTION)) {
            TopicTurn followUp = conversation.followUp(profile, tone, register, random, offeredTopics);
            if (followUp != null) return new ReplyOption(tone, followUp.exchange(), followUp, null, -1, false, false);
            if (tone == Tone.NEUTRAL) {
                Exchange response = conversation.answerLastReply(profile, register, random);
                if (response != null) return new ReplyOption(tone, response);
            }
        }
        if (slot == 0 && tone == Tone.STORY && canHearLore(npc, profile, score)) {
            int chapter = Mth.clamp(progress.getInt("chapter"), 0, profile.loreFragments() - 1);
            int prompt = chapter == 0 ? 0
                : 1 + ProceduralDialogue.different(random, 3, Mth.clamp(progress.getInt("lore_prompt"), 0, 3) - 1);
            var exchange = new Exchange(Component.translatable(profile.key() + "lore.prompt." + prompt),
                Component.translatable(profile.key() + "lore." + chapter),
                ProceduralDialogue.text("summary.lore." + (chapter == 0 ? "start" : "continue")));
            return new ReplyOption(tone, exchange, null, null, prompt, false, false);
        }
        if (tone == Tone.TOAST) {
            int prompt = slot == 2 ? 5 : slot;
            return new ReplyOption(tone, new Exchange(ProceduralDialogue.text("prompt.toast." + prompt), Component.empty(),
                ProceduralDialogue.text("summary.toast." + slot)));
        }
        if (tone == Tone.HOSTILE) {
            return new ReplyOption(tone, conversation.roast(profile, profile.enjoysProvocation(score), slot, random));
        }
        if (slot == 0 && (tone == Tone.FRIENDLY || tone == Tone.PRAISE)) {
            Exchange setup = conversation.roastSetup(profile, register, random);
            if (setup != null) return new ReplyOption(tone, setup, null, null, -1, false, true);
        }
        if (conversation.canIntroduceTopic(tone)) {
            if ((tone == Tone.NEUTRAL || tone == Tone.QUESTION || tone == Tone.FRIENDLY)
                && score >= 8 && npc.level().getGameTime() >= progress.getLong("next_relationship_story")
                && offered.stream().noneMatch(ReplyOption::related)
                && random.nextInt(5) == 0) {
                var others = otherRelationships(player, npc);
                if (!others.isEmpty()) {
                    var other = others.get(random.nextInt(others.size()));
                    var exchange = ProceduralDialogue.related(profile, other.relationship(), other.name(), random);
                    return new ReplyOption(tone, exchange, null, null, -1, true, false);
                }
            }
            if (profile.loreFragments() > 0 && offered.stream().noneMatch(option -> option.lingo() != null)
                && random.nextInt(tone == Tone.STORY ? 2 : 4) == 0) {
                Category preferred = switch (tone) {
                    case PRAISE -> Category.PERSON;
                    case STORY, FRIENDLY -> Category.ACTIVITY;
                    default -> Category.OTHER;
                };
                var lingo = LingoDictionary.get(player.getServer()).sample(random, preferred);
                if (lingo != null) {
                    return new ReplyOption(tone, ProceduralDialogue.lingo(profile, tone, register, random), null, lingo, -1, false, false);
                }
            }
        }
        TopicTurn topic = conversation.preview(profile, tone, register, random, offeredTopics);
        return new ReplyOption(tone, topic.exchange(), topic, null, -1, false, false);
    }

    private static String register(ServerPlayer player, Entity npc, int score) {
        boolean spouse = npc instanceof DialogueNpc speaker && PartnerHousehold.isSpouse(speaker, player);
        return ProceduralDialogue.register(score, relationship(player, npc), spouse, hasRecentInjury(npc, player));
    }

    public static int defaultFriendship(DialogueProfile profile) {
        return profile == DialogueProfile.PURSON ? DEFAULT_PURSON_BOND : 0;
    }

    public static int friendship(ServerPlayer player, Entity npc) {
        return friendship(player.getUUID(), npc);
    }

    public static int friendship(UUID playerId, Entity npc) {
        if (playerId == null || npc == null) return 0;
        var friendships = npc.getPersistentData().getCompound(FRIENDSHIPS);
        String key = playerId.toString();
        if (!friendships.contains(key, Tag.TAG_INT)) {
            return defaultFriendship(DialogueProfile.of(npc));
        }
        return friendships.getInt(key);
    }

    public static boolean hasNonNegativePursonRelation(Player player, Entity purson) {
        return player != null && purson != null && friendship(player.getUUID(), purson) >= 0;
    }

    public static void setFriendship(ServerPlayer player, Entity npc, int score) {
        int previous = friendship(player, npc);
        var friendships = npc.getPersistentData().getCompound(FRIENDSHIPS);
        friendships.putInt(player.getStringUUID(), score);
        npc.getPersistentData().put(FRIENDSHIPS, friendships);
        if (npc instanceof PursonEntity purson && previous < 0 && score >= 0) {
            purson.onPlayerCleared(player);
        }
    }

    private static boolean canKiss(ServerPlayer player, Entity npc, int score) {
        return score >= DialogueProfile.RELATIONSHIP_BOND && relationship(player, npc).equals("romance")
            && npc instanceof DialogueNpc speaker
            && (!PartnerHousehold.hasSpouse(speaker) || PartnerHousehold.isSpouse(speaker, player));
    }

    private static ItemStack reciprocalGift(int score) {
        if (score >= 90) return new ItemStack(Items.DIAMOND);
        if (score >= 70) return new ItemStack(Items.EMERALD);
        return new ItemStack(Items.COOKIE);
    }

    private static void shareFavor(ServerPlayer player, Session session, int score, int action) {
        var npc = (DialogueNpc) session.npc();
        String playerId = player.getStringUUID();
        var timers = npc.getPersistentData().getCompound(FAVOR_TIMERS);
        var playerTimers = timers.getCompound(playerId);
        long now = npc.level().getGameTime();
        String timer;
        int delay;
        String reply = "favor.wait";
        String argument = "";
        if (action == KISS) {
            if (!canKiss(player, npc, score)) return;
            timer = "kiss";
            delay = 600;
            if (npc.distanceToSqr(player) > 6.25D || !npc.hasLineOfSight(player)) {
                reply = "favor.kiss.closer";
            } else if (now >= playerTimers.getLong(timer)) {
                playPair(player, npc, Gesture.KISS, "partner_kiss", 24);
                player.serverLevel().sendParticles(ParticleTypes.HEART,
                    npc.getX(), npc.getEyeY() + 0.35D, npc.getZ(), 5, 0.28D, 0.2D, 0.28D, 0);
                reply = "favor.kiss.accept";
            }
        } else if (action == GIVE_GIFT) {
            timer = "give";
            delay = 20;
            ItemStack held = player.getMainHandItem();
            if (held.isEmpty() || !ItemStack.isSameItemSameComponents(held, session.offeredGift())) {
                reply = "favor.gift.changed";
            } else if (held.is(ladysnake.mouthminigame.common.block.MouthBlocks.DESTRUA_PURSON.item().get())
                && ladysnake.mouthminigame.common.castle.PursonUprising.offer(player, npc, score)) {
                return;
            } else {
                GiftReactions.Reaction reaction = GiftReactions.evaluate(DialogueProfile.of(npc), held);
                ItemStack giftCopy = held.copyWithCount(1);
                if (!player.getAbilities().instabuild) held.shrink(1);
                npc.receiveGift(giftCopy, reaction.shouldEquip());
                int delta = reaction.bondDelta();
                if (delta > 0 && now < playerTimers.getLong(timer)) {
                    delta = 0;
                }
                int updated = Mth.clamp(score + delta, -20, DialogueProfile.MAX_BOND);
                argument = delta > 0 ? "+" + delta : Integer.toString(delta);
                score = updated;
                setFriendship(player, npc, score);
                reply = reaction.key();
            }
        } else {
            if (score < DialogueProfile.RELATIONSHIP_BOND || relationship(player, npc).isEmpty()) return;
            timer = "receive";
            delay = 24000;
            if (now >= playerTimers.getLong(timer)) {
                if (player.addItem(reciprocalGift(score))) {
                    reply = "favor.gift.received";
                } else {
                    reply = "favor.gift.inventory_full";
                }
            }
        }
        if (reply.endsWith(".accept") || reply.equals("favor.gift.received") || reply.startsWith("gift.")) {
            if (action != KISS) playPair(player, npc, Gesture.EXCHANGE, "partner_exchange", 24);
            playerTimers.putLong(timer, now + delay);
            timers.put(playerId, playerTimers);
            npc.getPersistentData().put(FAVOR_TIMERS, timers);
        }
        if (argument.isEmpty()) sendEvent(player, session, score, DialogueProfile.KEY + reply);
        else sendEvent(player, session, score, DialogueProfile.KEY + reply, argument);
    }

    private static void playRelationshipChange(ServerPlayer player, DialogueNpc npc, Action action) {
        switch (action) {
            case FRIENDSHIP -> playPair(player, npc, Gesture.HANDSHAKE, "partner_handshake", 24);
            case COURT -> playPair(player, npc, Gesture.HEARTFELT, "partner_heartfelt", 28);
            case PROPOSE -> playPair(player, npc, Gesture.HEARTFELT, "partner_propose", 40);
            case SEPARATE -> playPair(player, npc, Gesture.SALUTE, "partner_bow", 28);
            default -> playPair(player, npc, Gesture.NOD, "dialogue_explain", 20);
        }
    }

    private static void playPair(ServerPlayer player, DialogueNpc npc, Gesture gesture, String animation, int ticks) {
        npc.playPartnerGesture(player, gesture, ticks);
        VodkaShotNetworking.playGesture(player, animation);
    }

    private static FamilyOption familyOption(ServerPlayer player, Entity npc, int score) {
        if (!(npc instanceof DialogueNpc speaker)) return FamilyOption.NONE;
        if (speaker.sharesPregnancyWith(player)) return FamilyOption.CHECK_IN;
        boolean eligiblePartner = PartnerHousehold.isSpouse(speaker, player)
            || !PartnerHousehold.hasSpouse(speaker) && relationship(player, speaker).equals("romance");
        return score >= PartnerHousehold.MARRIAGE_BOND && eligiblePartner && speaker.canStartPregnancy()
            ? FamilyOption.START : FamilyOption.NONE;
    }

    private static void familyChoice(ServerPlayer player, DialogueNpc npc, Session session, int score, int choice) {
        FamilyOption option = familyOption(player, npc, score);
        String key = DialogueProfile.KEY + "family.";
        if (choice == DISCUSS_FAMILY && option == FamilyOption.START) {
            session.conversation().remember(LastReply.FAMILY);
            send(player, npc, score, Component.translatable(key + "consider"),
                Component.translatable(key + "button.discuss"), null, session.token(), session.conversation(), true);
        } else if (choice == DEFER_FAMILY && session.familyOption() == FamilyOption.CONFIRM) {
            sendEvent(player, session, score, key + "later");
        } else if (choice == CHECK_PREGNANCY && option == FamilyOption.CHECK_IN) {
            session.conversation().remember(LastReply.FAMILY);
            send(player, npc, score, npc.pregnancyUpdate(player), Component.translatable(key + "button.check_in"),
                null, session.token(), session.conversation());
        } else if (choice != START_FAMILY || option != FamilyOption.START
            || session.familyOption() != FamilyOption.CONFIRM) {
            sendEvent(player, session, score, key + "unavailable");
        } else if (npc.isSleeping() || npc.gesture() == Gesture.SLEEP || VodkaShotNetworking.isDrinking(player)
            || npc.distanceToSqr(player) > 9 || !npc.hasLineOfSight(player)) {
            sendEvent(player, session, score, key + "come_closer");
        } else if (npc.startPregnancy(player)) {
            session.conversation().remember(LastReply.FAMILY);
            playPair(player, npc, Gesture.HOLD_HANDS, "date_hold_hands", 48);
            send(player, npc, score, Component.translatable(key + "expecting"), Component.translatable(key + "button.confirm"),
                null, session.token(), session.conversation());
        }
    }

    private static void shareActivity(ServerPlayer player, DialogueNpc npc, Session session, int score, Activity activity) {
        String reply = "activity.unavailable";
        boolean partner = PartnerHousehold.isSpouse(npc, player)
            || !PartnerHousehold.hasSpouse(npc) && relationship(player, npc).equals("romance");
        if (partner && score >= DialogueProfile.RELATIONSHIP_BOND) {
            var timers = npc.getPersistentData().getCompound(FAVOR_TIMERS);
            String id = player.getStringUUID();
            var playerTimers = timers.getCompound(id);
            long now = npc.level().getGameTime();
            if (npc.isSleeping() || npc.gesture() == Gesture.SLEEP || npc.gesture() == Gesture.TREMBLE
                || npc instanceof AsmodayEntity asmoday && asmoday.isFinaleForm()
                || VodkaShotNetworking.isDrinking(player)) {
                reply = "activity.busy";
            } else if (npc.distanceToSqr(player) > (activity == Activity.HOLD_HANDS ? 4.0D : 9.0D)
                || !npc.hasLineOfSight(player)) {
                reply = "activity.closer";
            } else if (activity == Activity.WATCH_CLOUDS
                && (!npc.level().dimensionType().hasSkyLight() || !npc.level().canSeeSky(player.blockPosition())
                    || !npc.level().canSeeSky(npc.blockPosition()) || npc.level().isRaining())) {
                reply = "activity.clear_sky";
            } else if (activity == Activity.WATCH_CLOUDS && !npc.level().isDay()) {
                reply = "activity.wait_day";
            } else if (now < playerTimers.getLong(ACTIVITY_TIMER)) {
                reply = "activity.wait";
            } else {
                playPair(player, npc, activity.gesture, activity.playerAnimation, activity.ticks);
                if (activity == Activity.TRUMPET_DUET) {
                    npc.level().playSound(null, npc.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(),
                        SoundSource.NEUTRAL, 0.5F, 1.26F);
                }
                score = Math.min(DialogueProfile.MAX_BOND, score + 2);
                setFriendship(player, npc, score);
                playerTimers.putLong(ACTIVITY_TIMER, now + 600);
                timers.put(id, playerTimers);
                npc.getPersistentData().put(FAVOR_TIMERS, timers);
                reply = "activity." + activity.key();
            }
        }
        sendEvent(player, session, score, DialogueProfile.KEY + reply);
    }

    public static String householdAction(ServerPlayer player, DialogueNpc npc, int score, Action action) {
        String relationship = relationship(player, npc);
        boolean spouse = PartnerHousehold.isSpouse(npc, player);
        return switch (action) {
            case COURT -> {
                if (!relationship.equals("friendship")) yield "unavailable";
                if (PartnerHousehold.hasSpouse(npc)) yield "already_married";
                if (score < DialogueProfile.RELATIONSHIP_BOND) yield "rebuild_bond";
                setRelationship(player, npc, "romance");
                yield action.key();
            }
            case FRIENDSHIP -> {
                if (!relationship.equals("romance") || spouse) yield "unavailable";
                setRelationship(player, npc, "friendship");
                yield action.key();
            }
            case PROPOSE -> {
                if (!relationship.equals("romance") || spouse) yield "unavailable";
                if (PartnerHousehold.hasSpouse(npc)) yield "already_married";
                if (score < PartnerHousehold.MARRIAGE_BOND) yield "proposal_wait";
                PartnerHousehold.marry(npc, player);
                yield action.key();
            }
            case SET_HOME, RETURN_HOME, FOLLOW, STAY, RESUME, SEPARATE -> {
                if (!spouse) yield "unavailable";
                String result = PartnerHousehold.assign(npc, player, action);
                if (action == Action.SEPARATE) setRelationship(player, npc, "friendship");
                yield result;
            }
        };
    }

    public static void setRelationship(ServerPlayer player, Entity npc, String relationship) {
        var relationships = npc.getPersistentData().getCompound(RELATIONSHIPS);
        relationships.putString(player.getStringUUID(), relationship);
        npc.getPersistentData().put(RELATIONSHIPS, relationships);
        var names = npc.getPersistentData().getCompound(RELATIONSHIP_NAMES);
        names.putString(player.getStringUUID(), player.getGameProfile().getName());
        npc.getPersistentData().put(RELATIONSHIP_NAMES, names);
    }

    public static String relationship(ServerPlayer player, Entity npc) {
        return npc.getPersistentData().getCompound(RELATIONSHIPS).getString(player.getStringUUID());
    }

    private static List<RelatedPlayer> otherRelationships(ServerPlayer player, Entity npc) {
        var relationships = npc.getPersistentData().getCompound(RELATIONSHIPS);
        var names = npc.getPersistentData().getCompound(RELATIONSHIP_NAMES);
        return names.getAllKeys().stream()
            .filter(id -> !id.equals(player.getStringUUID()))
            .map(id -> new RelatedPlayer(names.getString(id),
                npc instanceof DialogueNpc speaker && PartnerHousehold.isSpouse(speaker, id) ? "spouse"
                    : relationships.getString(id)))
            .filter(entry -> !entry.name().isBlank() && entry.name().length() <= 16
                && (entry.relationship().equals("friendship") || entry.relationship().equals("romance")
                    || entry.relationship().equals("spouse")))
            .toList();
    }

    private record RelatedPlayer(String name, String relationship) {}

    private static boolean needsRelationshipChoice(int score, String relationship) {
        return score >= DialogueProfile.RELATIONSHIP_BOND && relationship.isEmpty();
    }

    public static void rememberInjury(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof DialogueNpc npc) || DialogueProfile.of(npc) == null
            || !(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getNewDamage() <= 0) return;

        var injuries = npc.getPersistentData().getCompound(INJURIES);
        injuries.putLong(attacker.getStringUUID(), npc.level().getGameTime());
        npc.getPersistentData().put(INJURIES, injuries);
        setFriendship(attacker, npc, Math.max(-20, friendship(attacker, npc) - 6));
        npc.respondToInjury(attacker);
    }

    public static boolean remembersInjury(Entity npc, Player player) {
        return npc.getPersistentData().getCompound(INJURIES).contains(player.getStringUUID());
    }

    public static boolean hasRecentInjury(Entity npc, Player player) {
        return remembersInjury(npc, player) && npc.level().getGameTime()
            - npc.getPersistentData().getCompound(INJURIES).getLong(player.getStringUUID()) < 1200;
    }

    private static void sendEvent(ServerPlayer player, Session session, int score, String key, Object... arguments) {
        Entity npc = session.npc();
        String event = key.substring(DialogueProfile.KEY.length());
        LastReply context = switch (event.split("\\.", 2)[0]) {
            case "favor" -> switch (event) {
                case "favor.kiss.accept", "favor.kiss.closer" -> LastReply.KISS;
                case "favor.gift.accept" -> LastReply.GIFT;
                case "favor.gift.received" -> LastReply.GIFT_OFFER;
                case "favor.gift.changed", "favor.gift.full_bond", "favor.gift.inventory_full" -> LastReply.GIFT_WAIT;
                default -> LastReply.EVENT;
            };
            case "household" -> LastReply.HOUSEHOLD;
            case "activity" -> LastReply.ACTIVITY;
            case "family" -> LastReply.FAMILY;
            default -> LastReply.EVENT;
        };
        session.conversation().remember(context);
        String register = key.contains(".relationship.accept.") ? register(player, npc, score) : "plain";
        Component reply = ProceduralDialogue.voice(DialogueProfile.of(npc), register, npc.getRandom(),
            Component.translatable(key, arguments));
        send(player, npc, score, reply, Component.empty(), null, session.token(), session.conversation());
    }

    private static void send(ServerPlayer player, Entity npc, int score, Component reply, Component playerLine,
                             LingoDictionary.Entry lingo, int previousToken, ProceduralDialogue.Conversation conversation) {
        send(player, npc, score, reply, playerLine, lingo, previousToken, conversation, false);
    }

    private static void send(ServerPlayer player, Entity npc, int score, Component reply, Component playerLine,
                             LingoDictionary.Entry lingo, int previousToken, ProceduralDialogue.Conversation conversation,
                             boolean discussingFamily) {
        int token = ++nextToken;
        if (token == 0) token = ++nextToken;
        int offeredValue = player.getMainHandItem().isEmpty() ? 0 : 1;
        ItemStack offered = offeredValue > 0 ? player.getMainHandItem().copyWithCount(1) : ItemStack.EMPTY;
        String relationship = relationship(player, npc);
        DialogueProfile profile = DialogueProfile.of(npc);
        boolean opening = previousToken == 0;
        boolean asksRelationship = !opening && !conversation.relationshipDeferred() && needsRelationshipChoice(score, relationship);
        if (asksRelationship) {
            conversation.remember(LastReply.RELATIONSHIP_CHOICE);
            Component question = npc instanceof DialogueNpc speaker && PartnerHousehold.hasSpouse(speaker)
                ? ProceduralDialogue.voice(profile, "plain", npc.getRandom(), ProceduralDialogue.text("relationship.friend"))
                : Component.translatable(profile.key() + "relationship.ask");
            reply = ProceduralDialogue.text("transition." + npc.getRandom().nextInt(2), reply, question);
        }
        FamilyOption family = familyOption(player, npc, score);
        if (discussingFamily && family == FamilyOption.START) family = FamilyOption.CONFIRM;
        List<ReplyOption> options = offerReplies(player, npc, profile, score, conversation,
            opening || asksRelationship || family == FamilyOption.CONFIRM);
        SESSIONS.put(player, new Session(npc, token, previousToken, conversation, offered, options, family, asksRelationship, false));
        PacketDistributor.sendToPlayer(player, new View(npc.getId(), token, previousToken, score, reply, playerLine,
            lingo == null ? "" : lingo.displayText(), lingo == null ? "" : lingo.spokenText(),
            canKiss(player, npc, score), score >= DialogueProfile.RELATIONSHIP_BOND && !relationship.isEmpty(),
            offeredValue, npc instanceof DialogueNpc speaker && PartnerHousehold.isSpouse(speaker, player),
            npc instanceof DialogueNpc speaker && PartnerHousehold.hasSpouse(speaker), relationship,
            family, asksRelationship, false, options.stream().map(ReplyOption::label).toList()));
    }

    public static void onLogout(ServerPlayer player) {
        SESSIONS.remove(player);
    }

    public static void tick(MinecraftServer server) {
        SESSIONS.entrySet().removeIf(entry -> {
            ServerPlayer player = entry.getKey();
            Entity npc = entry.getValue().npc();
            return player.getServer() != server || server.getPlayerList().getPlayer(player.getUUID()) != player
                || !canTalk(player, npc);
        });
    }

    private record ReplyOption(Tone tone, Exchange exchange, TopicTurn topic, LingoDictionary.Entry lingo,
                               int lorePrompt, boolean related, boolean setup) {
        ReplyOption(Tone tone, Exchange exchange) {
            this(tone, exchange, null, null, -1, false, false);
        }

        Component label() {
            Component summary = exchange.summary();
            return tone == Tone.HOSTILE ? summary.copy().withStyle(ChatFormatting.RED) : summary;
        }
    }

    private record Session(Entity npc, int token, int previousToken, ProceduralDialogue.Conversation conversation,
                           ItemStack offeredGift, List<ReplyOption> options, FamilyOption familyOption,
                           boolean asksRelationship, boolean robbery) {}

    public enum FamilyOption { NONE, START, CONFIRM, CHECK_IN }

    public record View(int entityId, int token, int previousToken, int score, Component reply,
                       Component playerLine, String lingo, String pronunciation,
                       boolean canKiss, boolean canReceiveGift,
                       int offeredGiftValue, boolean spouse, boolean npcMarried, String relationship,
                       FamilyOption familyOption, boolean asksRelationship, boolean robbery,
                       List<Component> options) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(MouthMinigameMod.id("dialogue_view"));
        public boolean opening() {
            return previousToken == 0;
        }
        public boolean offers(Tone tone) {
            return (tone.ordinal() + 1) * REPLIES_PER_TONE <= options.size();
        }

        private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> SUMMARIES_CODEC =
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_REPLIES));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of(
            (buf, view) -> {
                buf.writeVarInt(view.entityId()).writeVarInt(view.token()).writeVarInt(view.previousToken())
                    .writeVarInt(view.score());
                ComponentSerialization.STREAM_CODEC.encode(buf, view.reply());
                ComponentSerialization.STREAM_CODEC.encode(buf, view.playerLine());
                buf.writeUtf(view.lingo(), 64).writeUtf(view.pronunciation(), 64)
                    .writeBoolean(view.canKiss()).writeBoolean(view.canReceiveGift()).writeVarInt(view.offeredGiftValue())
                    .writeBoolean(view.spouse()).writeBoolean(view.npcMarried()).writeUtf(view.relationship(), 16);
                buf.writeEnum(view.familyOption()).writeBoolean(view.asksRelationship()).writeBoolean(view.robbery());
                SUMMARIES_CODEC.encode(buf, view.options());
            },
            buf -> {
                int entityId = buf.readVarInt();
                int token = buf.readVarInt();
                int previousToken = buf.readVarInt();
                int score = buf.readVarInt();
                Component reply = ComponentSerialization.STREAM_CODEC.decode(buf);
                Component playerLine = ComponentSerialization.STREAM_CODEC.decode(buf);
                String lingo = buf.readUtf(64);
                String pronunciation = buf.readUtf(64);
                boolean canKiss = buf.readBoolean();
                boolean canReceiveGift = buf.readBoolean();
                int offeredGiftValue = buf.readVarInt();
                boolean spouse = buf.readBoolean();
                boolean npcMarried = buf.readBoolean();
                String relationship = buf.readUtf(16);
                FamilyOption familyOption = buf.readEnum(FamilyOption.class);
                boolean asksRelationship = buf.readBoolean();
                boolean robbery = buf.readBoolean();
                return new View(entityId, token, previousToken, score, reply, playerLine, lingo, pronunciation, canKiss,
                    canReceiveGift, offeredGiftValue, spouse, npcMarried, relationship, familyOption, asksRelationship,
                    robbery, List.copyOf(SUMMARIES_CODEC.decode(buf)));
            });

        @Override
        public Type<View> type() {
            return TYPE;
        }
    }

    public record Choice(int token, int option, int slot, ItemStack offered) implements CustomPacketPayload {
        public Choice(int token, int option) {
            this(token, option, -1, ItemStack.EMPTY);
        }

        public static final Type<Choice> TYPE = new Type<>(MouthMinigameMod.id("dialogue_choice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choice> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Choice::token,
            ByteBufCodecs.VAR_INT, Choice::option,
            ByteBufCodecs.VAR_INT, Choice::slot,
            ItemStack.OPTIONAL_STREAM_CODEC, Choice::offered,
            Choice::new
        );

        @Override
        public Type<Choice> type() {
            return TYPE;
        }
    }
}
