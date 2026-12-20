package com.artlu.craftalie.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;

public final class GameManager {
    private static final double CIRCLE_RADIUS = 4.0;

    private static final Random RANDOM = new Random();
    private static final ServerBossEvent TIMER_BAR = new ServerBossEvent(
            UUID.randomUUID(),
            Component.literal(""),
            BossEvent.BossBarColor.GREEN,
            BossEvent.BossBarOverlay.PROGRESS);

    /** Everyone who was online when the game started. */
    private static final Set<UUID> PARTICIPANTS = new HashSet<>();
    /** People who joined mid-game and are watching, and the game mode to give them back. */
    private static final Map<UUID, GameType> SPECTATORS = new HashMap<>();

    private static GamePhase phase = GamePhase.WAITING;
    private static int round = 0;
    private static WordEntry currentWord = null;
    private static UUID imposterId = null;
    private static String imposterName = "nobody";

    /** Show & tell presenting order when taking turns, and whose turn it is (-1 = not taking turns). */
    private static final List<UUID> TURN_ORDER = new ArrayList<>();
    private static int turnIndex = -1;
    /** Players who clicked "ready to move on" during show & tell. */
    private static final Set<UUID> SKIP_READY = new HashSet<>();

    private static int ticksLeft = 0;
    private static int totalTicks = 0;
    private static String timerLabel = "";

    private GameManager() {
    }

    public static GamePhase getPhase() {
        return phase;
    }

    public static int getRound() {
        return round;
    }

    public static boolean isRunning() {
        return phase != GamePhase.WAITING;
    }

    public static boolean isImposter(ServerPlayer player) {
        return player.getUUID().equals(imposterId);
    }

    public static boolean isParticipant(ServerPlayer player) {
        return PARTICIPANTS.contains(player.getUUID());
    }

    // ---------- Starting ----------

    /** Why a game can't start right now, or null if it can. */
    public static String startProblem(MinecraftServer server) {
        if (isRunning()) {
            return "A game is already running.";
        }
        int online = server.getPlayerList().getPlayers().size();
        if (online < GameSettings.minPlayers) {
            return "Need at least " + GameSettings.minPlayers + " players to start (" + online + " online).";
        }
        return null;
    }

    public static void start(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();

        PARTICIPANTS.clear();
        SPECTATORS.clear();
        for (ServerPlayer player : players) {
            PARTICIPANTS.add(player.getUUID());
        }

        currentWord = WordList.random(RANDOM);
        imposterId = pickImposter(players);
        imposterName = nameOf(server, imposterId);
        round = 1;

        int rounds = GameSettings.totalRounds;
        broadcast(server, "Craft-A-Lie has started! " + rounds + (rounds == 1 ? " round" : " rounds")
                + " — go find something!");
        Sounds.gameStart(server);
        if (GameSettings.kitMode == GameSettings.KitMode.CUSTOM && CustomKit.isEmpty()) {
            broadcast(server, "The custom kit is empty, so everyone gets the standard kit this time.");
        }
        for (ServerPlayer player : players) {
            revealRole(player);
            Kit.give(player);
            GameItem.give(player);
        }
        startGathering(server);
    }

    private static UUID pickImposter(List<ServerPlayer> players) {
        if (players.size() == 1) {
            return RANDOM.nextBoolean() ? players.get(0).getUUID() : null;
        }
        return players.get(RANDOM.nextInt(players.size())).getUUID();
    }

    // ---------- Gather & meeting ----------

    private static void startGathering(MinecraftServer server) {
        phase = GamePhase.GATHERING;
        SKIP_READY.clear();
        startTimer(server, "Round " + round + " — Gather", BossEvent.BossBarColor.GREEN, GameSettings.gatherSeconds);

        if (round > 1) {
            Sounds.newRound(server);
            for (ServerPlayer player : onlineParticipants(server)) {
                if (GameSettings.refreshRocketsEachRound) {
                    Kit.refreshRockets(player);
                }
                ScreenText.title(player,
                        Component.literal("ROUND " + round).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Same word — go!"),
                        10, 50, 15);
            }
        }
    }

