package com.artlu.craftalie;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.artlu.craftalie.game.Config;
import com.artlu.craftalie.game.CustomWords;
import com.artlu.craftalie.game.Difficulty;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.Hosts;
import com.artlu.craftalie.game.Sounds;
import com.artlu.craftalie.game.WordCategory;
import com.artlu.craftalie.game.WordEntry;
import com.artlu.craftalie.menu.CustomWordsMenu;
import com.artlu.craftalie.menu.KitEditorMenu;
import com.artlu.craftalie.menu.SettingsMenu;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class CraftALieCommands {
    private CraftALieCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
            registerCraftALie(dispatcher);
        });
    }

    private static void registerCraftALie(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("craftalie")
                        .executes(CraftALieCommands::help)
                        // Everyone
                        .then(literal("menu").executes(CraftALieCommands::menu))
                        .then(SettingsCommand.buildList())
                        .then(literal("status").executes(CraftALieCommands::status))
                        .then(literal("role").executes(CraftALieCommands::role))
                        .then(literal("ready").executes(CraftALieCommands::ready))
                        .then(literal("done").executes(CraftALieCommands::done))
                        .then(literal("vote")
                                .then(argument("player", EntityArgument.player()).executes(CraftALieCommands::vote)))
                        .then(literal("guess")
                                .then(argument("word", StringArgumentType.greedyString())
                                        .executes(CraftALieCommands::guess)))
                        .then(buildHost())
                        // Hosts and co-hosts
                        .then(literal("start").requires(CraftALieCommands::isHost).executes(CraftALieCommands::start))
                        .then(literal("stop").requires(CraftALieCommands::isHost).executes(CraftALieCommands::stop))
                        .then(literal("skip").requires(CraftALieCommands::isHost)
                                .executes(ctx -> skip(ctx, false))
                                .then(literal("phase").executes(ctx -> skip(ctx, true))))
                        .then(SettingsCommand.buildSet().requires(CraftALieCommands::isHost))
                        .then(buildWord().requires(CraftALieCommands::isHost))
                        .then(literal("words").requires(CraftALieCommands::isHost).executes(CraftALieCommands::words))
                        .then(literal("kit").requires(CraftALieCommands::isHost).executes(CraftALieCommands::kit)));
    }

    /** Host or co-host, or the server console. */
    static boolean isHost(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return Commands.LEVEL_GAMEMASTERS.check(source.permissions());
        }
        return Hosts.canRun(player, source.getServer());
    }

    private static String sourceName(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player != null ? player.getName().getString() : "The server";
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }

    private static ServerPlayer playerOrFail(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Only players can use this."));
        }
        return player;
    }

    // ---------- Everyone ----------

    private static int help(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        source.sendSuccess(() -> Component.literal("Craft-A-Lie").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                false);
        source.sendSuccess(() -> Component.literal(
                "  /craftalie menu · settings (read-only unless you're a host)\n"
                        + "  During a game, right-click the star in your hotbar, or use:\n"
                        + "  /craftalie role · ready · done · vote <player> · guess <word>\n"
                        + "  /craftalie host · see who's hosting"),
                false);
        if (isHost(source)) {
            source.sendSuccess(() -> Component.literal(
                    "  Hosts: start · stop · skip [phase] · set · words · kit · word add|remove|list\n"
                            + "  Host only: host add|remove|transfer <player>")
                    .withStyle(ChatFormatting.AQUA), false);
        }
        return 1;
    }

    private static int menu(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerOrFail(context.getSource());
        if (player == null) {
            return 0;
        }
        SettingsMenu.open(player, context.getSource().getServer());
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(
                () -> Component.literal("Phase: " + GameManager.getPhase() + " | Round: " + GameManager.getRound()),
                false);
        return 1;
    }

    private static int role(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = playerOrFail(source);
        if (player == null) {
            return 0;
        }
        if (!GameManager.isRunning()) {
            return fail(source, "No game is running.");
        }
        GameManager.revealRole(player);
        return 1;
    }

    private static int ready(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = playerOrFail(source);
        if (player == null) {
            return 0;
        }
        String error = GameManager.toggleReady(source.getServer(), player);
        return error != null ? fail(source, error) : 1;
    }

    private static int done(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = playerOrFail(source);
        if (player == null) {
            return 0;
        }
        String error = GameManager.finishTurn(source.getServer(), player);
        return error != null ? fail(source, error) : 1;
    }

    private static int vote(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer voter = playerOrFail(source);
        if (voter == null) {
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        String error = GameManager.vote(source.getServer(), voter, target);
        return error != null ? fail(source, error) : 1;
    }

    private static int guess(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = playerOrFail(source);
        if (player == null) {
            return 0;
        }
        String word = StringArgumentType.getString(context, "word");
        String error = GameManager.guess(source.getServer(), player, word);
        return error != null ? fail(source, error) : 1;
    }

    // ---------- Hosts ----------

    private static int start(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String problem = GameManager.startProblem(source.getServer());
        if (problem != null) {
            return fail(source, problem);
        }
        GameManager.start(source.getServer());
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!GameManager.isRunning()) {
            return fail(source, "No game is running.");
        }
        GameManager.stop(source.getServer());
        return 1;
    }

    private static int skip(CommandContext<CommandSourceStack> context, boolean wholePhase) {
        CommandSourceStack source = context.getSource();
        String error = GameManager.skip(source.getServer(), sourceName(source), wholePhase);
        return error != null ? fail(source, error) : 1;
    }

    private static int words(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = playerOrFail(context.getSource());
        if (player == null) {
            return 0;
        }
        CustomWordsMenu.open(player, context.getSource().getServer(), 0);
        return 1;
    }

    private static int kit(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = playerOrFail(source);
        if (player == null) {
            return 0;
        }
        if (GameManager.isRunning()) {
            return fail(source, "The kit can't be edited while a game is running.");
        }
        KitEditorMenu.open(player, source.getServer());
        return 1;
    }

    // ---------- /craftalie word ----------

    private static LiteralArgumentBuilder<CommandSourceStack> buildWord() {
        LiteralArgumentBuilder<CommandSourceStack> add = literal("add");
        for (WordCategory category : WordCategory.values()) {
            LiteralArgumentBuilder<CommandSourceStack> byCategory = literal(lower(category));
            for (Difficulty difficulty : Difficulty.values()) {
                byCategory.then(literal(lower(difficulty))
                        .then(argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> addWord(ctx, category, difficulty))));
            }
            add.then(byCategory);
        }
        return literal("word")
                .executes(ctx -> {
                    ServerPlayer player = playerOrFail(ctx.getSource());
                    if (player != null) {
                        CustomWordsMenu.sendAddPrompt(player);
                    }
                    return 1;
                })
                .then(add)
                .then(literal("remove")
                        .then(argument("word", StringArgumentType.greedyString())
                                .executes(CraftALieCommands::removeWord)))
                .then(literal("list").executes(CraftALieCommands::listWords));
    }

    private static int addWord(CommandContext<CommandSourceStack> context, WordCategory category,
            Difficulty difficulty) {
        CommandSourceStack source = context.getSource();
        if (GameManager.isRunning()) {
            return fail(source, "Add words between games.");
        }
        WordEntry entry;
        try {
            entry = CustomWords.add(StringArgumentType.getString(context, "text"), category, difficulty);
        } catch (IllegalArgumentException e) {
            return fail(source, e.getMessage());
        }
        Config.save(source.getServer());
        source.sendSuccess(() -> Component.literal("Added \"" + entry.word() + "\" (hint: " + entry.hint() + ", "
                + category.displayName() + ", " + lower(difficulty) + "). ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal("[Add another]").withStyle(style -> style.withColor(ChatFormatting.AQUA)
                        .withUnderlined(true).withClickEvent(new ClickEvent.SuggestCommand("/craftalie word add "))))
                .append(Component.literal(" "))
                .append(Component.literal("[See the list]").withStyle(style -> style.withColor(ChatFormatting.AQUA)
                        .withUnderlined(true).withClickEvent(new ClickEvent.RunCommand("/craftalie words")))),
                false);
        if (source.getPlayer() != null) {
            Sounds.saved(source.getPlayer());
        }
        return 1;
    }

    private static int removeWord(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (GameManager.isRunning()) {
            return fail(source, "Remove words between games.");
        }
        WordEntry removed = CustomWords.remove(StringArgumentType.getString(context, "word"));
        if (removed == null) {
            return fail(source, "That isn't one of your custom words. (Built-in words can't be removed, "
                    + "but you can switch off their category or difficulty.)");
        }
        Config.save(source.getServer());
        source.sendSuccess(() -> Component.literal("Removed \"" + removed.word() + "\".")
                .withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static int listWords(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<WordEntry> words = CustomWords.all();
        if (words.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No custom words yet. Add one with /craftalie word add"), false);
            return 1;
        }
        source.sendSuccess(() -> Component.literal("Custom words (" + words.size() + "):")
                .withStyle(ChatFormatting.GOLD), false);
        for (WordEntry entry : words) {
            source.sendSuccess(() -> Component.literal("  " + entry.word() + " · hint: " + entry.hint() + " · "
                    + entry.category().displayName() + " · " + lower(entry.difficulty())), false);
        }
        return 1;
    }

    // ---------- /craftalie host ----------

    private static LiteralArgumentBuilder<CommandSourceStack> buildHost() {
        return literal("host")
                .executes(CraftALieCommands::listHosts)
                .then(literal("add").then(argument("player", EntityArgument.player())
                        .executes(ctx -> hostAction(ctx, "add"))))
                .then(literal("remove").then(argument("player", EntityArgument.player())
                        .executes(ctx -> hostAction(ctx, "remove"))))
                .then(literal("transfer").then(argument("player", EntityArgument.player())
                        .executes(ctx -> hostAction(ctx, "transfer"))))
                .then(literal("claim").executes(CraftALieCommands::claimHost));
    }

    private static int hostAction(CommandContext<CommandSourceStack> context, String action)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer by = playerOrFail(source);
        if (by == null) {
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        MinecraftServer server = source.getServer();
        String error = switch (action) {
            case "add" -> Hosts.setCoHost(server, by, target, true);
            case "remove" -> Hosts.setCoHost(server, by, target, false);
            default -> Hosts.handOver(server, by, target);
        };
        return error != null ? fail(source, error) : 1;
    }

    private static int claimHost(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = playerOrFail(source);
        if (player == null) {
            return 0;
        }
        String error = Hosts.claim(source.getServer(), player);
        return error != null ? fail(source, error) : 1;
    }

    private static int listHosts(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        List<String> hosts = new ArrayList<>();
        List<String> coHosts = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            switch (Hosts.roleOf(player, server)) {
                case HOST -> hosts.add(player.getName().getString());
                case CO_HOST -> coHosts.add(player.getName().getString());
                case PLAYER -> {
                }
            }
        }
        String hostText = hosts.isEmpty()
                ? (Hosts.host() == null ? "the world owner / operators (none online)" : "offline")
                : String.join(", ", hosts);
        source.sendSuccess(() -> Component.literal("Host: " + hostText).withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("Co-hosts online: "
                + (coHosts.isEmpty() ? "none" : String.join(", ", coHosts))).withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
