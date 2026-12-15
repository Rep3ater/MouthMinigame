package ladysnake.mouthminigame.common.castle;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import ladysnake.mouthminigame.common.castle.DialogueNpc.Gender;
import ladysnake.mouthminigame.common.castle.DialogueNpc.Gesture;
import ladysnake.mouthminigame.common.compat.SkinRestorerCompat;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold.Action;
import ladysnake.mouthminigame.common.drunk.DrunkHandler;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.MouthEntity;
import ladysnake.mouthminigame.common.identity.UnknownIdentityEffects;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class KingsRequiemDebugCommand {
    private static final int GESTURE_TICKS = 40;

    private KingsRequiemDebugCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return literal("krdebug")
            .requires(source -> source.hasPermission(2))
            .executes(context -> reply(context, "Use /krdebug npc <entity>, player <player>, or mouth <entity>. "
                + "Tab shows the available commands."))
            .then(npcCommands())
            .then(playerCommands())
            .then(mouthCommands());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> npcCommands() {
        var gender = literal("gender").executes(forNpc((context, npc) -> describeGender(npc)));
        for (Gender value : Gender.values()) {
            gender.then(literal(key(value)).executes(forNpc((context, npc) -> {
                npc.setGenderOverride(value);
                return describeGender(npc);
            })));
        }

        var gesture = literal("gesture").executes(forNpc((context, npc) -> "Gesture " + key(npc.gesture())));
        for (Gesture value : Gesture.values()) {
            gesture.then(literal(key(value))
                .executes(forNpc((context, npc) -> playGesture(npc, value, GESTURE_TICKS)))
                .then(argument("ticks", IntegerArgumentType.integer(1, 6000))
                    .executes(forNpc((context, npc) -> playGesture(npc, value, IntegerArgumentType.getInteger(context, "ticks"))))));
        }

        return literal("npc").then(argument("npc", EntityArgument.entity())
            .executes(forNpc((context, npc) -> inspectNpc(npc)))
            .then(literal("inspect").executes(forNpc((context, npc) -> inspectNpc(npc))))
            .then(gender)
            .then(skinCommands())
            .then(literal("name")
                .then(literal("reset").executes(forNpc((context, npc) -> {
                    npc.setCustomName(null);
                    return "Restored the default name.";
                })))
                .then(literal("set").then(argument("name", StringArgumentType.greedyString())
                    .executes(forNpc((context, npc) -> {
                        String name = StringArgumentType.getString(context, "name");
                        npc.setCustomName(Component.literal(name));
                        return "Name set to " + name;
                    })))))
            .then(literal("ai").then(argument("enabled", BoolArgumentType.bool()).executes(forNpc((context, npc) -> {
                boolean enabled = BoolArgumentType.getBool(context, "enabled");
                npc.setNoAi(!enabled);
                if (!enabled) npc.getNavigation().stop();
                return "AI enabled: " + enabled;
            }))))
            .then(literal("glow").then(argument("enabled", BoolArgumentType.bool()).executes(forNpc((context, npc) -> {
                boolean enabled = BoolArgumentType.getBool(context, "enabled");
                npc.setGlowingTag(enabled);
                return "Glowing: " + enabled;
            }))))
            .then(literal("heal").executes(forNpc((context, npc) -> {
                npc.heal(npc.getMaxHealth());
                return "Healed to " + npc.getHealth() + " health.";
            })))
            .then(literal("clear_target").executes(forNpc((context, npc) -> {
                npc.setTarget(null);
                npc.getNavigation().stop();
                return "Cleared the current combat target.";
            })))
            .then(literal("inventory").executes(forNpc((context, npc) -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                npc.openAdminInventory(player);
                return "Opened inventory for " + npc.getDisplayName().getString() + ".";
            })))
            .then(gesture)
            .then(relationshipCommands())
            .then(pregnancyCommands()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> skinCommands() {
        var skinSource = argument("source", StringArgumentType.string())
            .executes(forNpc((context, npc) -> restoreSkin(context, npc, null)))
            .then(literal("classic").executes(forNpc((context, npc) -> restoreSkin(context, npc, "classic"))))
            .then(literal("slim").executes(forNpc((context, npc) -> restoreSkin(context, npc, "slim"))));
        return literal("skin")
            .executes(forNpc((context, npc) -> "Skin " + skin(npc)))
            .then(literal("reset").executes(forNpc((context, npc) -> {
                npc.clearSkin();
                return "Restored the default skin.";
            })))
            .then(literal("set").then(argument("texture", ResourceLocationArgument.id())
                .executes(forNpc((context, npc) -> {
                    var texture = ResourceLocationArgument.getId(context, "texture");
                    if (!texture.getPath().startsWith("textures/") || !texture.getPath().endsWith(".png")) {
                        throw error("Use a texture ID like kingsrequiem:textures/entity/fresh_moves/maid.png.");
                    }
                    npc.setSkin(texture);
                    return "Skin set to " + texture;
                }))))
            .then(literal("restorer")
                .requires(source -> SkinRestorerCompat.isLoaded())
                .then(argument("provider", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(SkinRestorerCompat.providers(), builder))
                    .then(skinSource)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> relationshipCommands() {
        var type = literal("type");
        for (String relationship : List.of("none", "friendship", "romance")) {
            type.then(literal(relationship).executes(forNpc((context, npc) -> {
                var player = EntityArgument.getPlayer(context, "partner");
                if (PartnerHousehold.isSpouse(npc, player)) throw error("Use separate before changing a spouse's relationship.");
                if (relationship.equals("romance") && PartnerHousehold.hasSpouse(npc)) {
                    throw error("This NPC already has a spouse.");
                }
                DialogueNetworking.setRelationship(player, npc, relationship.equals("none") ? "" : relationship);
                return relationshipStatus(npc, player);
            })));
        }
        return literal("relationship").then(argument("partner", EntityArgument.player())
            .executes(forNpc((context, npc) -> relationshipStatus(npc, EntityArgument.getPlayer(context, "partner"))))
            .then(literal("bond").then(argument("score", IntegerArgumentType.integer(-20, DialogueProfile.MAX_BOND))
                .executes(forNpc((context, npc) -> {
                    var player = EntityArgument.getPlayer(context, "partner");
                    DialogueNetworking.setFriendship(player, npc, IntegerArgumentType.getInteger(context, "score"));
                    return relationshipStatus(npc, player);
                }))))
            .then(type)
            .then(literal("marry").executes(forNpc((context, npc) -> householdAction(context, npc, Action.PROPOSE))))
            .then(literal("separate").executes(forNpc((context, npc) -> householdAction(context, npc, Action.SEPARATE)))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pregnancyCommands() {
        return literal("pregnancy")
            .executes(forNpc((context, npc) -> pregnancyStatus(npc)))
            .then(literal("start").then(argument("co_parent", EntityArgument.player())
                .executes(forNpc((context, npc) -> {
                    if (!npc.startPregnancy(EntityArgument.getPlayer(context, "co_parent"))) {
                        throw error("Pregnancy requires an eligible adult female NPC with no active pregnancy.");
                    }
                    return pregnancyStatus(npc);
                }))))
            .then(literal("age").then(argument("hours", IntegerArgumentType.integer(0, (int) TimeUnit.MILLISECONDS.toHours(FamilyPregnancy.WEEK_MILLIS)))
                .executes(forNpc((context, npc) -> setPregnancyAge(npc, TimeUnit.HOURS.toMillis(IntegerArgumentType.getInteger(context, "hours")))))))
            .then(literal("labor").executes(forNpc((context, npc) -> {
                requirePregnancy(npc);
                if (npc.activePregnancy().laborTicks() >= 0) return pregnancyStatus(npc);
                return setPregnancyAge(npc, FamilyPregnancy.WEEK_MILLIS);
            })))
            .then(literal("deliver").executes(forNpc((context, npc) -> {
                requirePregnancy(npc);
                if (!npc.finishPregnancy((ServerLevel) npc.level())) {
                    throw error("Delivery needs open ground nearby and no active combat target.");
                }
                return "Delivered the child.";
            })))
            .then(literal("cancel").executes(forNpc((context, npc) -> {
                requirePregnancy(npc);
                npc.clearPregnancy();
                return "Cleared the active pregnancy.";
            })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> playerCommands() {
        return literal("player").then(argument("player", EntityArgument.player())
            .executes(context -> {
                var player = EntityArgument.getPlayer(context, "player");
                var drunk = player.getEffect(UnknownIdentityEffects.DRUNK);
                return reply(context, player.getScoreboardName() + " | Asmoday trust: " + CastleSecurity.isTrustedByAsmoday(player)
                    + " | Hidden: " + CastleSecurity.isHidden(player) + " | Armed: " + CastleSecurity.isArmed(player)
                    + " | Drunk level: " + (drunk == null ? 0 : drunk.getAmplifier() + 1));
            })
            .then(literal("trust").then(argument("trusted", BoolArgumentType.bool()).executes(context -> {
                boolean trusted = BoolArgumentType.getBool(context, "trusted");
                CastleSecurity.setTrusted(EntityArgument.getPlayer(context, "player"), trusted);
                return reply(context, "Asmoday trust: " + trusted);
            })))
            .then(literal("shots").then(argument("count", IntegerArgumentType.integer(1, DrunkHandler.MAX_AMPLIFIER + 1))
                .executes(context -> {
                    var player = EntityArgument.getPlayer(context, "player");
                    int count = IntegerArgumentType.getInteger(context, "count");
                    for (int i = 0; i < count; i++) DrunkHandler.addShot(player);
                    return reply(context, "Applied the effects of " + count + " shot(s) to " + player.getScoreboardName() + ".");
                }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> mouthCommands() {
        return literal("mouth").then(argument("mouth", EntityArgument.entity())
            .executes(context -> {
                var mouth = mouth(context);
                return reply(context, "Jaw: " + mouth.getJawOpen() + " | Scale: " + mouth.getMouthScale()
                    + " | Auto-animation: " + mouth.isAutoAnimating());
            })
            .then(literal("jaw").then(argument("open", FloatArgumentType.floatArg(0, 1)).executes(context -> {
                float open = FloatArgumentType.getFloat(context, "open");
                mouth(context).setJawOpenImmediate(open);
                return reply(context, "Jaw opened to " + open);
            })))
            .then(literal("scale").then(argument("scale", FloatArgumentType.floatArg(0.1F, 4.0F)).executes(context -> {
                float scale = FloatArgumentType.getFloat(context, "scale");
                mouth(context).setMouthScale(scale);
                return reply(context, "Mouth scale set to " + scale);
            })))
            .then(literal("auto").then(argument("enabled", BoolArgumentType.bool()).executes(context -> {
                boolean enabled = BoolArgumentType.getBool(context, "enabled");
                mouth(context).setAutoAnimating(enabled);
                return reply(context, "Mouth auto-animation: " + enabled);
            }))));
    }

    private static String inspectNpc(DialogueNpc npc) {
        String details = npc.getName().getString() + " (" + BuiltInRegistries.ENTITY_TYPE.getKey(npc.getType()) + ")\n"
            + npc.getUUID() + " | " + npc.level().dimension().location() + " | " + npc.blockPosition().toShortString() + "\n"
            + describeGender(npc) + " | Skin " + skin(npc) + " | " + pregnancyStatus(npc) + "\n"
            + "AI enabled: " + !npc.isNoAi() + " | Health: " + npc.getHealth() + "/" + npc.getMaxHealth()
            + " | Gesture: " + key(npc.gesture());
        if (npc instanceof AsmodayEntity asmoday) {
            details += "\nAsmoday seated: " + asmoday.isThroneSeated() + " | Spared: " + asmoday.isSpared()
                + " | Weakened: " + asmoday.isWeakened() + " | Finale form: " + asmoday.isFinaleForm();
        }
        return details;
    }

    private static String describeGender(DialogueNpc npc) {
        return "Gender: " + (npc.isFemale() ? "female" : "male") + " (mode: " + key(npc.genderOverride()) + ")";
    }

    private static String skin(DialogueNpc npc) {
        String provider = npc.restoredSkinSource();
        if (!provider.isEmpty()) return "Skin Restorer (" + provider + ")";
        var skin = npc.getCustomSkin();
        return skin == null ? "default" : skin.toString();
    }

    private static String restoreSkin(CommandContext<CommandSourceStack> context, DialogueNpc npc, String model)
            throws CommandSyntaxException {
        var source = context.getSource();
        var server = source.getServer();
        String provider = StringArgumentType.getString(context, "provider");
        String input = StringArgumentType.getString(context, "source");
        var loading = SkinRestorerCompat.fetch(provider, input, model);
        long request = npc.beginSkinRequest();
        loading.whenCompleteAsync((property, failure) -> {
            if (!npc.isCurrentSkinRequest(request)) {
                source.sendFailure(Component.literal("The NPC skin request was superseded or the NPC is no longer loaded."));
            } else if (failure != null || property == null) {
                source.sendFailure(Component.literal("Skin Restorer could not find a skin using " + provider + "."));
            } else if (server.getSessionService().unpackTextures(property).skin() == null) {
                source.sendFailure(Component.literal("This provider returned a texture that Minecraft cannot load."));
            } else {
                npc.setRestoredSkin(provider, property);
                source.sendSuccess(() -> Component.literal("NPC skin applied using " + provider + "."), false);
            }
        }, server);
        return "Fetching NPC skin using " + provider + "...";
    }

    private static String playGesture(DialogueNpc npc, Gesture gesture, int ticks) {
        npc.startGesture(gesture, ticks);
        return "Gesture: " + key(gesture) + " for " + ticks + " ticks.";
    }

    private static String relationshipStatus(DialogueNpc npc, ServerPlayer player) {
        String relationship = DialogueNetworking.relationship(player, npc);
        if (PartnerHousehold.isSpouse(npc, player)) relationship = "spouse";
        return player.getScoreboardName() + " | Relationship: " + (relationship.isEmpty() ? "none" : relationship)
            + " | Bond: " + DialogueNetworking.friendship(player, npc);
    }

    private static String householdAction(CommandContext<CommandSourceStack> context, DialogueNpc npc, Action action)
        throws CommandSyntaxException {
        var player = EntityArgument.getPlayer(context, "partner");
        String result = DialogueNetworking.householdAction(player, npc, DialogueNetworking.friendship(player, npc), action);
        if (!result.equals(action.key())) {
            throw error(Component.translatable(DialogueProfile.KEY + "household." + result));
        }
        return relationshipStatus(npc, player);
    }

    private static String pregnancyStatus(DialogueNpc npc) {
        var pregnancy = npc.activePregnancy();
        if (pregnancy == null) return "No active pregnancy.";
        long now = System.currentTimeMillis();
        if (pregnancy.laborTicks() >= 0) return "In labor | Co-parent: " + pregnancy.coParent();
        long remainingMinutes = Math.ceilDiv(pregnancy.remaining(now), TimeUnit.MINUTES.toMillis(1));
        return "Pregnancy: " + pregnancy.progress(now) * 100 / FamilyPregnancy.FULL_PROGRESS + "% | "
            + remainingMinutes + " real-world minutes to labor | Co-parent: " + pregnancy.coParent();
    }

    private static String setPregnancyAge(DialogueNpc npc, long elapsedMillis) throws CommandSyntaxException {
        requirePregnancy(npc);
        npc.setPregnancyAge(elapsedMillis);
        return elapsedMillis == FamilyPregnancy.WEEK_MILLIS ? "Labor is due on the next pregnancy update." : pregnancyStatus(npc);
    }

    private static void requirePregnancy(DialogueNpc npc) throws CommandSyntaxException {
        if (npc.activePregnancy() == null) throw error("This NPC has no active pregnancy.");
    }

    private static MouthEntity mouth(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        if (EntityArgument.getEntity(context, "mouth") instanceof MouthEntity mouth) return mouth;
        throw error("Select a Kings Requiem mouth entity.");
    }

    private static Command<CommandSourceStack> forNpc(NpcAction action) {
        return context -> {
            if (!(EntityArgument.getEntity(context, "npc") instanceof DialogueNpc npc) || !npc.isAlive()) {
                throw error("Select a living Kings Requiem NPC.");
            }
            return reply(context, action.run(context, npc));
        };
    }

    private static int reply(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().sendSuccess(() -> Component.literal(message), false);
        return Command.SINGLE_SUCCESS;
    }

    private static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static CommandSyntaxException error(String message) {
        return error(Component.literal(message));
    }

    private static CommandSyntaxException error(Component message) {
        return new SimpleCommandExceptionType(message).create();
    }

    @FunctionalInterface
    private interface NpcAction {
        String run(CommandContext<CommandSourceStack> context, DialogueNpc npc) throws CommandSyntaxException;
    }
}