    private static void endGathering(MinecraftServer server) {
        List<ServerPlayer> players = onlineParticipants(server);
        teleportToMeeting(server.overworld(), players);
        Sounds.timesUp(server);

        for (ServerPlayer player : players) {
            ScreenText.title(player,
                    Component.literal("TIME'S UP!").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                    Component.literal("Show everyone what you brought"),
                    5, 60, 15);
        }
        broadcast(server, "Time's up! Hold up your item and explain how it relates.");
        startMeeting(server);
    }

    private static void startMeeting(MinecraftServer server) {
        phase = GamePhase.MEETING;
        SKIP_READY.clear();
        TURN_ORDER.clear();
        turnIndex = -1;

        if (GameSettings.meetingOrder == GameSettings.MeetingOrder.TURNS) {
            TURN_ORDER.addAll(onlineParticipantIds(server));
            Collections.shuffle(TURN_ORDER, RANDOM);
            List<String> names = TURN_ORDER.stream().map(id -> nameOf(server, id)).toList();
            broadcast(server, "Show & tell order: " + String.join(" → ", names)
                    + " (" + formatTime(turnSeconds()) + " each)");
            startTurn(server, 0);
        } else {
            startTimer(server, "Round " + round + " — Show & tell", BossEvent.BossBarColor.BLUE,
                    GameSettings.meetingSeconds);
        }
    }

    /** The show & tell time is shared evenly between everyone presenting (at least 10s each). */
    private static int turnSeconds() {
        return Math.max(10, GameSettings.meetingSeconds / Math.max(1, TURN_ORDER.size()));
    }

    /** Starts the turn at this index, skipping anyone who has left. Ends show & tell after the last turn. */
    private static void startTurn(MinecraftServer server, int index) {
        while (index < TURN_ORDER.size() && server.getPlayerList().getPlayer(TURN_ORDER.get(index)) == null) {
            index++;
        }
        if (index >= TURN_ORDER.size()) {
            endMeeting(server);
            return;
        }
        turnIndex = index;
        ServerPlayer presenter = server.getPlayerList().getPlayer(TURN_ORDER.get(index));
        String name = presenter.getName().getString();
        startTimer(server, "Show & tell — " + name + " (" + (index + 1) + "/" + TURN_ORDER.size() + ")",
                BossEvent.BossBarColor.BLUE, turnSeconds());

        broadcast(server, "▶ " + name + " is up (" + (index + 1) + "/" + TURN_ORDER.size() + ")");
        for (ServerPlayer player : onlineParticipants(server)) {
            if (player == presenter) {
                ScreenText.title(player,
                        Component.literal("YOUR TURN").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Show your item and explain it"),
                        5, 40, 10);
                Sounds.yourTurn(player);
            } else {
                ScreenText.title(player, Component.empty(),
                        Component.literal(name + " is presenting").withStyle(ChatFormatting.AQUA),
                        5, 30, 10);
                Sounds.turnChange(player);
            }
        }
    }

    /** When a show & tell timer runs out: next person's turn, or on to the next part. */
    private static void nextTurnOrEnd(MinecraftServer server) {
        if (turnIndex >= 0) {
            startTurn(server, turnIndex + 1);
        } else {
            endMeeting(server);
        }
    }

    private static void endMeeting(MinecraftServer server) {
        TURN_ORDER.clear();
        turnIndex = -1;
        SKIP_READY.clear();
        if (round < GameSettings.totalRounds) {
            round++;
            broadcast(server, "Round " + round + " — same word, go find something new!");
            startGathering(server);
        } else {
            startVoting(server);
        }
    }

    // ---------- Skipping ----------

    /**
     * Host skip. With wholePhase false during turn-based show & tell, only the
     * current turn is skipped. Returns an error message, or null.
     */
    public static String skip(MinecraftServer server, String byName, boolean wholePhase) {
        switch (phase) {
            case GATHERING -> {
                broadcast(server, byName + " skipped ahead to show & tell.");
                Sounds.skipped(server);
                endGathering(server);
            }
            case MEETING -> {
                if (!wholePhase && turnIndex >= 0) {
                    broadcast(server, byName + " skipped " + nameOf(server, TURN_ORDER.get(turnIndex)) + "'s turn.");
                    Sounds.skipped(server);
                    startTurn(server, turnIndex + 1);
                } else {
                    broadcast(server, byName + " ended show & tell early.");
                    Sounds.skipped(server);
                    endMeeting(server);
                }
            }
            case VOTING -> {
                broadcast(server, byName + " ended the vote early.");
                Sounds.skipped(server);
                finishVoting(server);
            }
            case GUESSING -> {
                return "The imposter's guess can't be skipped.";
            }
            case WAITING -> {
                return "No game is running.";
            }
        }
        return null;
    }

