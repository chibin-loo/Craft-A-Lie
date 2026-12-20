package com.artlu.craftalie.test;

import static com.artlu.craftalie.test.Fake.check;
import static com.artlu.craftalie.test.Fake.name;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.artlu.craftalie.game.GameItem;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.GamePhase;
import com.artlu.craftalie.game.GameSettings;
import com.artlu.craftalie.game.Voting;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Whole games, start to finish, with fake players: every way a game can end,
 * multiple rounds, ties and revotes, and taking turns at show & tell.
 *
 * Each test has its own environment so they run one after another (the game
 * is global, so two at once would trip over each other).
 */
public class GameFlowTests {
    static {
        ServerMessageEvents.GAME_MESSAGE.register((server, message, overlay) -> {
            if (!overlay) {
                Fake.CHAT.add(message.getString());
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> Fake.tickConnections());
    }

    private static MinecraftServer server(GameTestHelper helper) {
        return helper.getLevel().getServer();
    }

    private static void phaseIs(GameTestHelper helper, GamePhase phase) {
        check(helper, GameManager.getPhase() == phase, "Expected " + phase + " but was " + GameManager.getPhase());
    }

    // ---------- The normal game: two rounds, everyone ready, caught, wrong guess ----------

    @GameTest(environment = "craftalie-gametest:full_game", maxTicks = 1200)
    public void crewCatchesTheImposterOverTwoRounds(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.totalRounds = 2;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol", "Dave");

        helper.startSequence()
                .thenExecute(() -> {
                    check(helper, Fake.console(server, "craftalie start") == 1, "start failed");
                    phaseIs(helper, GamePhase.GATHERING);
                    check(helper, GameManager.getRound() == 1, "should be round 1");

                    // Roles
                    check(helper, players.stream().filter(GameManager::isImposter).count() == 1, "one imposter");
                    ServerPlayer imposter = Fake.imposter(players);
                    String word = GameManager.roleText(Fake.crew(players).get(0));
                    for (ServerPlayer crew : Fake.crew(players)) {
                        check(helper, GameManager.roleText(crew).equals(word), "crew all get the same word");
                    }
                    String clue = GameManager.roleText(imposter);
                    check(helper, clue.startsWith("Hint: ") && !clue.contains(word), "imposter gets a hint: " + clue);

                    // Kit and star
                    for (ServerPlayer p : players) {
                        check(helper, GameItem.is(p.getInventory().getItem(6)), name(p) + " star in slot 6");
                        check(helper, p.getInventory().getItem(0).is(Items.DIAMOND_AXE), name(p) + " axe");
                        check(helper, p.getInventory().getItem(1).is(Items.DIAMOND_PICKAXE), name(p) + " pick");
                        check(helper, p.getInventory().getItem(7).is(Items.FIREWORK_ROCKET)
                                && p.getInventory().getItem(7).getCount() == 2, name(p) + " rockets");
                        check(helper, p.getInventory().getItem(8).getCount() == 64, name(p) + " steak");
                        check(helper, p.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA), name(p) + " elytra");
                    }

                    // Locked settings, wrong-phase actions
                    check(helper, Fake.console(server, "craftalie set gather 100") == 0, "settings should lock");
                    check(helper, GameSettings.gatherSeconds == 2, "gather time unchanged");
                    check(helper, Fake.console(server, "craftalie start") == 0, "can't start twice");
                    check(helper, Fake.run(players.get(0), "craftalie ready") == 0, "no ready while gathering");
                    check(helper, Fake.run(players.get(0), "craftalie vote Bob") == 0, "no voting while gathering");

                    // Use up a rocket, to check it's topped up next round
                    players.get(0).getInventory().getItem(7).shrink(2);
                })
                .thenWaitUntil(() -> phaseIs(helper, GamePhase.MEETING))
                .thenExecute(() -> {
                    check(helper, Fake.chatHas("Time's up!"), "time's up message");
                    for (ServerPlayer p : players) {
                        double d = Math.hypot(p.getX() - 0.5, p.getZ() - 0.5);
                        check(helper, d > 3 && d < 5, name(p) + " should be in the circle, is " + d + " away");
                    }
                    // Everyone clicks ready; the last one ends show & tell early
                    for (int i = 0; i < players.size(); i++) {
                        check(helper, GameManager.getPhase() == GamePhase.MEETING, "still meeting");
                        check(helper, Fake.run(players.get(i), "craftalie ready") == 1, "ready");
                    }
                    check(helper, Fake.chatHas("Everyone's ready, moving on!"), "everyone ready message");
                    phaseIs(helper, GamePhase.GATHERING);
                    check(helper, GameManager.getRound() == 2, "round 2");
                    check(helper, players.get(0).getInventory().countItem(Items.FIREWORK_ROCKET) == 2,
                            "rockets topped up");
                })
                .thenWaitUntil(() -> phaseIs(helper, GamePhase.MEETING))
                .thenWaitUntil(() -> phaseIs(helper, GamePhase.VOTING)) // show & tell timer runs out
                .thenExecute(() -> {
                    ServerPlayer imposter = Fake.imposter(players);
                    List<ServerPlayer> crew = Fake.crew(players);
                    check(helper, Fake.run(crew.get(0), "craftalie vote " + name(crew.get(0))) == 0,
                            "can't vote for yourself");
                    // Change a vote: only one "has voted" line
                    check(helper, Fake.run(crew.get(0), "craftalie vote " + name(crew.get(1))) == 1, "vote");
                    check(helper, Fake.run(crew.get(0), "craftalie vote " + name(imposter)) == 1, "change vote");
                    check(helper, Fake.chatCount(name(crew.get(0)) + " has voted.") == 1, "announced once");
                    check(helper, Voting.voteOf(crew.get(0).getUUID()).equals(imposter.getUUID()), "vote changed");

                    Fake.run(crew.get(1), "craftalie vote " + name(imposter));
                    Fake.run(crew.get(2), "craftalie vote " + name(imposter));
                    phaseIs(helper, GamePhase.VOTING);
                    Fake.run(imposter, "craftalie vote " + name(crew.get(0)));
                    // Everyone voted, so it's counted straight away
                    phaseIs(helper, GamePhase.GUESSING);
                    check(helper, Fake.chatHas(name(imposter) + " WAS the imposter!"), "caught message");

                    check(helper, Fake.run(crew.get(0), "craftalie guess anything") == 0, "only the imposter guesses");
                    check(helper, Fake.console(server, "craftalie skip") == 0, "guess can't be skipped");
                    String word = GameManager.roleText(crew.get(0));
                    check(helper, Fake.run(imposter, "craftalie guess definitely not it") == 1, "guess");
                    phaseIs(helper, GamePhase.WAITING);
                    check(helper, Fake.chatHas("— wrong!"), "wrong guess message");
                    check(helper, Fake.chatHas("The imposter was " + name(imposter) + ". The word was " + word + "."),
                            "reveal message");
                    for (ServerPlayer p : players) {
                        check(helper, Fake.stars(p) == 0, name(p) + " star removed after the game");
                    }
                    check(helper, Voting.candidates().isEmpty(), "votes cleared");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- The imposter gets caught but guesses the word ----------

    @GameTest(environment = "craftalie-gametest:steal_win", maxTicks = 400)
    public void caughtImposterStealsTheWinByGuessing(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    check(helper, Fake.chatHas("has started! 1 round — go"), "one round, not \"1 rounds\"");
                    check(helper, Fake.console(server, "craftalie skip") == 1, "skip gathering");
                    phaseIs(helper, GamePhase.MEETING);
                    check(helper, Fake.chatHas("skipped ahead to show & tell"), "skip message");
                    check(helper, Fake.console(server, "craftalie skip") == 1, "skip show & tell");
                    phaseIs(helper, GamePhase.VOTING);

                    ServerPlayer imposter = Fake.imposter(players);
                    for (ServerPlayer crew : Fake.crew(players)) {
                        Fake.run(crew, "craftalie vote " + name(imposter));
                    }
                    // The imposter doesn't vote; the host ends the vote
                    check(helper, Fake.console(server, "craftalie skip") == 1, "end vote");
                    phaseIs(helper, GamePhase.GUESSING);

                    String word = GameManager.roleText(Fake.crew(players).get(0));
                    // Shouting it in capitals with punctuation still counts
                    check(helper, Fake.run(imposter, "craftalie guess " + word.toUpperCase() + "!") == 1, "guess");
                    phaseIs(helper, GamePhase.WAITING);
                    check(helper, Fake.chatHas("correct! They steal the win!"), "imposter steals the win");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- The crew votes out someone innocent ----------

    @GameTest(environment = "craftalie-gametest:innocent_out", maxTicks = 400)
    public void votingOutSomeoneInnocentLetsTheImposterWin(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    Fake.console(server, "craftalie skip");
                    Fake.console(server, "craftalie skip");
                    ServerPlayer imposter = Fake.imposter(players);
                    ServerPlayer a = Fake.crew(players).get(0);
                    ServerPlayer b = Fake.crew(players).get(1);
                    Fake.run(a, "craftalie vote " + name(b));
                    Fake.run(imposter, "craftalie vote " + name(b));
                    Fake.run(b, "craftalie vote " + name(imposter));
                    phaseIs(helper, GamePhase.WAITING);
                    check(helper, Fake.chatHas(name(b) + " was NOT the imposter!"), "innocent message");
                    check(helper, Fake.chatHas("The imposter was " + name(imposter)), "reveal");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Ties ----------

    @GameTest(environment = "craftalie-gametest:tie_twice", maxTicks = 400)
    public void tiedTwiceTheImposterEscapes(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol", "Dave");

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    Fake.console(server, "craftalie skip");
                    Fake.console(server, "craftalie skip");
                    ServerPlayer imp = Fake.imposter(players);
                    List<ServerPlayer> crew = Fake.crew(players);
                    ServerPlayer c1 = crew.get(0), c2 = crew.get(1), c3 = crew.get(2);

                    Fake.run(imp, "craftalie vote " + name(c1));
                    Fake.run(c1, "craftalie vote " + name(imp));
                    Fake.run(c2, "craftalie vote " + name(c1));
                    Fake.run(c3, "craftalie vote " + name(imp));
                    phaseIs(helper, GamePhase.VOTING);
                    check(helper, Fake.chatHas("It's a tie!"), "tie message");
                    check(helper, Voting.isRevote(), "revote");
                    check(helper, Set.copyOf(Voting.candidates()).equals(Set.of(imp.getUUID(), c1.getUUID())),
                            "only the tied players can be voted for");
                    check(helper, Fake.run(c2, "craftalie vote " + name(c3)) == 0, "c3 isn't in the revote");

                    Fake.run(imp, "craftalie vote " + name(c1));
                    Fake.run(c1, "craftalie vote " + name(imp));
                    Fake.run(c2, "craftalie vote " + name(imp));
                    Fake.run(c3, "craftalie vote " + name(c1));
                    phaseIs(helper, GamePhase.WAITING);
                    check(helper, Fake.chatHas("Tied again — the imposter escapes!"), "tied again");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    @GameTest(environment = "craftalie-gametest:revote_catches", maxTicks = 600)
    public void revoteCatchesTheImposterWhoRunsOutOfTime(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.guessSeconds = 2;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol", "Dave");

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    Fake.console(server, "craftalie skip");
                    Fake.console(server, "craftalie skip");
                    ServerPlayer imp = Fake.imposter(players);
                    List<ServerPlayer> crew = Fake.crew(players);
                    ServerPlayer c1 = crew.get(0), c2 = crew.get(1), c3 = crew.get(2);
                    Fake.run(imp, "craftalie vote " + name(c1));
                    Fake.run(c1, "craftalie vote " + name(imp));
                    Fake.run(c2, "craftalie vote " + name(c1));
                    Fake.run(c3, "craftalie vote " + name(imp));
                    check(helper, Voting.isRevote(), "revote");

                    Fake.run(imp, "craftalie vote " + name(c1));
                    Fake.run(c1, "craftalie vote " + name(imp));
                    Fake.run(c2, "craftalie vote " + name(imp));
                    Fake.run(c3, "craftalie vote " + name(imp));
                    phaseIs(helper, GamePhase.GUESSING);
                })
                // The imposter never guesses
                .thenWaitUntil(() -> phaseIs(helper, GamePhase.WAITING))
                .thenExecute(() -> check(helper, Fake.chatHas("The imposter ran out of time to guess!"),
                        "out of time message"))
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    @GameTest(environment = "craftalie-gametest:nobody_votes", maxTicks = 600)
    public void nobodyVotesTheImposterEscapes(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.voteSeconds = 2;
        Fake.joinAll(server, "Alice", "Bob", "Carol");

        helper.startSequence()
                .thenExecute(() -> Fake.console(server, "craftalie start"))
                // Gathering and show & tell both run out on their own
                .thenWaitUntil(() -> phaseIs(helper, GamePhase.VOTING))
                .thenWaitUntil(() -> phaseIs(helper, GamePhase.WAITING))
                .thenExecute(() -> {
                    check(helper, Fake.chatHas("Votes: none"), "empty tally");
                    check(helper, Fake.chatHas("Nobody voted — the imposter escapes!"), "nobody voted");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Taking turns at show & tell ----------

    @GameTest(environment = "craftalie-gametest:turns", maxTicks = 400)
    public void takingTurnsAtShowAndTell(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.meetingOrder = GameSettings.MeetingOrder.TURNS;
        GameSettings.meetingSeconds = 60;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    Fake.console(server, "craftalie skip");
                    phaseIs(helper, GamePhase.MEETING);
                    check(helper, GameManager.isTakingTurns(), "taking turns");
                    List<UUID> order = List.copyOf(GameManager.turnOrder());
                    check(helper, Set.copyOf(order).equals(Set.copyOf(players.stream().map(ServerPlayer::getUUID)
                            .toList())), "everyone presents once");
                    check(helper, GameManager.secondsLeft() == 20, "time split three ways, was "
                            + GameManager.secondsLeft());
                    check(helper, Fake.chatHas("Show & tell order: "), "order announced");

                    ServerPlayer first = server.getPlayerList().getPlayer(order.get(0));
                    ServerPlayer second = server.getPlayerList().getPlayer(order.get(1));
                    ServerPlayer third = server.getPlayerList().getPlayer(order.get(2));
                    check(helper, Fake.run(second, "craftalie done") == 0, "only the presenter can pass");
                    check(helper, Fake.run(first, "craftalie done") == 1, "presenter passes");
                    check(helper, second.getUUID().equals(GameManager.presenter()), "second is up");
                    check(helper, Fake.console(server, "craftalie skip") == 1, "host skips a turn");
                    check(helper, Fake.chatHas("skipped " + name(second) + "'s turn"), "skip turn message");
                    check(helper, third.getUUID().equals(GameManager.presenter()), "third is up");
                    phaseIs(helper, GamePhase.MEETING);
                    check(helper, Fake.run(third, "craftalie done") == 1, "last presenter passes");
                    phaseIs(helper, GamePhase.VOTING);
                    check(helper, !GameManager.isTakingTurns(), "turns over");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    @GameTest(environment = "craftalie-gametest:presenter_leaves", maxTicks = 400)
    public void presenterWhoLeavesIsSkipped(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.meetingOrder = GameSettings.MeetingOrder.TURNS;
        GameSettings.meetingSeconds = 120;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol", "Dave");
        int[] leftAt = new int[1];

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    Fake.console(server, "craftalie skip");
                    // Get to a presenter who isn't the imposter (the imposter leaving ends the game)
                    if (GameManager.isImposter(server.getPlayerList().getPlayer(GameManager.presenter()))) {
                        Fake.run(server.getPlayerList().getPlayer(GameManager.presenter()), "craftalie done");
                    }
                    leftAt[0] = GameManager.turnIndex();
                    Fake.leave(server.getPlayerList().getPlayer(GameManager.presenter()));
                    check(helper, GameManager.isRunning(), "game goes on");
                })
                // Nobody should have to wait out a 30 second turn for someone who isn't there
                .thenIdle(40)
                .thenExecute(() -> check(helper, GameManager.turnIndex() > leftAt[0]
                        || GameManager.getPhase() != GamePhase.MEETING, "turn should move on"))
                .thenExecute(() -> check(helper, Fake.chatHas("The presenter left"), "presenter left message"))
                .thenExecute(() -> {
                    check(helper, Fake.console(server, "craftalie skip phase") == 1, "skip whole show & tell");
                    phaseIs(helper, GamePhase.VOTING);
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- People leaving and joining ----------

    @GameTest(environment = "craftalie-gametest:imposter_leaves", maxTicks = 200)
    public void imposterLeavingEndsTheGame(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    Fake.leave(Fake.imposter(players));
                    phaseIs(helper, GamePhase.WAITING);
                    check(helper, Fake.chatHas("The imposter left the game — crew wins!"), "crew wins");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    @GameTest(environment = "craftalie-gametest:voter_leaves", maxTicks = 200)
    public void voteEndsWhenTheLastVoterLeaves(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.voteSeconds = 60;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol", "Dave");

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    Fake.console(server, "craftalie skip");
                    Fake.console(server, "craftalie skip");
                    ServerPlayer imp = Fake.imposter(players);
                    List<ServerPlayer> crew = Fake.crew(players);
                    Fake.run(crew.get(0), "craftalie vote " + name(imp));
                    Fake.run(crew.get(1), "craftalie vote " + name(imp));
                    Fake.run(imp, "craftalie vote " + name(crew.get(0)));
                    Fake.leave(crew.get(2)); // the only one who hadn't voted
                })
                .thenWaitUntil(() -> phaseIs(helper, GamePhase.GUESSING))
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    @GameTest(environment = "craftalie-gametest:joiners", maxTicks = 400)
    public void lateJoinersSpectateAndPlayersCanRejoin(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");
        ServerPlayer[] eve = new ServerPlayer[1];
        ServerPlayer[] gina = new ServerPlayer[1];

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    eve[0] = Fake.join(server, "Eve");
                    check(helper, !GameManager.isParticipant(eve[0]), "Eve isn't playing");
                    check(helper, eve[0].isSpectator(), "Eve spectates");

                    // Gina joins in adventure mode (say, on an adventure map)
                    server.setDefaultGameType(net.minecraft.world.level.GameType.ADVENTURE);
                    gina[0] = Fake.join(server, "Gina");
                    server.setDefaultGameType(net.minecraft.world.level.GameType.SURVIVAL);
                    check(helper, gina[0].isSpectator(), "Gina spectates");

                    // A crew member drops out and comes back
                    ServerPlayer crew = Fake.crew(players).get(0);
                    String word = GameManager.roleText(crew);
                    Fake.leave(crew);
                    ServerPlayer back = Fake.join(server, name(crew));
                    check(helper, GameManager.isParticipant(back), "still playing after rejoining");
                    check(helper, !back.isSpectator(), "rejoining player isn't made a spectator");
                    check(helper, GameManager.roleText(back).equals(word), "same word");

                    // Frank watches for a bit, then leaves before the game ends
                    ServerPlayer frank = Fake.join(server, "Frank");
                    check(helper, frank.isSpectator(), "Frank spectates");
                    Fake.leave(frank);
                    // His game mode is saved as he leaves: it must not be spectator, or he'd come back stuck
                    check(helper, !frank.isSpectator(), "Frank should be saved as a normal player when he leaves");

                    Fake.console(server, "craftalie skip");
                    check(helper, Fake.run(eve[0], "craftalie ready") == 0, "spectators can't ready up");
                    Fake.console(server, "craftalie skip");
                    check(helper, Fake.run(eve[0], "craftalie vote Alice") == 0, "spectators can't vote");
                })
                .thenIdle(25) // star upkeep runs once a second
                .thenExecute(() -> {
                    check(helper, Fake.stars(eve[0]) == 0, "spectators get no star");
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        if (GameManager.isParticipant(p)) {
                            check(helper, Fake.stars(p) == 1, name(p) + " has exactly one star");
                        }
                    }
                    check(helper, Fake.console(server, "craftalie stop") == 1, "stop");
                    check(helper, !eve[0].isSpectator(), "Eve can play again after the game");
                    check(helper, gina[0].gameMode() == net.minecraft.world.level.GameType.ADVENTURE,
                            "Gina goes back to adventure, not survival: " + gina[0].gameMode());

                    ServerPlayer frank = Fake.join(server, "Frank");
                    check(helper, !frank.isSpectator(),
                            "Frank left while spectating, and should be able to play when he comes back");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Solo (for testing the mod alone) ----------

    @GameTest(environment = "craftalie-gametest:solo", maxTicks = 200)
    public void soloGameRunsToTheEnd(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        ServerPlayer alice = Fake.join(server, "Alice");

        helper.startSequence()
                .thenExecute(() -> {
                    check(helper, Fake.console(server, "craftalie start") == 0, "3 players needed by default");
                    GameSettings.minPlayers = 1;
                    check(helper, Fake.console(server, "craftalie start") == 1, "solo start");
                    Fake.console(server, "craftalie skip");
                    Fake.console(server, "craftalie skip");
                    check(helper, Fake.run(alice, "craftalie vote Alice") == 1, "solo can vote for themself");
                    if (GameManager.getPhase() == GamePhase.GUESSING) {
                        Fake.run(alice, "craftalie guess nope");
                    }
                    phaseIs(helper, GamePhase.WAITING);
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Custom words and clue modes ----------

    @GameTest(environment = "craftalie-gametest:custom_words", maxTicks = 200)
    public void customWordsAndClueModes(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");

        helper.startSequence()
                .thenExecute(() -> {
                    check(helper, Fake.console(server, "craftalie word add mob hard Creaking | Pale garden | creakings")
                            == 1, "add word");
                    check(helper, Fake.console(server, "craftalie word add mob hard Creaking | Trees") == 0,
                            "duplicate refused");
                    check(helper, Fake.console(server, "craftalie word add mob hard Golem | Iron Golem") == 0,
                            "hint containing the word refused");
                    check(helper, Fake.console(server, "craftalie set words custom") == 1, "custom only");
                    check(helper, Fake.console(server, "craftalie set clue both") == 1, "clue both");
                    check(helper, Fake.console(server, "craftalie start") == 1, "start");

                    check(helper, GameManager.roleText(Fake.crew(players).get(0)).equals("Creaking"), "custom word");
                    String clue = GameManager.roleText(Fake.imposter(players));
                    check(helper, clue.equals("Mob — Hint: Pale garden"), "clue was " + clue);
                    check(helper, Fake.console(server, "craftalie word add mob easy Snow Golem | Cold") == 0,
                            "can't add words mid-game");
                    check(helper, Fake.console(server, "craftalie word remove Creaking") == 0,
                            "can't remove words mid-game");
                    Fake.console(server, "craftalie stop");

                    check(helper, Fake.console(server, "craftalie word remove creakings") == 1, "remove by alias");
                    GameSettings.imposterClue = GameSettings.ImposterClue.CATEGORY;
                    GameSettings.wordSource = GameSettings.WordSource.BUILT_IN;
                    Fake.console(server, "craftalie start");
                    String category = GameManager.roleText(Fake.imposter(players));
                    check(helper, category.matches("Category: (Item|Block|Mob|Mechanic)"), "clue was " + category);
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }

    // ---------- Kits ----------

    @GameTest(environment = "craftalie-gametest:custom_kit", maxTicks = 400)
    public void customKitIsGivenSlotForSlot(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Fake.reset(server);
        GameSettings.totalRounds = 2;
        com.artlu.craftalie.game.CustomKit.set(0, new ItemStack(Items.STONE_SWORD));
        com.artlu.craftalie.game.CustomKit.set(3, new ItemStack(Items.FIREWORK_ROCKET, 5));
        com.artlu.craftalie.game.CustomKit.set(20, new ItemStack(Items.TORCH, 16));
        com.artlu.craftalie.game.CustomKit.set(36, new ItemStack(Items.IRON_HELMET));
        com.artlu.craftalie.game.CustomKit.set(40, new ItemStack(Items.SHIELD));
        GameSettings.kitMode = GameSettings.KitMode.CUSTOM;
        List<ServerPlayer> players = Fake.joinAll(server, "Alice", "Bob", "Carol");
        players.get(0).getInventory().setItem(12, new ItemStack(Items.DIRT, 10)); // cleared at start

        helper.startSequence()
                .thenExecute(() -> {
                    Fake.console(server, "craftalie start");
                    for (ServerPlayer p : players) {
                        check(helper, p.getInventory().getItem(0).is(Items.STONE_SWORD), name(p) + " sword");
                        check(helper, p.getInventory().getItem(3).getCount() == 5, name(p) + " rockets");
                        check(helper, p.getInventory().getItem(20).is(Items.TORCH), name(p) + " torches");
                        check(helper, p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), name(p) + " helmet");
                        check(helper, p.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD), name(p) + " shield");
                        check(helper, !p.getInventory().hasAnyMatching(s -> s.is(Items.DIAMOND_AXE)), "no standard kit");
                        check(helper, GameItem.is(p.getInventory().getItem(6)), name(p) + " star");
                    }
                    check(helper, players.get(0).getInventory().countItem(Items.DIRT) == 0, "inventory cleared");
                    players.get(1).getInventory().getItem(3).shrink(4);
                    Fake.console(server, "craftalie skip");
                    Fake.console(server, "craftalie skip");
                    phaseIs(helper, GamePhase.GATHERING);
                    check(helper, players.get(1).getInventory().countItem(Items.FIREWORK_ROCKET) == 5,
                            "custom kit rockets topped up");
                })
                .thenExecute(() -> Fake.reset(server))
                .thenSucceed();
    }
}
