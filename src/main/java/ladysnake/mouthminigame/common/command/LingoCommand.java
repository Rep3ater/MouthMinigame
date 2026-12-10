package ladysnake.mouthminigame.common.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import ladysnake.mouthminigame.common.dialogue.LingoDictionary;
import ladysnake.mouthminigame.common.dialogue.LingoDictionary.Category;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class LingoCommand {
    private LingoCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        var add = literal("add");
        for (Category category : Category.values()) {
            var spelling = argument("text", StringArgumentType.string());
            var pronunciation = argument("pronunciation", StringArgumentType.string())
                .executes(context -> add(context, category, text(context, "pronunciation", false), ""));
            if (category == Category.THING) {
                pronunciation.then(argument("article", StringArgumentType.string())
                    .executes(context -> add(context, category, text(context, "pronunciation", false),
                        text(context, "article", true))));
            }
            add.then(literal(category.key()).then(argument("id", StringArgumentType.word())
                .then(spelling.executes(context -> add(context, category, text(context, "text", false), ""))
                    .then(pronunciation))));
        }
        return literal("lingo").requires(source -> source.hasPermission(2))
            .then(add)
            .then(literal("list").executes(LingoCommand::list))
            .then(literal("pronounce").then(existingId().then(argument("pronunciation", StringArgumentType.greedyString())
                .executes(LingoCommand::pronounce))))
            .then(literal("article").then(existingId().then(argument("article", StringArgumentType.string())
                .executes(LingoCommand::article))))
            .then(literal("delete").then(existingId().executes(LingoCommand::delete)));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> existingId() {
        return argument("id", StringArgumentType.word()).suggests((context, builder) ->
            SharedSuggestionProvider.suggest(dictionary(context).entries().stream().map(LingoDictionary.Entry::id), builder));
    }

    private static int add(CommandContext<CommandSourceStack> context, Category category,
                           String pronunciation, String article) throws CommandSyntaxException {
        String id = StringArgumentType.getString(context, "id");
        if (!id.matches("[a-z0-9_-]{1,32}")) throw error("Use um ID de até 32 caracteres com a-z, 0-9, _ ou -.");
        var dictionary = dictionary(context);
        if (dictionary.get(id) != null) throw error("Esse ID já existe. Apague a entrada para mudar a grafia.");
        if (dictionary.entries().size() >= LingoDictionary.CAPACITY) throw error("O dicionário já tem 50 entradas.");
        if (article.length() > 12) throw error("Use um artigo de até 12 caracteres.");
        String spelling = text(context, "text", false);
        int milestone = dictionary.add(id, category, spelling, pronunciation, article);
        context.getSource().sendSuccess(() -> Component.literal("Entrada adicionada: " + id), false);
        if (milestone != 0) {
            var players = context.getSource().getServer().getPlayerList();
            players.getPlayers().forEach(dictionary::awardMilestones);
            players.broadcastSystemMessage(Component.literal(milestone == 20
                ? "Dicionário do reino: 20 expressões! Balão de Prata."
                : "Dicionário do reino: 50 expressões! Balão de Ouro. O reino tem assunto de sobra!").withStyle(
                    milestone == 20 ? ChatFormatting.GRAY : ChatFormatting.GOLD), false);
            if (milestone == 50) {
                for (var player : players.getPlayers()) {
                    player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.NOTE,
                        player.getX(), player.getEyeY() + 0.4, player.getZ(), 12, 0.65, 0.3, 0.65, 0);
                }
            }
        }
        return 1;
    }

    private static int pronounce(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String id = StringArgumentType.getString(context, "id");
        var dictionary = dictionary(context);
        var entry = dictionary.get(id);
        if (entry == null) throw error("Entrada desconhecida: " + id);
        dictionary.pronounce(entry, text(context, "pronunciation", false));
        context.getSource().sendSuccess(() -> Component.literal("Pronúncia atualizada: " + id), false);
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String id = StringArgumentType.getString(context, "id");
        if (!dictionary(context).delete(id)) throw error("Entrada desconhecida: " + id);
        context.getSource().sendSuccess(() -> Component.literal("Entrada apagada: " + id), false);
        return 1;
    }

    private static int article(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String id = StringArgumentType.getString(context, "id");
        var dictionary = dictionary(context);
        var entry = dictionary.get(id);
        if (entry == null || entry.category() != Category.THING) throw error("Somente entradas de coisa têm artigo.");
        String article = text(context, "article", true);
        if (article.length() > 12) throw error("Use um artigo de até 12 caracteres.");
        dictionary.changeArticle(entry, article);
        context.getSource().sendSuccess(() -> Component.literal("Artigo atualizado: " + id), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        var entries = dictionary(context).entries();
        context.getSource().sendSuccess(() -> Component.literal("Dicionário do reino (" + entries.size() + "/50)"), false);
        for (var entry : entries) {
            context.getSource().sendSuccess(() -> Component.literal(entry.id() + " [" + entry.category().key() + "] ")
                .append(Component.literal(entry.displayText()).withStyle(ChatFormatting.GOLD))
                .append(" · " + entry.spokenText()), false);
        }
        return entries.size();
    }

    private static LingoDictionary dictionary(CommandContext<CommandSourceStack> context) {
        return LingoDictionary.get(context.getSource().getServer());
    }

    private static String text(CommandContext<CommandSourceStack> context, String argument,
                               boolean allowEmpty) throws CommandSyntaxException {
        String text = StringArgumentType.getString(context, argument).strip();
        if ((!allowEmpty && text.isEmpty()) || text.length() > 48 || text.chars().anyMatch(Character::isISOControl)
            || text.contains("§")) throw error("Use texto simples com até 48 caracteres.");
        return text;
    }

    private static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message)).create();
    }
}