    /** The presenter says they're finished, so the next person goes. */
    public static String finishTurn(MinecraftServer server, ServerPlayer player) {
        if (phase != GamePhase.MEETING || turnIndex < 0 || !TURN_ORDER.get(turnIndex).equals(player.getUUID())) {
            return "It's not your turn to present.";
        }
        broadcast(server, player.getName().getString() + " is done presenting.");
        startTurn(server, turnIndex + 1);
        return null;
    }

    /** Toggles "ready to move on" for show & tell. Once everyone's ready, it ends early. */
    public static String toggleReady(MinecraftServer server, ServerPlayer player) {
        if (phase != GamePhase.MEETING) {
            return "You can only skip ahead during show & tell.";
        }
        if (!PARTICIPANTS.contains(player.getUUID())) {
            return "Spectators can't skip.";
        }
        boolean nowReady = SKIP_READY.add(player.getUUID());
        if (!nowReady) {
            SKIP_READY.remove(player.getUUID());
        }
        int online = onlineParticipants(server).size();
        int ready = readyCount(server);
        broadcast(server, player.getName().getString() + (nowReady ? " is ready to move on" : " isn't ready any more")
                + " (" + ready + "/" + online + ")");
        Sounds.ready(player, nowReady);
        checkEveryoneReady(server);
        return null;
    }

    private static boolean checkEveryoneReady(MinecraftServer server) {
        List<UUID> online = onlineParticipantIds(server);
        if (phase == GamePhase.MEETING && !online.isEmpty() && SKIP_READY.containsAll(online)) {
            broadcast(server, "Everyone's ready, moving on!");
            Sounds.skipped(server);
            endMeeting(server);
            return true;
        }
        return false;
    }

    // ---------- What the menus need to know ----------

    public static int secondsLeft() {
        return Math.max(0, (ticksLeft + 19) / 20);
    }

    public static boolean isTakingTurns() {
        return phase == GamePhase.MEETING && turnIndex >= 0;
    }

    /** Presenting order (empty when not taking turns). */
    public static List<UUID> turnOrder() {
        return Collections.unmodifiableList(TURN_ORDER);
    }

    public static int turnIndex() {
        return turnIndex;
    }

    public static UUID presenter() {
        return isTakingTurns() ? TURN_ORDER.get(turnIndex) : null;
    }

    public static boolean isReady(UUID id) {
        return SKIP_READY.contains(id);
    }

    public static int readyCount(MinecraftServer server) {
        return (int) onlineParticipantIds(server).stream().filter(SKIP_READY::contains).count();
    }

    public static int onlineParticipantCount(MinecraftServer server) {
        return onlineParticipants(server).size();
    }

    /** What this player was told at the start: the word, or the imposter's clue. */
    public static String roleText(ServerPlayer player) {
        if (currentWord == null) {
            return "";
        }
        return isImposter(player) ? imposterClueText() : currentWord.word();
    }

    // ---------- Voting ----------

    private static void startVoting(MinecraftServer server) {
        phase = GamePhase.VOTING;
        Voting.begin(onlineParticipantIds(server), false);
        startTimer(server, "Vote", BossEvent.BossBarColor.PURPLE, GameSettings.voteSeconds);
        Sounds.voteStart(server);

        for (ServerPlayer player : onlineParticipants(server)) {
            ScreenText.title(player,
                    Component.literal("VOTE!").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                    Component.literal("Who is the imposter? Click a name in chat"),
                    10, 60, 20);
        }
        sendBallot(server);
    }

