package com.artlu.craftalie.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.GamePhase;
import com.artlu.craftalie.game.GameSettings;
import com.artlu.craftalie.game.Hosts;
import com.artlu.craftalie.game.Sounds;
import com.artlu.craftalie.game.Voting;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the Craft-A-Lie star in your hotbar opens during a game.
 *
 * <pre>
 *  row 0   . . . . [status] . . . .
 *  row 1   . [your word] . [main action] . [turn / done] . [how to play] .
 *  row 2-3 voting: everyone you can vote for · show & tell turns: the order
 *  row 4   (empty)
 *  row 5   hosts only: [skip turn] [skip ahead] . [stop] . [settings] . [close]
 * </pre>
 */
public final class GameMenu extends ButtonMenu {
    private static final int SLOT_STATUS = 4;
    private static final int SLOT_ROLE = 10;
    private static final int SLOT_ACTION = 12;
    private static final int SLOT_TURN = 14;
    private static final int SLOT_HELP = 16;
    private static final int SLOT_SKIP_TURN = 46;
    private static final int SLOT_SKIP = 47;
    private static final int SLOT_STOP = 49;
    private static final int SLOT_SETTINGS = 51;
    private static final int SLOT_CLOSE = 53;
    private static final int FIRST_HEAD = 18;
    private static final int MAX_HEADS = 18;

