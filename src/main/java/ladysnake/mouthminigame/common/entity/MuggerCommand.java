package ladysnake.mouthminigame.common.entity;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;

public final class MuggerCommand {
    private MuggerCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("summonmugger").requires(source -> source.hasPermission(2))
            .executes(context -> summon(context.getSource().getPlayerOrException()))
            .then(Commands.argument("target", EntityArgument.player())
                .executes(context -> summon(EntityArgument.getPlayer(context, "target"))));
    }

    private static int summon(ServerPlayer player) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (player.isCreative() || player.isSpectator()) {
            throw new SimpleCommandExceptionType(Component.translatable("command.kingsrequiem.mugger.mode")).create();
        }
        var level = player.serverLevel();
        for (BlockPos pos : BlockPos.withinManhattan(player.blockPosition(), 4, 2, 4)) {
            double distance = pos.distToCenterSqr(player.position());
            if (distance < 9 || distance > 25 || !level.getBlockState(pos.below()).isFaceSturdy(
                level, pos.below(), net.minecraft.core.Direction.UP)) continue;
            BeggarEntity mugger = MouthEntities.BEGGAR.get().create(level);
            if (mugger == null) break;
            mugger.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            if (!level.noCollision(mugger) || !mugger.hasLineOfSight(player) || mugger.isInWater()) continue;
            mugger.markMuggingTarget(player);
            mugger.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.COMMAND, null);
            if (level.addFreshEntity(mugger)) return 1;
        }
        throw new SimpleCommandExceptionType(Component.translatable("command.kingsrequiem.mugger.space")).create();
    }
}