    private static void sendBallot(MinecraftServer server) {
        MutableComponent line = Component.literal("Vote: ").withStyle(ChatFormatting.GOLD);
        for (UUID id : Voting.candidates()) {
            String name = nameOf(server, id);
            line.append(Component.literal("[" + name + "]").withStyle(style -> style
                    .withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent.RunCommand("/craftalie vote " + name))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal("Vote for " + name)))));
            line.append(Component.literal(" "));
        }
        server.getPlayerList().broadcastSystemMessage(line, false);
    }

    public static String vote(MinecraftServer server, ServerPlayer voter, ServerPlayer target) {
        if (phase != GamePhase.VOTING) {
            return "It's not voting time.";
        }
        if (!PARTICIPANTS.contains(voter.getUUID())) {
            return "Spectators can't vote.";
        }
        if (!Voting.isCandidate(target.getUUID())) {
            return target.getName().getString() + " can't be voted for right now.";
        }
        boolean solo = onlineParticipants(server).size() == 1;
        if (!solo && voter.getUUID().equals(target.getUUID())) {
            return "You can't vote for yourself.";
        }

        boolean changedVote = Voting.hasVoted(voter.getUUID());
        Voting.cast(voter.getUUID(), target.getUUID());
        Sounds.voteCast(voter);
        voter.sendSystemMessage(Component.literal(
                (changedVote ? "Changed your vote to " : "You voted for ") + target.getName().getString())
                .withStyle(ChatFormatting.GRAY));
        if (!changedVote) {
            broadcast(server, voter.getName().getString() + " has voted.");
        }

        if (Voting.everyoneVoted(onlineParticipantIds(server))) {
            finishVoting(server);
        }
        return null;
    }

    private static void finishVoting(MinecraftServer server) {
        broadcast(server, "Votes: " + tallyText(server));
        List<UUID> top = Voting.mostVoted();

        if (top.isEmpty()) {
            endGame(server, true, "Nobody voted — the imposter escapes!");
            return;
        }

        if (top.size() > 1) {
            if (!Voting.isRevote()) {
                broadcast(server, "It's a tie! Revote between the tied players.");
                Voting.begin(top, true);
                startTimer(server, "Revote", BossEvent.BossBarColor.PURPLE, GameSettings.voteSeconds);
                sendBallot(server);
            } else {
                endGame(server, true, "Tied again — the imposter escapes!");
            }
            return;
        }

        UUID votedOut = top.get(0);
        String votedName = nameOf(server, votedOut);
        if (votedOut.equals(imposterId)) {
            startGuessing(server, votedName);
        } else {
            endGame(server, true, votedName + " was NOT the imposter!");
        }
    }

    private static String tallyText(MinecraftServer server) {
        Map<UUID, Integer> tally = Voting.tally();
        if (tally.isEmpty()) {
            return "none";
        }
        StringBuilder text = new StringBuilder();
        for (Map.Entry<UUID, Integer> entry : tally.entrySet()) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(nameOf(server, entry.getKey())).append(" ").append(entry.getValue());
        }
        return text.toString();
    }

    // ---------- Imposter's guess ----------

    private static void startGuessing(MinecraftServer server, String votedName) {
        phase = GamePhase.GUESSING;
        startTimer(server, "Imposter's guess", BossEvent.BossBarColor.YELLOW, GameSettings.guessSeconds);
        Sounds.caught(server);
        broadcast(server, votedName + " WAS the imposter! They get one guess at the word to steal the win...");

        ServerPlayer imposter = server.getPlayerList().getPlayer(imposterId);
        if (imposter != null) {
            ScreenText.title(imposter,
                    Component.literal("CAUGHT!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Type /craftalie guess <word>"),
                    5, 80, 15);
        }
    }

    public static String guess(MinecraftServer server, ServerPlayer player, String text) {
        if (phase != GamePhase.GUESSING) {
            return "You can't guess right now.";
        }
        if (!isImposter(player)) {
            return "Only the imposter can guess.";
        }
        String attempt = text.trim();
        String name = player.getName().getString();
        if (currentWord.matches(attempt)) {
            endGame(server, true, name + " guessed \"" + attempt + "\" — correct! They steal the win!");
        } else {
            endGame(server, false, name + " guessed \"" + attempt + "\" — wrong!");
        }
        return null;
    }

    // ---------- Ending ----------

    private static void endGame(MinecraftServer server, boolean imposterWins, String reason) {
        String word = currentWord.word();

        Component title = imposterWins
                ? Component.literal("IMPOSTER WINS").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                : Component.literal("CREW WINS").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        Component subtitle = Component.literal("Imposter: " + imposterName + "  |  Word: " + word);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ScreenText.title(player, title, subtitle, 10, 100, 30);
        }
        Sounds.gameOver(server, imposterWins);
        broadcast(server, reason);
        broadcast(server, "The imposter was " + imposterName + ". The word was " + word + ".");
        restoreSpectators(server);
        GameItem.removeFromEveryone(server);
        reset();
    }

    public static void stop(MinecraftServer server) {
        restoreSpectators(server);
        GameItem.removeFromEveryone(server);
        reset();
        broadcast(server, "Craft-A-Lie has been stopped.");
    }

    /** Spectators go back to the game mode they joined with (not always survival). */
    private static void restoreSpectators(MinecraftServer server) {
        for (Map.Entry<UUID, GameType> entry : SPECTATORS.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                player.setGameMode(entry.getValue());
            }
        }
        SPECTATORS.clear();
    }

    public static void reset() {
        phase = GamePhase.WAITING;
        round = 0;
        currentWord = null;
        imposterId = null;
        imposterName = "nobody";
        ticksLeft = 0;
        totalTicks = 0;
        timerLabel = "";
        PARTICIPANTS.clear();
        SPECTATORS.clear();
        TURN_ORDER.clear();
        turnIndex = -1;
        SKIP_READY.clear();
        Voting.clear();
        TIMER_BAR.removeAllPlayers();
    }

    // ---------- Safety: damage, death, join, leave ----------

    /** Return false to cancel damage. */
    public static boolean allowDamage(LivingEntity entity, DamageSource source) {
        if (!isRunning() || !(entity instanceof ServerPlayer player) || !PARTICIPANTS.contains(player.getUUID())) {
            return true;
        }
        // Nobody gets hurt while talking or voting
        if (phase == GamePhase.MEETING || phase == GamePhase.VOTING || phase == GamePhase.GUESSING) {
            return false;
        }
        // No player-vs-player unless the host turned it on (arrows count as the
        // shooter)
        if (!GameSettings.allowPvp && source.getEntity() instanceof Player attacker && attacker != player) {
            return false;
        }
        return true;
    }

    public static void onJoin(ServerPlayer player, MinecraftServer server) {
        if (!isRunning()) {
            GameItem.removeFrom(player); // left over from a game they missed the end of
            return;
        }
        TIMER_BAR.addPlayer(player);

        if (PARTICIPANTS.contains(player.getUUID())) {
            player.sendSystemMessage(Component.literal("Welcome back! The game is still going.")
                    .withStyle(ChatFormatting.YELLOW));
            revealRole(player);
        } else {
            SPECTATORS.put(player.getUUID(), player.gameMode());
            player.setGameMode(GameType.SPECTATOR);
            player.sendSystemMessage(Component.literal(
                    "A game of Craft-A-Lie is in progress — you're spectating until the next one.")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    public static void onLeave(ServerPlayer player, MinecraftServer server) {
        if (!isRunning()) {
            return;
        }
        // Their game mode is saved as they leave: give theirs back now, or
        // they'd still be spectating when they come back after the game.
        GameType before = SPECTATORS.remove(player.getUUID());
        if (before != null) {
            player.setGameMode(before);
        }
        if (player.getUUID().equals(imposterId)) {
            endGame(server, false, "The imposter left the game — crew wins!");
        }
    }

    // ---------- Timer ----------

    private static void startTimer(MinecraftServer server, String label, BossEvent.BossBarColor color, int seconds) {
        timerLabel = label;
        totalTicks = Math.max(1, seconds * 20);
        ticksLeft = totalTicks;

        TIMER_BAR.setColor(color);
        TIMER_BAR.setProgress(1.0f);
        TIMER_BAR.setName(Component.literal(label + ": " + formatTime(seconds)));
        TIMER_BAR.removeAllPlayers();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            TIMER_BAR.addPlayer(player);
        }
    }

    public static void tick(MinecraftServer server) {
        if (phase == GamePhase.WAITING) {
            return;
        }

        // Keep everyone's game menu item in place (it can be dropped or lost on death)
        if (server.getTickCount() % 20 == 0) {
            GameItem.tick(server);
        }

        // If someone who wasn't ready left, everyone left may be ready now
        if (phase == GamePhase.MEETING && !SKIP_READY.isEmpty() && checkEveryoneReady(server)) {
            return;
        }

        // The presenter left: don't make everyone wait out an empty turn
        if (isTakingTurns() && server.getPlayerList().getPlayer(TURN_ORDER.get(turnIndex)) == null) {
            broadcast(server, "The presenter left, so the next person is up.");
            startTurn(server, turnIndex + 1);
            return;
        }

        // If a voter left, don't keep waiting for them
        if (phase == GamePhase.VOTING) {
            List<UUID> voters = onlineParticipantIds(server);
            if (!voters.isEmpty() && Voting.everyoneVoted(voters)) {
                finishVoting(server);
                return;
            }
        }

        ticksLeft--;

        if (ticksLeft % 20 == 0) {
            int secondsLeft = ticksLeft / 20;
            TIMER_BAR.setProgress((float) ticksLeft / totalTicks);
            TIMER_BAR.setName(Component.literal(timerLabel + ": " + formatTime(secondsLeft)));
            if (secondsLeft <= 10) {
                TIMER_BAR.setColor(BossEvent.BossBarColor.RED);
            }
            if (secondsLeft >= 1 && secondsLeft <= 5) {
                Sounds.countdown(server, secondsLeft);
            }
            if (phase == GamePhase.GATHERING && (secondsLeft == 60 || secondsLeft == 30)
                    && totalTicks > secondsLeft * 20) {
                broadcast(server, (secondsLeft == 60 ? "1 minute" : "30 seconds") + " left to find something!");
                Sounds.timeWarning(server);
            }
        }

        if (ticksLeft <= 0) {
            switch (phase) {
                case GATHERING -> endGathering(server);
                case MEETING -> nextTurnOrEnd(server);
                case VOTING -> finishVoting(server);
                case GUESSING -> endGame(server, false, "The imposter ran out of time to guess!");
                case WAITING -> {
                }
            }
        }
    }

    // ---------- Teleport ----------

    private static void teleportToMeeting(ServerLevel level, List<ServerPlayer> players) {
        int count = players.size();
        int meetingX = GameSettings.meetingX;
        int meetingZ = GameSettings.meetingZ;
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            double x = meetingX + 0.5 + Math.cos(angle) * CIRCLE_RADIUS;
            double z = meetingZ + 0.5 + Math.sin(angle) * CIRCLE_RADIUS;

            int blockX = (int) Math.floor(x);
            int blockZ = (int) Math.floor(z);
            level.getChunk(blockX >> 4, blockZ >> 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);

            double dx = (meetingX + 0.5) - x;
            double dz = (meetingZ + 0.5) - z;
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;

            players.get(i).teleportTo(level, x, y, z, Set.of(), yaw, 0f, true);
        }
    }

    // ---------- Roles ----------

    public static void revealRole(ServerPlayer player) {
        Sounds.roleReveal(player, isImposter(player));
        if (isImposter(player)) {
            String clue = imposterClueText();
            ScreenText.title(player,
                    Component.literal("IMPOSTER").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal(clue).withStyle(ChatFormatting.GOLD),
                    10, 80, 20);
            player.sendSystemMessage(Component.literal(
                    "You are the IMPOSTER. " + clue + ". Blend in!")
                    .withStyle(ChatFormatting.RED));
        } else {
            ScreenText.title(player,
                    Component.literal(currentWord.word()).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal("You are NOT the imposter").withStyle(ChatFormatting.GRAY),
                    10, 80, 20);
            player.sendSystemMessage(Component.literal(
                    "Your word is: " + currentWord.word() + ". Find something related!")
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    private static String imposterClueText() {
        return switch (GameSettings.imposterClue) {
            case HINT -> "Hint: " + currentWord.hint();
            case CATEGORY -> "Category: " + currentWord.category().displayName();
            case BOTH -> currentWord.category().displayName() + " — Hint: " + currentWord.hint();
        };
    }

    // ---------- Helpers ----------

    private static List<ServerPlayer> onlineParticipants(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream()
                .filter(p -> PARTICIPANTS.contains(p.getUUID()))
                .toList();
    }

    private static List<UUID> onlineParticipantIds(MinecraftServer server) {
        return onlineParticipants(server).stream().map(ServerPlayer::getUUID).toList();
    }

    private static String nameOf(MinecraftServer server, UUID id) {
        if (id == null) {
            return "nobody";
        }
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player != null ? player.getName().getString() : "someone who left";
    }

    private static String formatTime(int totalSeconds) {
        return String.format("%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    private static void broadcast(MinecraftServer server, String message) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(message), false);
    }
}