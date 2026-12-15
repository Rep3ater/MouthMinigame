package ladysnake.mouthminigame.common.dialogue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

public final class ProceduralDialogue {
    private static final String KEY = DialogueProfile.KEY + "generated.";
    private static final int TOPICS = 3;
    private static final int DETAILS = 3;

    private ProceduralDialogue() {}

    static Component text(String key, Object... arguments) {
        return Component.translatable(KEY + key, arguments);
    }

    public static Component voice(DialogueProfile profile, String register, RandomSource random, Component line) {
        String key = profile.name().toLowerCase(Locale.ROOT) + ".voice."
            + (register.equals("friend") ? "warm" : register);
        return text(key + "." + random.nextInt(2), line);
    }

    static String register(int score, String relationship, boolean spouse, boolean injury) {
        if (injury || score <= -6) return "guarded";
        if (spouse) return "spouse";
        if (relationship.equals("romance")) return "partner";
        if (relationship.equals("friendship")) return "friend";
        if (score >= 8) return "warm";
        return "plain";
    }

    static Component greeting(DialogueProfile profile, String register, boolean injured, RandomSource random) {
        String kind = injured ? "injured" : register;
        return voice(profile, register, random, text("greeting." + kind + "." + random.nextInt(2)));
    }

    static Exchange related(DialogueProfile profile, String relationship, String name, RandomSource random) {
        int variant = random.nextInt(3);
        Component line = variant == 2 && !relationship.equals("spouse")
            ? text(profile.name().toLowerCase(Locale.ROOT) + ".related." + relationship, name)
            : text("related." + relationship + "." + variant % 2, name);
        return new Exchange(text("related.ask." + random.nextInt(2)), voice(profile, "warm", random, line),
            text("summary.related"));
    }

    static Exchange lingo(DialogueProfile profile, Tone tone, String register, RandomSource random) {
        String prompt = switch (tone) {
            case PRAISE -> "praise";
            case FRIENDLY -> "friendly";
            case STORY -> "story";
            default -> "ask";
        };
        return new Exchange(text("lingo." + prompt + "." + random.nextInt(2)),
            voice(profile, register, random, text("lingo.say." + random.nextInt(2), Component.literal("\u0001"))),
            text("summary.lingo"));
    }

    public static Component ambient(DialogueProfile profile, int topic, RandomSource random) {
        return topicText(profile, topic, Integer.toString(random.nextInt(DETAILS)));
    }

    public static int nextAmbientTopic(RandomSource random, int last) {
        return different(random, TOPICS, last);
    }

    public static Component staffExchange(int topic, boolean maidStarts, boolean opening, RandomSource random) {
        return text("staff." + (maidStarts ? "maid" : "knight") + "." + topic
            + "." + (opening ? "ask" : "answer") + "." + random.nextInt(2));
    }

    private static Component topicText(DialogueProfile profile, int topic, String part) {
        return text(profile.name().toLowerCase(Locale.ROOT) + ".topic." + topic + "." + part);
    }

    static int different(RandomSource random, int count, int last) {
        if (last < 0) return random.nextInt(count);
        int next = random.nextInt(count - 1);
        return next >= last ? next + 1 : next;
    }

    record Exchange(Component prompt, Component reply, Component summary) {
        Exchange(Component prompt, Component reply) {
            this(prompt, reply, Component.empty());
        }
    }

    record TopicTurn(int topic, int detail, int heard, Exchange exchange) {}

    enum LastReply {
        GREETING, GUARDED_GREETING, ROAST, LORE, LORE_WAIT, SLANG, RELATIONSHIP, RELATIONSHIP_CHOICE,
        TOAST, TOAST_WAIT, COMPLIMENT, GIFT, GIFT_OFFER, GIFT_WAIT, KISS, HOUSEHOLD, ACTIVITY, FAMILY,
        TOPIC_DONE, ACKNOWLEDGED, EVENT
    }

    static final class Conversation {
        private int topic = -1;
        private int detail;
        private int heard;
        private boolean relationshipDeferred;
        private int friendlyTurns;
        private int roastSetup = -1;
        private LastReply lastReply;
        private int loreChapter = -1;
        private String slang;
        private final Map<String, Integer> lastPhrases = new HashMap<>();

        boolean canIntroduceTopic(Tone tone) {
            return topic < 0 || tone == Tone.NEUTRAL || heard == DETAILS;
        }

        void remember(LastReply reply) {
            lastReply = reply;
            topic = -1;
            heard = 0;
            loreChapter = -1;
            slang = null;
        }

        void rememberLore(int chapter) {
            remember(LastReply.LORE);
            loreChapter = chapter;
        }

        void rememberSlang(String word) {
            remember(LastReply.SLANG);
            slang = word;
        }

        Component greet(RandomSource random) {
            return text(lastReply == LastReply.GUARDED_GREETING ? "opening.greet.guarded"
                : "opening.greet." + random.nextInt(3));
        }

        boolean relationshipDeferred() {
            return relationshipDeferred;
        }

        void deferRelationship() {
            relationshipDeferred = true;
        }

        Component phrase(String key, RandomSource random, Object... arguments) {
            return text("prompt." + key + "." + nextPhrase(key, 8, random), arguments);
        }

        private int nextPhrase(String key, int count, RandomSource random) {
            int variant = different(random, count, lastPhrases.getOrDefault(key, -1));
            lastPhrases.put(key, variant);
            return variant;
        }

        void recordSelection(boolean selectedSetup) {
            friendlyTurns = selectedSetup ? friendlyTurns + 1 : 0;
        }

        void prepareSetup(RandomSource random) {
            if (friendlyTurns == 0) roastSetup = nextPhrase("roast.setup", 2, random);
        }