    public static void open(ServerPlayer player, MinecraftServer server) {
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, p) -> new GameMenu(containerId, inventory, player, server),
                Component.literal("Craft-A-Lie")));
    }

    private GameMenu(int containerId, Inventory inventory, ServerPlayer viewer, MinecraftServer server) {
        super(containerId, inventory, new SimpleContainer(SIZE), viewer, server);
        redraw();
    }

    private boolean isHost() {
        return Hosts.canRun(viewer, server);
    }

    private boolean isPlaying() {
        return GameManager.isParticipant(viewer);
    }

    // ---------- Clicks ----------

    @Override
    protected void onButton(int slot, Click click) {
        if (slot == SLOT_CLOSE) {
            Sounds.uiClick(viewer);
            requestClose();
            return;
        }
        if (!GameManager.isRunning()) {
            deny("The game has ended");
            return;
        }
        if (slot == SLOT_ROLE && isPlaying()) {
            requestClose();
            GameManager.revealRole(viewer); // shows the title again
            return;
        }
        if (slot == SLOT_ACTION) {
            clickAction();
            return;
        }
        if (slot == SLOT_TURN && viewer.getUUID().equals(GameManager.presenter())) {
            String error = GameManager.finishTurn(server, viewer);
            if (error != null) {
                deny(error);
            } else {
                Sounds.uiClick(viewer);
            }
            return;
        }
        if (slot >= FIRST_HEAD && slot < FIRST_HEAD + MAX_HEADS && GameManager.getPhase() == GamePhase.VOTING) {
            clickVote(slot - FIRST_HEAD);
            return;
        }
        if (slot >= 45 && isHost()) {
            clickHostControl(slot, click);
        }
    }

    private void clickAction() {
        GamePhase phase = GameManager.getPhase();
        if (phase == GamePhase.MEETING) {
            String error = GameManager.toggleReady(server, viewer);
            if (error != null) {
                deny(error);
            }
        } else if (phase == GamePhase.GUESSING && GameManager.isImposter(viewer)) {
            // Chat is the only place to type, so close and drop the command into it
            requestClose();
            viewer.sendSystemMessage(Component.literal("Click here, type your guess, press Enter")
                    .withStyle(style -> style.withColor(ChatFormatting.GOLD).withUnderlined(true)
                            .withClickEvent(new ClickEvent.SuggestCommand("/craftalie guess "))
                            .withHoverEvent(new HoverEvent.ShowText(Component.literal("/craftalie guess <word>")))));
        }
    }

    private void clickVote(int index) {
        List<UUID> candidates = voteCandidates();
        if (index >= candidates.size()) {
            return;
        }
        ServerPlayer target = server.getPlayerList().getPlayer(candidates.get(index));
        if (target == null) {
            deny("They left the game");
            return;
        }
        String error = GameManager.vote(server, viewer, target);
        if (error != null) {
            deny(error);
        }
    }

    private void clickHostControl(int slot, Click click) {
        String error = null;
        switch (slot) {
            case SLOT_SKIP_TURN -> {
                if (!GameManager.isTakingTurns()) {
                    return;
                }
                error = GameManager.skip(server, viewer.getName().getString(), false);
            }
            case SLOT_SKIP -> {
                if (!click.shift()) {
                    deny("Shift-click to " + skipLabel().toLowerCase());
                    return;
                }
                error = GameManager.skip(server, viewer.getName().getString(), true);
            }
            case SLOT_STOP -> {
                if (!click.shift()) {
                    deny("Shift-click to stop the game");
                    return;
                }
                GameManager.stop(server);
                requestClose();
                return;
            }
            case SLOT_SETTINGS -> {
                Sounds.uiTab(viewer);
                switchTo(() -> SettingsMenu.open(viewer, server));
                return;
            }
            default -> {
                return;
            }
        }
        if (error != null) {
            deny(error);
        } else {
            Sounds.uiClick(viewer);
        }
    }

    // ---------- Drawing ----------

    @Override
    protected String state() {
        UUID presenter = GameManager.presenter();
        UUID myVote = Voting.voteOf(viewer.getUUID());
        return GameManager.getPhase() + "|" + GameManager.getRound() + "|" + GameManager.secondsLeft() + "|"
                + GameManager.turnIndex() + "|" + presenter + "|" + GameManager.readyCount(server) + "|"
                + GameManager.isReady(viewer.getUUID()) + "|" + myVote + "|" + Voting.candidates() + "|"
                + isHost() + "|" + server.getPlayerList().getPlayers().size();
    }

    @Override
    protected void render() {
        drawFrame();
        set(SLOT_CLOSE, closeButton());
        if (!GameManager.isRunning()) {
            set(SLOT_STATUS, Icon.of(Items.CLOCK).name("No game running", ChatFormatting.GRAY).build());
            return;
        }
        set(SLOT_STATUS, statusIcon());
        set(SLOT_ROLE, roleIcon());
        ItemStack action = actionIcon();
        if (action != null) {
            set(SLOT_ACTION, action);
        }
        ItemStack turn = turnIcon();
        if (turn != null) {
            set(SLOT_TURN, turn);
        }
        set(SLOT_HELP, SettingsMenu.helpIcon());

        if (GameManager.getPhase() == GamePhase.VOTING) {
            renderVoteHeads();
        } else if (GameManager.isTakingTurns()) {
            renderTurnOrder();
        }
        if (isHost()) {
            renderHostControls();
        }
    }

    private ItemStack statusIcon() {
        GamePhase phase = GameManager.getPhase();
        return Icon.of(Items.CLOCK)
                .name(Component.literal(SettingsMenu.phaseName(phase) + "  ").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(formatTime(GameManager.secondsLeft()))
                                .withStyle(ChatFormatting.WHITE)))
                .line("Round " + GameManager.getRound() + " of " + GameSettings.totalRounds, ChatFormatting.GRAY)
                .line(switch (phase) {
                    case GATHERING -> "Find something that fits the word";
                    case MEETING -> "Show your item and explain it";
                    case VOTING -> "Vote for who you think is the imposter";
                    case GUESSING -> "The imposter is guessing the word";
                    case WAITING -> "";
                }, ChatFormatting.GRAY)
                .build();
    }

    private ItemStack roleIcon() {
        if (!isPlaying()) {
            return Icon.of(Items.ENDER_EYE).name("You're spectating", ChatFormatting.GRAY)
                    .line("You'll get a role next game", ChatFormatting.DARK_GRAY).build();
        }
        if (GameManager.isImposter(viewer)) {
            return Icon.of(Items.DYE.red()).name("You're the IMPOSTER", ChatFormatting.RED, ChatFormatting.BOLD)
                    .line(GameManager.roleText(viewer), ChatFormatting.GOLD)
                    .line("Blend in: bring something that", ChatFormatting.GRAY)
                    .line("might fit, and listen closely", ChatFormatting.GRAY)
                    .blank().line("Click to show it on screen again", ChatFormatting.YELLOW).build();
        }
        return Icon.of(Items.PAPER)
                .name(Component.literal("Your word: ").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(GameManager.roleText(viewer))
                                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)))
                .line("You're not the imposter", ChatFormatting.GRAY)
                .blank().line("Click to show it on screen again", ChatFormatting.YELLOW).build();
    }

    /** The main button: ready to move on (show & tell) or make your guess (caught imposter). */
    private ItemStack actionIcon() {
        GamePhase phase = GameManager.getPhase();
        if (phase == GamePhase.MEETING && isPlaying()) {
            boolean ready = GameManager.isReady(viewer.getUUID());
            int count = GameManager.readyCount(server);
            int total = GameManager.onlineParticipantCount(server);
            return Icon.of(ready ? Items.DYE.lime() : Items.DYE.gray())
                    .name(ready ? "Ready to move on ✔" : "Ready to move on?",
                            ready ? ChatFormatting.GREEN : ChatFormatting.WHITE)
                    .glow(ready)
                    .line(count + " of " + total + " ready", ChatFormatting.AQUA)
                    .line("When everyone's ready, show & tell", ChatFormatting.GRAY)
                    .line("ends early", ChatFormatting.GRAY)
                    .blank()
                    .line(ready ? "Click to take it back" : "Click when you're done listening", ChatFormatting.YELLOW)
                    .build();
        }
        if (phase == GamePhase.VOTING) {
            UUID vote = Voting.voteOf(viewer.getUUID());
            return Icon.of(Items.WRITABLE_BOOK).name("Vote below", ChatFormatting.LIGHT_PURPLE)
                    .line(vote == null ? "You haven't voted yet" : "You voted for " + nameOf(vote),
                            vote == null ? ChatFormatting.GRAY : ChatFormatting.GREEN)
                    .line("Click a head to vote (you can change it)", ChatFormatting.GRAY)
                    .build();
        }
        if (phase == GamePhase.GUESSING && GameManager.isImposter(viewer)) {
            return Icon.of(Items.NAME_TAG).name("Make your guess", ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .glow(true)
                    .line("Guess the word right to steal the win", ChatFormatting.GRAY)
                    .blank().line("Click, then type your guess in chat", ChatFormatting.YELLOW).build();
        }
        return null;
    }

    /** Show & tell, taking turns: who's up, or "I'm done" if it's you. */
    private ItemStack turnIcon() {
        UUID presenter = GameManager.presenter();
        if (presenter == null) {
            return null;
        }
        String progress = (GameManager.turnIndex() + 1) + " of " + GameManager.turnOrder().size();
        if (presenter.equals(viewer.getUUID())) {
            return Icon.of(Items.EMERALD).name("I'm done presenting", ChatFormatting.GREEN, ChatFormatting.BOLD)
                    .glow(true)
                    .line("It's your turn (" + progress + ")", ChatFormatting.AQUA)
                    .blank().line("Click to pass to the next person", ChatFormatting.YELLOW).build();
        }
        ServerPlayer player = server.getPlayerList().getPlayer(presenter);
        Icon icon = player != null ? Icon.head(player) : Icon.of(Items.PLAYER_HEAD);
        return icon.name("Now presenting: " + nameOf(presenter), ChatFormatting.AQUA)
                .line("Turn " + progress, ChatFormatting.GRAY).build();
    }

    private void renderTurnOrder() {
        List<UUID> order = GameManager.turnOrder();
        int current = GameManager.turnIndex();
        for (int i = 0; i < order.size() && i < MAX_HEADS; i++) {
            UUID id = order.get(i);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            boolean done = i < current;
            boolean now = i == current;
            Icon icon = player != null && !done ? Icon.head(player) : Icon.of(Items.SKELETON_SKULL);
            icon.name((i + 1) + ". " + nameOf(id),
                    now ? ChatFormatting.AQUA : done ? ChatFormatting.DARK_GRAY : ChatFormatting.WHITE)
                    .glow(now)
                    .line(now ? "Presenting now" : done ? "Done" : i == current + 1 ? "Up next" : "Waiting",
                            now ? ChatFormatting.AQUA : ChatFormatting.GRAY);
            set(FIRST_HEAD + i, icon.build());
        }
    }

    /** Everyone you can vote for (not yourself, unless you're playing alone). */
    private List<UUID> voteCandidates() {
        List<UUID> list = new ArrayList<>();
        boolean solo = GameManager.onlineParticipantCount(server) == 1;
        for (UUID id : Voting.candidates()) {
            if (solo || !id.equals(viewer.getUUID())) {
                list.add(id);
            }
        }
        return list;
    }

    private void renderVoteHeads() {
        List<UUID> candidates = voteCandidates();
        UUID myVote = Voting.voteOf(viewer.getUUID());
        for (int i = 0; i < candidates.size() && i < MAX_HEADS; i++) {
            UUID id = candidates.get(i);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            boolean mine = id.equals(myVote);
            Icon icon = player != null ? Icon.head(player) : Icon.of(Items.SKELETON_SKULL);
            icon.name(nameOf(id), mine ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.WHITE).glow(mine);
            if (mine) {
                icon.line("✔ Your vote", ChatFormatting.LIGHT_PURPLE);
            }
            icon.blank().line(isPlaying() ? "Click to vote for " + nameOf(id) : "Spectators can't vote",
                    isPlaying() ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY);
            set(FIRST_HEAD + i, icon.build());
        }
    }

    private void renderHostControls() {
        GamePhase phase = GameManager.getPhase();
        if (GameManager.isTakingTurns()) {
            set(SLOT_SKIP_TURN, Icon.of(Items.ARROW).name("Skip turn", ChatFormatting.AQUA)
                    .line("Moves on to the next person", ChatFormatting.GRAY)
                    .blank().line("Click to skip " + nameOf(GameManager.presenter()), ChatFormatting.YELLOW)
                    .build());
        }
        if (phase != GamePhase.GUESSING) {
            Icon skip = Icon.of(Items.SPECTRAL_ARROW).name(skipLabel(), ChatFormatting.GOLD);
            switch (phase) {
                case GATHERING -> skip.line("Ends gathering now: everyone is", ChatFormatting.GRAY)
                        .line("pulled back to the meeting spot", ChatFormatting.GRAY);
                case MEETING -> skip.line("Ends show & tell for everyone", ChatFormatting.GRAY);
                case VOTING -> skip.line("Counts the votes cast so far", ChatFormatting.GRAY);
                default -> {
                }
            }
            set(SLOT_SKIP, skip.blank().line("Shift-click (host only)", ChatFormatting.YELLOW).build());
        }
        set(SLOT_STOP, Icon.of(Items.CONCRETE.red()).name("■ Stop game", ChatFormatting.RED, ChatFormatting.BOLD)
                .line("Ends the game for everyone", ChatFormatting.GRAY)
                .blank().line("Shift-click to stop", ChatFormatting.YELLOW).build());
        set(SLOT_SETTINGS, Icon.of(Items.COMPARATOR).name("Settings", ChatFormatting.WHITE)
                .line("View settings (locked mid-game)", ChatFormatting.GRAY)
                .line("and manage hosts", ChatFormatting.GRAY).build());
    }

    private static String skipLabel() {
        return switch (GameManager.getPhase()) {
            case GATHERING -> "Skip to show & tell";
            case MEETING -> "End show & tell";
            case VOTING -> "End the vote now";
            default -> "Skip";
        };
    }

    private String nameOf(UUID id) {
        if (id == null) {
            return "nobody";
        }
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player != null ? player.getName().getString() : "someone who left";
    }
}
