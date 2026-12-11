package ladysnake.mouthminigame.common.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import ladysnake.mouthminigame.common.asmodeus.AsmodaySequence;
import ladysnake.mouthminigame.common.arena.MouthArena;
import ladysnake.mouthminigame.common.entity.MouthChaseMinigame;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.entity.MouthEntity;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class MouthCommand {
    public static LiteralArgumentBuilder<CommandSourceStack> mouthCommand() {
        return literal("mouth")
            .requires(source -> source.hasPermission(2))
            .then(literal("start")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    return startFor(context.getSource(), player);
                })
                .then(argument("player", EntityArgument.player())
                    .executes(context -> {
                        ServerPlayer player = EntityArgument.getPlayer(context, "player");
                        return startFor(context.getSource(), player);
                    })
                )
            )
            .then(literal("arena")
                .then(literal("start")
                    .executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        return startArena(context.getSource(), player);
                    })
                    .then(argument("player", EntityArgument.player())
                        .executes(context -> {
                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                            return startArena(context.getSource(), player);
                        })
                    )
                )
            )
            .then(literal("challenge")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    return startChallenge(context.getSource(), player);
                })
            )
            .then(literal("stop")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    return stopFor(context.getSource(), player);
                })
                .then(argument("player", EntityArgument.player())
                    .executes(context -> {
                        ServerPlayer player = EntityArgument.getPlayer(context, "player");
                        return stopFor(context.getSource(), player);
                    })
                )
            )
            .then(argument("target", EntityArgument.entity())
                .then(argument("open", StringArgumentType.string())
                    .executes(context -> {
                        Entity target = EntityArgument.getEntity(context, "target");
                        if (!(target instanceof MouthEntity mouth)) {
                            context.getSource().sendFailure(Component.literal("Target is not a kingsrequiem:mouth entity"));
                            return 0;
                        }
                        String arg = StringArgumentType.getString(context, "open").trim().toLowerCase(java.util.Locale.ROOT);
                        if ("auto".equals(arg)) {
                            mouth.setAutoAnimating(true);
                            context.getSource().sendSuccess(
                                () -> Component.literal("Mouth auto-animation enabled"), true);
                            return 1;
                        }
                        float open;
                        if ("open".equals(arg)) {
                            open = 1.0F;
                        } else if ("close".equals(arg) || "closed".equals(arg)) {
                            open = 0.0F;
                        } else {
                            try {
                                open = Float.parseFloat(arg);
                            } catch (NumberFormatException e) {
                                context.getSource().sendFailure(Component.literal("Open must be 0.0 to 1.0, 'open', 'close', or 'auto'"));
                                return 0;
                            }
                        }
                        if (open < 0.0F || open > 1.0F) {
                            context.getSource().sendFailure(Component.literal("Open must be from 0.0 to 1.0"));
                            return 0;
                        }
                        mouth.setJawOpen(open);
                        context.getSource().sendSuccess(
                            () -> Component.literal("Mouth animating jaw to " + open), true);
                        return 1;
                    })
                )
            );
    }

    private static int startFor(CommandSourceStack source, ServerPlayer player) {
        if (MouthChaseMinigame.start(player)) {
            source.sendSuccess(() -> Component.literal("Started mouth chase minigame for " + player.getName().getString()), true);
            return 1;
        }
        source.sendFailure(Component.literal("Failed to start mouth chase minigame"));
        return 0;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> asmodaeCommand() {
        return literal("asmodeus")
            .requires(source -> source.hasPermission(2))
            .executes(context -> startAsmodae(context.getSource()))
            .then(literal("stop")
                .executes(context -> stopAsmodae(context.getSource()))
            )
            .then(literal("throne")
                .then(argument("asmoday", EntityArgument.entity())
                    .then(argument("seated", BoolArgumentType.bool())
                        .executes(context -> {
                            Entity target = EntityArgument.getEntity(context, "asmoday");
                            if (!(target instanceof AsmodayEntity asmoday)) {
                                context.getSource().sendFailure(Component.literal("Target is not a kingsrequiem:asmoday entity"));
                                return 0;
                            }
                            asmoday.setThroneSeated(BoolArgumentType.getBool(context, "seated"));
                            context.getSource().sendSuccess(
                                () -> Component.literal("Asmoday throne state: " + asmoday.isThroneSeated()), true);
                            return 1;
                        })
                    )
                )
            );
    }

    /** Click targets used by Asmoday's final right-click choice prompt. */
    public static LiteralArgumentBuilder<CommandSourceStack> asmodayDecisionCommand() {
        return literal("asmodaydecision")
            .then(literal("spare").executes(context -> decideAsmodayEnding(context.getSource(), true)))
            .then(literal("kill").executes(context -> decideAsmodayEnding(context.getSource(), false)));
    }

    private static int decideAsmodayEnding(CommandSourceStack source, boolean spare) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            if (!AsmodaySequence.chooseEnding(player, spare)) {
                source.sendFailure(Component.literal(
                    "You cannot make that choice right now. Right-click the final Asmoday during Chapter 3."
                ));
                return 0;
            }
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            source.sendFailure(Component.literal("You must be a player to choose Asmoday's ending."));
            return 0;
        }
    }

    private static int startAsmodae(CommandSourceStack source) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            if (AsmodaySequence.start(source, player)) {
                source.sendSuccess(() -> Component.literal("Started the Asmoday sequence for " + player.getName().getString()), true);
                return 1;
            }
            source.sendFailure(Component.literal("Failed to start the Asmoday sequence"));
            return 0;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            source.sendFailure(Component.literal("You must be a player to use this command."));
            return 0;
        }
    }

    private static int stopAsmodae(CommandSourceStack source) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            if (AsmodaySequence.stop(player, true)) {
                return 1;
            }
            source.sendFailure(Component.literal("No active Asmoday sequence for " + player.getName().getString()));
            return 0;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            source.sendFailure(Component.literal("You must be a player to use this command."));
            return 0;
        }
    }

    private static int startArena(CommandSourceStack source, ServerPlayer player) {
        if (MouthArena.start(player)) {
            source.sendSuccess(() -> Component.literal("Started mouth arena for " + player.getName().getString()), true);
            return 1;
        }
        source.sendFailure(Component.literal("Failed to start mouth arena"));
        return 0;
    }

    private static int startChallenge(CommandSourceStack source, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        spawnChallenge(level, MouthEntities.MACE_PVPER.get(), player, 3.0D, 0.0D);
        spawnChallenge(level, MouthEntities.SWORD_SHIELD.get(), player, -3.0D, 0.0D);
        spawnChallenge(level, MouthEntities.BULL_DEMON.get(), player, 0.0D, 4.0D);
        player.sendSystemMessage(Component.literal("Answer the papers to make them leave. Hit a paper to fight!"));
        return 1;
    }

    private static <T extends AbstractPvpPlayerMob> void spawnChallenge(
        ServerLevel level,
        EntityType<T> type,
        ServerPlayer player,
        double dx,
        double dz
    ) {
        T mob = type.create(level);
        if (mob == null) {
            return;
        }
        mob.setPos(player.getX() + dx, player.getY() + 0.2D, player.getZ() + dz);
        level.addFreshEntity(mob);
        mob.prepareSpawn();
    }

    private static int stopFor(CommandSourceStack source, ServerPlayer player) {
        if (MouthChaseMinigame.stop(player)) {
            source.sendSuccess(() -> Component.literal("Stopped mouth chase minigame for " + player.getName().getString()), true);
            return 1;
        }
        source.sendFailure(Component.literal("No active mouth chase minigame for " + player.getName().getString()));
        return 0;
    }

    private MouthCommand() {}
}