        Exchange roastSetup(DialogueProfile profile, String register, RandomSource random) {
            if (friendlyTurns == 2) return null;
            String key = profile.name().toLowerCase(Locale.ROOT) + ".roast.setup." + roastSetup + "." + friendlyTurns;
            return new Exchange(text(key), voice(profile, register, random, text("roast.setup.reply." + friendlyTurns)),
                text(key + ".summary"));
        }

        Exchange roast(DialogueProfile profile, boolean amused, int slot, RandomSource random) {
            if (slot == 1) return roastLastReply(profile, amused, random);
            String profileKey = profile.name().toLowerCase(Locale.ROOT);
            String variant = friendlyTurns == 2 && slot == 0 ? "setup." + roastSetup + ".2"
                : "direct." + nextPhrase("roast.direct", 3, random);
            String key = profileKey + ".roast." + variant;
            return new Exchange(text(key), roastReaction(profile, amused, random), text(key + ".summary"));
        }

        Exchange roastLastReply(DialogueProfile profile, boolean amused, RandomSource random) {
            Component prompt;
            Component summary;
            if (topic >= 0) {
                prompt = topicText(profile, topic, detail + ".roast");
                summary = text("summary.roast.topic", topicText(profile, topic, "subject"));
            } else if (loreChapter >= 0) {
                prompt = text(profile.name().toLowerCase(Locale.ROOT) + ".lore_roast." + loreChapter);
                summary = text("summary.roast.lore");
            } else {
                String context = responseKey();
                prompt = slang == null ? text(context + ".roast") : text(context + ".roast", slang);
                summary = text(context + ".roast_summary");
            }
            return new Exchange(prompt, roastReaction(profile, amused, random), summary);
        }

        private Component roastReaction(DialogueProfile profile, boolean amused, RandomSource random) {
            String profileKey = profile.name().toLowerCase(Locale.ROOT);
            return amused ? text(profileKey + ".banter." + random.nextInt(2))
                : voice(profile, "guarded", random, text("hostile." + random.nextInt(2)));
        }

        Exchange answerLastReply(DialogueProfile profile, String register, RandomSource random) {
            if (lastReply == LastReply.ACKNOWLEDGED) return null;
            String key = responseKey();
            Component prompt = loreChapter < 0 ? text(key + ".prompt")
                : text(profile.name().toLowerCase(Locale.ROOT) + ".lore_answer." + loreChapter);
            return new Exchange(prompt, voice(profile, register, random, text(key + ".reply")),
                text(key + ".summary"));
        }

        private String responseKey() {
            return "response." + (lastReply == null ? "event" : lastReply.name().toLowerCase(Locale.ROOT));
        }

        TopicTurn changeTopic(DialogueProfile profile, String register, RandomSource random, Set<Integer> offeredTopics) {
            TopicTurn next = preview(profile, Tone.NEUTRAL, register, random, offeredTopics);
            Component subject = topicText(profile, next.topic(), "subject");
            var exchange = new Exchange(text("response.shift.prompt", subject),
                next.exchange().reply(), text("response.shift.summary", subject));
            return new TopicTurn(next.topic(), next.detail(), next.heard(), exchange);
        }

        TopicTurn followUp(DialogueProfile profile, Tone tone, String register, RandomSource random,
                           Set<Integer> offeredTopics) {
            if (topic < 0) return null;
            offeredTopics.add(topic);
            Component subject = topicText(profile, topic, "subject");
            Component answer = topicText(profile, topic, detail + ".answer");
            if (heard == DETAILS) {
                var exchange = new Exchange(answer.copy().append(" ").append(text("response.topic.signoff")),
                    voice(profile, register, random, text("response.topic.done.reply")),
                    text("response.topic.done.summary"));
                return new TopicTurn(-1, 0, 0, exchange);
            }
            int nextDetail = (detail + 1) % DETAILS;
            String key = tone == Tone.QUESTION ? "followup" : "react";
            Component prompt = tone == Tone.QUESTION ? phrase(key, random, subject) : answer;
            Component fact = topicText(profile, topic, Integer.toString(nextDetail));
            return new TopicTurn(topic, nextDetail, heard + 1,
                new Exchange(prompt, voice(profile, register, random, fact), text("summary." + key, subject)));
        }

        TopicTurn preview(DialogueProfile profile, Tone tone, String register, RandomSource random,
                          Set<Integer> offeredTopics) {
            boolean newTopic = canIntroduceTopic(tone) || offeredTopics.contains(topic);
            int subject = topic;
            if (newTopic) {
                var available = new ArrayList<Integer>(TOPICS);
                for (int i = 0; i < TOPICS; i++) {
                    if (i != topic && !offeredTopics.contains(i)) available.add(i);
                }
                if (!available.isEmpty()) subject = available.get(random.nextInt(available.size()));
            }
            offeredTopics.add(subject);
            int nextDetail = newTopic ? random.nextInt(DETAILS) : (detail + 1) % DETAILS;
            String key = !newTopic && tone == Tone.QUESTION ? "followup" : tone.name().toLowerCase(Locale.ROOT);
            Component subjectText = topicText(profile, subject, "subject");
            Component prompt = phrase(key, random, subjectText);
            Component fact = topicText(profile, subject, Integer.toString(nextDetail));
            return new TopicTurn(subject, nextDetail, newTopic ? 1 : heard + 1,
                new Exchange(prompt, voice(profile, register, random, fact), text("summary." + key, subjectText)));
        }

        void accept(TopicTurn turn) {
            if (turn.topic() < 0) {
                remember(LastReply.TOPIC_DONE);
                return;
            }
            topic = turn.topic();
            detail = turn.detail();
            heard = turn.heard();
            lastReply = null;
            loreChapter = -1;
            slang = null;
        }
    }
}
