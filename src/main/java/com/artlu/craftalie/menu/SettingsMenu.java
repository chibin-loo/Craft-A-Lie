package com.artlu.craftalie.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.artlu.craftalie.game.Config;
import com.artlu.craftalie.game.CustomKit;
import com.artlu.craftalie.game.CustomWords;
import com.artlu.craftalie.game.Difficulty;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.GamePhase;
import com.artlu.craftalie.game.GameSettings;
import com.artlu.craftalie.game.Hosts;
import com.artlu.craftalie.game.Sounds;
import com.artlu.craftalie.game.WordCategory;
import com.artlu.craftalie.game.WordList;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The settings screen.
 *
 * <pre>
 *  row 0   [status] [Game] . [Words] . [Kit] . [Hosts] [help]
 *  row 1   ------------ tab underline ------------
 *  row 2-4 the open tab
 *  row 5   [reset]  .  .  .  [start/stop]  .  .  .  [close]
 * </pre>
 *
 * Hosts and co-hosts can change things; everyone else gets a read-only view.
 */
public final class SettingsMenu extends ButtonMenu {
    private static final int SLOT_STATUS = 0;
    private static final int SLOT_HELP = 8;
    private static final int SLOT_RESET = 45;
    private static final int SLOT_START_STOP = 49;
    private static final int SLOT_CLOSE = 53;
    private static final int SLOT_CUSTOM_WORDS = 25;
    private static final int SLOT_EDIT_KIT = 34;
    private static final int SLOT_MEETING_SPOT = 31;

    private static final Component TITLE = Component.literal("Craft-A-Lie Settings");

    public enum Tab {
        GAME(1, Items.CLOCK, "Game", "Rounds, timers, show & tell order,", "PvP and sounds"),
        WORDS(3, Items.BOOK, "Words", "Which secret words can come up,", "your own words, and the imposter's clue"),
        KIT(5, Items.DIAMOND_PICKAXE, "Kit", "What everyone gets at the start,", "or a kit you build yourself"),
        HOSTS(7, Items.GOLDEN_HELMET, "Hosts", "Who runs the game. Add co-hosts", "or hand hosting to someone else");

        final int slot;
        final Item icon;
        final String title;
        final String[] description;

        Tab(int slot, Item icon, String title, String... description) {
            this.slot = slot;
            this.icon = icon;
            this.title = title;
            this.description = description;
        }
    }

    /**
     * One setting button.
     *
     * @param label    short name, also used in the "settings changed" chat summary
     * @param value    current value as text (null for display-only buttons)
     * @param icon     how the button looks right now
     * @param controls lines explaining how to click it
     * @param action   what a click does (null for display-only buttons)
     * @param unused   when true, a note says this setting isn't used right now
     */
    private record Widget(int slot, String label, Supplier<String> value, Supplier<Icon> icon,
            List<String> controls, Consumer<Click> action, BooleanSupplier unused) {
    }

    // Must come before WIDGETS: buildWidgets() reads it.
    private static final BooleanSupplier CUSTOM_KIT = () -> GameSettings.kitMode == GameSettings.KitMode.CUSTOM;
    private static final Map<Tab, List<Widget>> WIDGETS = buildWidgets();

    private final Map<String, String> settingsWhenOpened;
    private Tab tab;
    private boolean startAfterClose = false;

    // ---------- Opening ----------

    public static void open(ServerPlayer player, MinecraftServer server) {
        open(player, server, Tab.GAME);
    }

    public static void open(ServerPlayer player, MinecraftServer server, Tab tab) {
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, p) -> new SettingsMenu(containerId, inventory, player, server, tab),
                TITLE));
    }

    private SettingsMenu(int containerId, Inventory inventory, ServerPlayer viewer, MinecraftServer server, Tab tab) {
        super(containerId, inventory, new SimpleContainer(SIZE), viewer, server);
        this.tab = tab;
        this.settingsWhenOpened = snapshot();
        redraw();
    }

    private boolean canEdit() {
        return Hosts.canRun(viewer, server);
    }

    // ---------- Clicks ----------

    @Override
    protected void onButton(int slot, Click click) {
        if (slot == SLOT_CLOSE) {
            Sounds.uiClick(viewer);
            requestClose();
            return;
        }
        for (Tab t : Tab.values()) {
            if (slot == t.slot) {
                if (t != tab) {
                    tab = t;
                    Sounds.uiTab(viewer);
                    redraw();
                }
                return;
            }
        }
        if (slot == SLOT_START_STOP) {
            clickStartStop(click);
            return;
        }
        if (slot == SLOT_RESET) {
            clickReset(click);
            return;
        }
        if (tab == Tab.WORDS && slot == SLOT_CUSTOM_WORDS) {
            if (!canEdit()) {
                deny("Only hosts can see custom words (they'd spoil the game)");
                return;
            }
            Sounds.uiTab(viewer);
            switchTo(() -> CustomWordsMenu.open(viewer, server, 0));
            return;
        }
        if (tab == Tab.GAME && slot == SLOT_MEETING_SPOT) {
            String problem = editProblem();
            if (problem != null) {
                deny(problem);
                return;
            }
            if (viewer.level() != server.overworld()) {
                deny("Stand in the overworld to set the meeting spot");
                return;
            }
            GameSettings.meetingX = (int) Math.floor(viewer.getX());
            GameSettings.meetingZ = (int) Math.floor(viewer.getZ());
            Sounds.uiClick(viewer);
            tell("Meeting spot set to where you're standing", ChatFormatting.GREEN);
            redraw();
            return;
        }
        if (tab == Tab.KIT && slot == SLOT_EDIT_KIT) {
            String problem = editProblem();
            if (problem != null) {
                deny(problem);
                return;
            }
            Sounds.uiTab(viewer);
            switchTo(() -> KitEditorMenu.open(viewer, server));
            return;
        }
        if (tab == Tab.HOSTS) {
            clickHost(slot, click);
            return;
        }
        for (Widget widget : WIDGETS.get(tab)) {
            if (widget.slot() == slot && widget.action() != null) {
                String problem = editProblem();
                if (problem != null) {
                    deny(problem);
                    return;
                }
                widget.action().accept(click);
                Sounds.uiClick(viewer);
                redraw();
                return;
            }
        }
    }

    private void clickStartStop(Click click) {
        if (!canEdit()) {
            deny("Only hosts can start or stop the game");
            return;
        }
        if (GameManager.isRunning()) {
            if (!click.shift()) {
                deny("Shift-click to stop the game");
                return;
            }
            GameManager.stop(server);
            Sounds.uiClick(viewer);
            redraw();
            return;
        }
        String problem = GameManager.startProblem(server);
        if (problem != null) {
            deny(problem);
            return;
        }
        // Start once the menu has closed, so the role reveal and kit aren't hidden behind it.
        startAfterClose = true;
        requestClose();
    }

    private void clickReset(Click click) {
        String problem = editProblem();
        if (problem != null) {
            deny(problem);
            return;
        }
        if (!click.shift()) {
            deny("Shift-click to reset every setting to its default");
            return;
        }
        GameSettings.resetToDefaults();
        Sounds.uiClick(viewer);
        redraw();
    }

    private void clickHost(int slot, Click click) {
        List<ServerPlayer> players = hostTabPlayers();
        int index = slot - 18;
        if (index < 0 || index >= players.size()) {
            return;
        }
        ServerPlayer target = players.get(index);
        String error;
        if (click.shift()) {
            error = Hosts.handOver(server, viewer, target);
        } else {
            boolean isCo = Hosts.roleOf(target, server) == Hosts.Role.CO_HOST;
            error = Hosts.setCoHost(server, viewer, target, !isCo);
        }
        if (error != null) {
            deny(error);
        } else {
            Sounds.uiClick(viewer);
            redraw();
        }
    }

    /** Why this viewer can't change settings right now, or null if they can. */
    private String editProblem() {
        if (!canEdit()) {
            return "Only hosts can change settings";
        }
        if (GameManager.isRunning()) {
            return "Settings are locked while a game is running";
        }
        return null;
    }

    @Override
    protected void onClosed() {
        announceAndSaveChanges();
        if (startAfterClose) {
            startAfterClose = false;
            String problem = GameManager.startProblem(server);
            if (problem == null) {
                GameManager.start(server);
            } else {
                viewer.sendSystemMessage(Component.literal(problem).withStyle(ChatFormatting.RED));
            }
        }
    }

    /** One chat line telling everyone what changed, instead of one per click. */
    private void announceAndSaveChanges() {
        Map<String, String> now = snapshot();
        List<String> changes = new ArrayList<>();
        for (Map.Entry<String, String> entry : now.entrySet()) {
            String before = settingsWhenOpened.get(entry.getKey());
            if (before != null && !before.equals(entry.getValue())) {
                changes.add(entry.getKey() + " " + before + " → " + entry.getValue());
            }
        }
        if (changes.isEmpty()) {
            return;
        }
        Config.save(server);
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("[Craft-A-Lie] " + viewer.getName().getString() + " changed settings: "
                        + String.join(", ", changes)).withStyle(ChatFormatting.GRAY),
                false);
    }

    // ---------- Drawing ----------

    @Override
    protected String state() {
        StringBuilder players = new StringBuilder();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            players.append(p.getUUID()).append(',');
        }
        return tab + "|" + GameManager.getPhase() + "|" + GameManager.getRound() + "|" + players + "|"
                + Hosts.fingerprint() + "|" + canEdit() + "|" + CustomWords.all().size() + "|"
                + CustomKit.itemCount() + "|" + snapshot();
    }

    @Override
    protected void render() {
        drawFrame();
        ItemStack gray = Icon.filler(Items.STAINED_GLASS_PANE.gray());
        ItemStack lime = Icon.filler(Items.STAINED_GLASS_PANE.lime());
        for (int i = 9; i < 18; i++) {
            set(i, (i - 9 == tab.slot ? lime : gray).copy());
        }

        set(SLOT_STATUS, statusIcon());
        set(SLOT_HELP, helpIcon());
        for (Tab t : Tab.values()) {
            set(t.slot, tabIcon(t));
        }
        set(SLOT_RESET, resetIcon());
        set(SLOT_START_STOP, startStopIcon());
        set(SLOT_CLOSE, closeButton());

        if (tab == Tab.HOSTS) {
            renderHosts();
            return;
        }
        String problem = editProblem();
        for (Widget widget : WIDGETS.get(tab)) {
            Icon icon = widget.icon().get();
            if (widget.unused() != null && widget.unused().getAsBoolean()) {
                icon.line("Not used: kit type is Custom", ChatFormatting.DARK_GRAY);
            }
            if (widget.action() != null) {
                icon.blank();
                if (problem == null) {
                    for (String control : widget.controls()) {
                        icon.line(control, ChatFormatting.YELLOW);
                    }
                } else {
                    icon.line("✖ " + problem, ChatFormatting.RED);
                }
            }
            set(widget.slot(), icon.build());
        }
        if (tab == Tab.WORDS) {
            set(SLOT_CUSTOM_WORDS, customWordsIcon());
        }
        if (tab == Tab.GAME) {
            set(SLOT_MEETING_SPOT, meetingSpotIcon());
        }
        if (tab == Tab.KIT) {
            set(SLOT_EDIT_KIT, editKitIcon());
        }
    }

    private ItemStack tabIcon(Tab t) {
        boolean open = t == tab;
        Icon icon = Icon.of(t.icon)
                .name(t.title, open ? ChatFormatting.GREEN : ChatFormatting.WHITE, ChatFormatting.BOLD)
                .glow(open);
        for (String line : t.description) {
            icon.line(line, ChatFormatting.GRAY);
        }
        icon.blank().line(open ? "▶ Showing now" : "Click to open", open ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
        return icon.build();
    }

    private ItemStack statusIcon() {
        Icon icon = Icon.of(Items.CRAFTING_TABLE).name("Craft-A-Lie", ChatFormatting.GOLD, ChatFormatting.BOLD);
        int online = server.getPlayerList().getPlayers().size();
        if (GameManager.isRunning()) {
            icon.line("Game in progress", ChatFormatting.YELLOW)
                    .line("Round " + GameManager.getRound() + " of " + GameSettings.totalRounds
                            + " · " + phaseName(GameManager.getPhase()), ChatFormatting.GRAY);
        } else {
            icon.line("No game running", ChatFormatting.GRAY)
                    .line("Players online: " + online + " (need " + GameSettings.minPlayers + ")",
                            online >= GameSettings.minPlayers ? ChatFormatting.GREEN : ChatFormatting.RED);
        }
        icon.line("Words that can come up: " + WordList.allowedCount(), ChatFormatting.GRAY).blank();
        icon.line(switch (Hosts.roleOf(viewer, server)) {
            case HOST -> "You're the host: click to change things";
            case CO_HOST -> "You're a co-host: click to change things";
            case PLAYER -> "View only: hosts change settings";
        }, ChatFormatting.DARK_GRAY);
        return icon.build();
    }

    static String phaseName(GamePhase phase) {
        return switch (phase) {
            case WAITING -> "Waiting";
            case GATHERING -> "Gathering";
            case MEETING -> "Show & tell";
            case VOTING -> "Voting";
            case GUESSING -> "Imposter's guess";
        };
    }

    static ItemStack helpIcon() {
        return Icon.of(Items.KNOWLEDGE_BOOK).name("How to play", ChatFormatting.AQUA, ChatFormatting.BOLD)
                .line("Everyone gets the secret word, except", ChatFormatting.GRAY)
                .line("the imposter, who only gets a clue.", ChatFormatting.GRAY)
                .blank()
                .line("1. Gather: find an item that fits the word", ChatFormatting.WHITE)
                .line("2. Show & tell: hold it up, explain it", ChatFormatting.WHITE)
                .line("3. Vote: who's faking it?", ChatFormatting.WHITE)
                .line("4. If caught, the imposter gets one", ChatFormatting.WHITE)
                .line("   guess at the word to steal the win", ChatFormatting.WHITE)
                .blank()
                .line("During a game, right-click the", ChatFormatting.DARK_AQUA)
                .line("Craft-A-Lie star in your hotbar to see", ChatFormatting.DARK_AQUA)
                .line("your word, skip ahead and vote.", ChatFormatting.DARK_AQUA)
                .build();
    }

    private ItemStack resetIcon() {
        Icon icon = Icon.of(Items.RECOVERY_COMPASS).name("Reset to defaults", ChatFormatting.GOLD)
                .line("Puts every setting back to how it", ChatFormatting.GRAY)
                .line("was out of the box. Custom words,", ChatFormatting.GRAY)
                .line("your custom kit and hosts are kept.", ChatFormatting.GRAY)
                .blank();
        String problem = editProblem();
        return (problem == null ? icon.line("Shift-click to reset", ChatFormatting.YELLOW)
                : icon.line("✖ " + problem, ChatFormatting.RED)).build();
    }

    private ItemStack startStopIcon() {
        if (GameManager.isRunning()) {
            Icon icon = Icon.of(Items.CONCRETE.red()).name("■ Stop game", ChatFormatting.RED, ChatFormatting.BOLD)
                    .line("Ends the current game for everyone", ChatFormatting.GRAY)
                    .blank();
            return (canEdit() ? icon.line("Shift-click to stop", ChatFormatting.YELLOW)
                    : icon.line("✖ Only hosts can stop the game", ChatFormatting.RED)).build();
        }
        Icon icon = Icon.of(Items.CONCRETE.lime()).name("▶ Start game", ChatFormatting.GREEN, ChatFormatting.BOLD)
                .line("Everyone online gets a role and a kit", ChatFormatting.GRAY)
                .blank();
        String problem = GameManager.startProblem(server);
        if (!canEdit()) {
            icon.line("✖ Only hosts can start the game", ChatFormatting.RED);
        } else if (problem != null) {
            icon.line(problem, ChatFormatting.RED);
        } else {
            icon.line("Click to start", ChatFormatting.YELLOW);
        }
        return icon.build();
    }

    private ItemStack meetingSpotIcon() {
        Icon icon = Icon.of(Items.LODESTONE)
                .name(Component.literal("Meeting spot: ").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(GameSettings.meetingX + ", " + GameSettings.meetingZ)
                                .withStyle(ChatFormatting.AQUA)))
                .line("Where everyone is pulled back to for", ChatFormatting.GRAY)
                .line("show & tell, in a circle (overworld)", ChatFormatting.GRAY)
                .blank();
        String problem = editProblem();
        return (problem == null ? icon.line("Click: set it to where you're standing", ChatFormatting.YELLOW)
                : icon.line("✖ " + problem, ChatFormatting.RED)).build();
    }

    private ItemStack customWordsIcon() {
        int count = CustomWords.all().size();
        Icon icon = Icon.of(Items.WRITABLE_BOOK)
                .name(Component.literal("Custom words: ").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(String.valueOf(count)).withStyle(ChatFormatting.AQUA)))
                .line("Add your own words and hints", ChatFormatting.GRAY);
        if (count > 0 && GameSettings.wordSource == GameSettings.WordSource.BUILT_IN) {
            icon.line("Not used: word source is Built-in", ChatFormatting.DARK_GRAY);
        }
        icon.blank();
        return (canEdit() ? icon.line("Click to view, add or remove", ChatFormatting.YELLOW)
                : icon.line("✖ Only hosts can see these", ChatFormatting.RED)).build();
    }

    private ItemStack editKitIcon() {
        int items = CustomKit.itemCount();
        Icon icon = Icon.of(Items.CHEST)
                .name(Component.literal("Edit custom kit: ").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(items == 0 ? "empty" : items + (items == 1 ? " item" : " items"))
                                .withStyle(ChatFormatting.AQUA)))
                .line("Drag in exactly what everyone", ChatFormatting.GRAY)
                .line("should start with, slot for slot", ChatFormatting.GRAY);
        if (GameSettings.kitMode == GameSettings.KitMode.STANDARD) {
            icon.line("Not used: kit type is Standard", ChatFormatting.DARK_GRAY);
        }
        icon.blank();
        String problem = editProblem();
        return (problem == null ? icon.line("Click to open the kit editor", ChatFormatting.YELLOW)
                : icon.line("✖ " + problem, ChatFormatting.RED)).build();
    }

    // ---------- Hosts tab ----------

    /** Online players for the hosts tab: host first, then co-hosts, then everyone else. */
    private List<ServerPlayer> hostTabPlayers() {
        List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
        players.sort(Comparator.<ServerPlayer>comparingInt(p -> Hosts.roleOf(p, server).ordinal())
                .thenComparing(p -> p.getName().getString().toLowerCase(Locale.ROOT)));
        return players.size() > 27 ? players.subList(0, 27) : players;
    }

    private void renderHosts() {
        boolean viewerIsHost = Hosts.isMainHost(viewer, server);
        List<ServerPlayer> players = hostTabPlayers();
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer player = players.get(i);
            Hosts.Role role = Hosts.roleOf(player, server);
            boolean self = player == viewer;
            ChatFormatting color = switch (role) {
                case HOST -> ChatFormatting.GOLD;
                case CO_HOST -> ChatFormatting.AQUA;
                case PLAYER -> ChatFormatting.WHITE;
            };
            Icon icon = Icon.head(player).name(player.getName().getString() + (self ? " (you)" : ""), color)
                    .glow(role != Hosts.Role.PLAYER)
                    .line(switch (role) {
                        case HOST -> "★ Host";
                        case CO_HOST -> "☆ Co-host";
                        case PLAYER -> "Player";
                    }, color)
                    .blank();
            if (viewerIsHost && !self) {
                icon.line(role == Hosts.Role.CO_HOST ? "Click: remove co-host" : "Click: make co-host",
                        ChatFormatting.YELLOW)
                        .line("Shift-click: hand host over to them", ChatFormatting.YELLOW)
                        .line("(you'd become a regular player)", ChatFormatting.DARK_GRAY);
            } else if (self && role == Hosts.Role.CO_HOST) {
                icon.line("Click: step down as co-host", ChatFormatting.YELLOW);
            } else if (!viewerIsHost) {
                icon.line("Only the host can change hosts", ChatFormatting.DARK_GRAY);
            }
            set(18 + i, icon.build());
        }
    }

    // ---------- What's on each tab ----------

    private static Map<Tab, List<Widget>> buildWidgets() {
        Map<Tab, List<Widget>> map = new EnumMap<>(Tab.class);

        // Game: timers along the top, show & tell order in the middle, the rest below
        map.put(Tab.GAME, List.of(
                seconds(19, Items.COMPASS, "Gather time", "How long everyone has to go out",
                        "and find something", 10, 3600, 15, 60,
                        () -> GameSettings.gatherSeconds, v -> GameSettings.gatherSeconds = v),
                seconds(21, Items.BELL, "Show & tell time", "How long to show items and explain",
                        "them (split evenly when taking turns)", 10, 900, 15, 60,
                        () -> GameSettings.meetingSeconds, v -> GameSettings.meetingSeconds = v),
                seconds(23, Items.WRITABLE_BOOK, "Vote time", "How long everyone has to vote",
                        "for the imposter", 10, 300, 5, 15,
                        () -> GameSettings.voteSeconds, v -> GameSettings.voteSeconds = v),
                seconds(25, Items.NAME_TAG, "Guess time", "How long a caught imposter has",
                        "to guess the word", 10, 120, 5, 15,
                        () -> GameSettings.guessSeconds, v -> GameSettings.guessSeconds = v),
                choice(29, Items.LECTERN, "Show & tell order", "How people take turns showing",
                        "their items",
                        GameSettings.MeetingOrder.values(), () -> GameSettings.meetingOrder,
                        v -> GameSettings.meetingOrder = v,
                        v -> switch (v) {
                            case FREE -> "Free talk";
                            case TURNS -> "Take turns";
                        },
                        v -> switch (v) {
                            case FREE -> "everyone shares whenever";
                            case TURNS -> "one at a time, random order";
                        }),
                toggle(33, Items.NETHER_STAR, "Host star", "Hosts carry the Craft-A-Lie star",
                        "between games to open settings",
                        () -> GameSettings.hostStar, v -> GameSettings.hostStar = v),
                number(37, Items.REPEATER, "Rounds", "Gather + show & tell rounds",
                        "before the vote (same word each time)", 1, 10, 1, 1, String::valueOf, true, false,
                        () -> GameSettings.totalRounds, v -> GameSettings.totalRounds = v),
                number(39, Items.PLAYER_HEAD, "Min players", "The game won't start with",
                        "fewer people online than this", 1, 16, 1, 1, String::valueOf, true, false,
                        () -> GameSettings.minPlayers, v -> GameSettings.minPlayers = v),
                toggle(41, Items.IRON_SWORD, "PvP", "Let players hurt each other while",
                        "gathering (never during meetings or votes)",
                        () -> GameSettings.allowPvp, v -> GameSettings.allowPvp = v),
                toggle(43, Items.NOTE_BLOCK, "Sounds", "Horns, dings and countdown",
                        "beeps during the game",
                        () -> GameSettings.soundsEnabled, v -> GameSettings.soundsEnabled = v)));

        // Words: clue, pool, source and custom words up top; categories; difficulties
        List<Widget> words = new ArrayList<>();
        words.add(choice(19, Items.ENDER_EYE, "Imposter clue", "What the imposter is told",
                "instead of the secret word",
                GameSettings.ImposterClue.values(), () -> GameSettings.imposterClue,
                v -> GameSettings.imposterClue = v,
                v -> switch (v) {
                    case HINT -> "Hint";
                    case CATEGORY -> "Category";
                    case BOTH -> "Both";
                },
                v -> switch (v) {
                    case HINT -> "a one-word nudge, e.g. \"Night\"";
                    case CATEGORY -> "just Item / Block / Mob / Mechanic";
                    case BOTH -> "category and hint (easiest to fake)";
                }));
        words.add(new Widget(21, "Word pool", null, SettingsMenu::wordPoolIcon, List.of(), null, null));
        words.add(choice(23, Items.BOOKSHELF, "Word source", "Where the secret word comes from", null,
                GameSettings.WordSource.values(), () -> GameSettings.wordSource,
                v -> GameSettings.wordSource = v,
                v -> switch (v) {
                    case BUILT_IN -> "Built-in";
                    case CUSTOM -> "Custom";
                    case BOTH -> "Both";
                },
                v -> switch (v) {
                    case BUILT_IN -> "only the words that come with the mod";
                    case CUSTOM -> "only words you've added";
                    case BOTH -> "built-in and your own";
                }));
        int[] categorySlots = { 28, 30, 32, 34 };
        Item[] categoryIcons = { Items.ITEM_FRAME, Items.GRASS_BLOCK, Items.CREEPER_HEAD, Items.REDSTONE };
        String[] categoryExamples = { "Saddle, Compass, Bread…", "Furnace, Cactus, Beacon…",
                "Cow, Enderman, Axolotl…", "Fishing, Trading, Brewing…" };
        for (WordCategory category : WordCategory.values()) {
            int i = category.ordinal();
            words.add(setToggle(categorySlots[i], categoryIcons[i], category.displayName() + " words",
                    "e.g. " + categoryExamples[i],
                    () -> WordList.count(category, null) + " words in this category",
                    GameSettings.enabledCategories, category));
        }
        int[] difficultySlots = { 38, 40, 42 };
        Item[] difficultyIcons = { Items.DYE.lime(), Items.DYE.yellow(), Items.DYE.red() };
        String[] difficultyMeaning = { "Common things you'll find near spawn",
                "Needs a trip: a biome, a cave, a village", "Rare, far away, or needs real know-how" };
        for (Difficulty difficulty : Difficulty.values()) {
            int i = difficulty.ordinal();
            words.add(setToggle(difficultySlots[i], difficultyIcons[i], title(difficulty.name()) + " words",
                    difficultyMeaning[i],
                    () -> WordList.count(null, difficulty) + " words at this level",
                    GameSettings.enabledDifficulties, difficulty));
        }
        map.put(Tab.WORDS, words);

        // Kit: tools on top; kit type, upgrades and the editor in the middle; the rest below
        map.put(Tab.KIT, List.of(
                standardOnly(choice(19, Items.DIAMOND_PICKAXE, "Pickaxe", "Which diamond pickaxe(s)",
                        "everyone gets",
                        GameSettings.PickaxeMode.values(), () -> GameSettings.pickaxeMode,
                        v -> GameSettings.pickaxeMode = v,
                        v -> switch (v) {
                            case SILK_TOUCH -> "Silk Touch";
                            case REGULAR -> "Regular";
                            case BOTH -> "Both";
                        },
                        v -> switch (v) {
                            case SILK_TOUCH -> "pick up glass, ice, ores as blocks";
                            case REGULAR -> "normal drops";
                            case BOTH -> "one of each";
                        })),
                standardOnly(toggle(21, Items.DIAMOND_AXE, "Axe", "A diamond axe", null,
                        () -> GameSettings.giveAxe, v -> GameSettings.giveAxe = v)),
                standardOnly(toggle(23, Items.DIAMOND_SHOVEL, "Shovel", "A diamond shovel", null,
                        () -> GameSettings.giveShovel, v -> GameSettings.giveShovel = v)),
                standardOnly(toggle(25, Items.DIAMOND_SWORD, "Sword", "A diamond sword", null,
                        () -> GameSettings.giveSword, v -> GameSettings.giveSword = v)),
                choice(28, Items.ARMOR_STAND, "Kit type", "Use the standard kit settings,",
                        "or your own kit from the editor",
                        GameSettings.KitMode.values(), () -> GameSettings.kitMode,
                        v -> GameSettings.kitMode = v,
                        v -> switch (v) {
                            case STANDARD -> "Standard";
                            case CUSTOM -> "Custom";
                        },
                        v -> switch (v) {
                            case STANDARD -> "built from the settings on this tab";
                            case CUSTOM -> "exactly what's in the kit editor";
                        }),
                standardOnly(number(30, Items.ENCHANTED_BOOK, "Efficiency", "Efficiency level on the pickaxe,",
                        "axe and shovel (0 = none)", 0, 5, 1, 1, v -> v == 0 ? "none" : roman(v), true, false,
                        () -> GameSettings.efficiencyLevel, v -> GameSettings.efficiencyLevel = v)),
                standardOnly(toggle(32, Items.ANVIL, "Unbreakable tools", "Kit tools, sword and elytra",
                        "never wear out",
                        () -> GameSettings.unbreakableTools, v -> GameSettings.unbreakableTools = v)),
                standardOnly(toggle(37, Items.ELYTRA, "Elytra", "Worn on everyone's back", "at the start",
                        () -> GameSettings.giveElytra, v -> GameSettings.giveElytra = v)),
                standardOnly(number(38, Items.FIREWORK_ROCKET, "Rockets", "Firework rockets for the elytra", null,
                        0, 64, 1, 8, v -> v == 0 ? "none" : String.valueOf(v), true, false,
                        () -> GameSettings.rocketCount, v -> GameSettings.rocketCount = v)),
                toggle(39, Items.FIREWORK_STAR, "Refill rockets", "Top rockets back up at the",
                        "start of every round",
                        () -> GameSettings.refreshRocketsEachRound, v -> GameSettings.refreshRocketsEachRound = v),
                standardOnly(number(41, Items.COOKED_BEEF, "Steak", "Cooked beef in the last", "hotbar slot",
                        0, 64, 1, 16, v -> v == 0 ? "none" : String.valueOf(v), true, false,
                        () -> GameSettings.foodCount, v -> GameSettings.foodCount = v)),
                toggle(42, Items.LAVA_BUCKET, "Clear inventories", "Empty everyone's inventory",
                        "when the game starts",
                        () -> GameSettings.clearInventoryOnGameStart, v -> GameSettings.clearInventoryOnGameStart = v),
                toggle(43, Items.TOTEM_OF_UNDYING, "Keep kit on death", "Kit items come back after",
                        "you respawn instead of dropping",
                        () -> GameSettings.keepKitOnDeath, v -> GameSettings.keepKitOnDeath = v)));

        map.put(Tab.HOSTS, List.of());
        return map;
    }

    /** Every setting's current value, for the "changed settings" summary. */
    private static Map<String, String> snapshot() {
        Map<String, String> values = new LinkedHashMap<>();
        for (List<Widget> widgets : WIDGETS.values()) {
            for (Widget widget : widgets) {
                if (widget.value() != null) {
                    values.put(widget.label(), widget.value().get());
                }
            }
        }
        values.put("Meeting spot", GameSettings.meetingX + ", " + GameSettings.meetingZ);
        return values;
    }

    // ---------- Widget builders ----------

    private static Widget standardOnly(Widget w) {
        return new Widget(w.slot(), w.label(), w.value(), w.icon(), w.controls(), w.action(), CUSTOM_KIT);
    }

    private static Widget toggle(int slot, Item item, String label, String line1, String line2,
            BooleanSupplier get, Consumer<Boolean> set) {
        return new Widget(slot, label, () -> get.getAsBoolean() ? "on" : "off",
                () -> {
                    boolean on = get.getAsBoolean();
                    Icon icon = Icon.of(item).name(label, on ? ChatFormatting.GREEN : ChatFormatting.RED).glow(on);
                    describe(icon, line1, line2);
                    return icon.blank().line(on ? "● On" : "○ Off", on ? ChatFormatting.GREEN : ChatFormatting.RED);
                },
                List.of("Click to switch on/off"),
                click -> set.accept(!get.getAsBoolean()), null);
    }

    /** A toggle for one entry of an on/off set (word categories and difficulties). */
    private static <E extends Enum<E>> Widget setToggle(int slot, Item item, String label, String description,
            Supplier<String> extra, Set<E> set, E value) {
        return new Widget(slot, label, () -> set.contains(value) ? "on" : "off",
                () -> {
                    boolean on = set.contains(value);
                    Icon icon = Icon.of(item).name(label, on ? ChatFormatting.GREEN : ChatFormatting.RED).glow(on);
                    icon.line(description, ChatFormatting.GRAY).line(extra.get(), ChatFormatting.DARK_GRAY);
                    return icon.blank().line(on ? "● On" : "○ Off", on ? ChatFormatting.GREEN : ChatFormatting.RED);
                },
                List.of("Click to switch on/off"),
                click -> {
                    if (!set.remove(value)) {
                        set.add(value);
                    }
                }, null);
    }

    private static Widget number(int slot, Item item, String label, String line1, String line2,
            int min, int max, int step, int bigStep, IntFunction<String> format, boolean showCount,
            boolean timeUnits, IntSupplier get, IntConsumer set) {
        String unit = timeUnits ? "s" : "";
        List<String> controls = new ArrayList<>();
        controls.add("Left-click: +" + step + unit + "   Right-click: −" + step + unit);
        if (bigStep != step) {
            controls.add("Shift-click: ±" + bigStep + unit);
        }
        return new Widget(slot, label, () -> format.apply(get.getAsInt()),
                () -> {
                    int value = get.getAsInt();
                    Icon icon = Icon.of(item).name(Component.literal(label + ": ").withStyle(ChatFormatting.WHITE)
                            .append(Component.literal(format.apply(value)).withStyle(ChatFormatting.AQUA)));
                    if (showCount) {
                        icon.count(value);
                    }
                    describe(icon, line1, line2);
                    String from = timeUnits ? format.apply(min) : String.valueOf(min);
                    String to = timeUnits ? format.apply(max) : String.valueOf(max);
                    return icon.line("Range: " + from + " to " + to, ChatFormatting.DARK_GRAY);
                },
                List.copyOf(controls),
                click -> {
                    int delta = click.shift() ? bigStep : step;
                    int next = get.getAsInt() + (click.right() ? -delta : delta);
                    set.accept(Math.max(min, Math.min(max, next)));
                }, null);
    }

    private static Widget seconds(int slot, Item item, String label, String line1, String line2,
            int min, int max, int step, int bigStep, IntSupplier get, IntConsumer set) {
        return number(slot, item, label, line1, line2, min, max, step, bigStep, ButtonMenu::formatTime,
                false, true, get, set);
    }

    private static <E extends Enum<E>> Widget choice(int slot, Item item, String label, String line1, String line2,
            E[] values, Supplier<E> get, Consumer<E> set, Function<E, String> name, Function<E, String> explain) {
        return new Widget(slot, label, () -> name.apply(get.get()),
                () -> {
                    E current = get.get();
                    Icon icon = Icon.of(item).name(Component.literal(label + ": ").withStyle(ChatFormatting.WHITE)
                            .append(Component.literal(name.apply(current)).withStyle(ChatFormatting.AQUA)));
                    describe(icon, line1, line2);
                    icon.blank();
                    for (E value : values) {
                        boolean selected = value == current;
                        MutableComponent line = Icon.text(selected ? "▶ " : "   ",
                                selected ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
                                .append(Icon.text(name.apply(value),
                                        selected ? ChatFormatting.GREEN : ChatFormatting.GRAY))
                                .append(Icon.text(" · " + explain.apply(value), ChatFormatting.DARK_GRAY));
                        icon.line(line);
                    }
                    return icon;
                },
                List.of("Left-click: next   Right-click: back"),
                click -> {
                    int n = values.length;
                    int index = get.get().ordinal() + (click.right() ? n - 1 : 1);
                    set.accept(values[index % n]);
                }, null);
    }

    private static Icon wordPoolIcon() {
        int allowed = WordList.allowedCount();
        Icon icon = Icon.of(Items.CHISELED_BOOKSHELF)
                .name(Component.literal("Word pool: ").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(allowed + " words").withStyle(
                                allowed == 0 ? ChatFormatting.RED : ChatFormatting.AQUA)))
                .line("Words that can be picked with", ChatFormatting.GRAY)
                .line("the source, categories and levels", ChatFormatting.GRAY)
                .blank();
        ChatFormatting[] colors = { ChatFormatting.GREEN, ChatFormatting.YELLOW, ChatFormatting.RED };
        for (Difficulty difficulty : Difficulty.values()) {
            boolean on = GameSettings.enabledDifficulties.contains(difficulty);
            int count = 0;
            for (WordCategory category : GameSettings.enabledCategories) {
                count += WordList.count(category, difficulty);
            }
            icon.line(Icon.text(title(difficulty.name()) + ": ", on ? colors[difficulty.ordinal()] : ChatFormatting.DARK_GRAY)
                    .append(Icon.text(on ? String.valueOf(count) : "off", on ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)));
        }
        if (allowed == 0) {
            icon.blank().line("Nothing matches, so any word", ChatFormatting.RED)
                    .line("from the source can come up!", ChatFormatting.RED);
        }
        return icon;
    }

    // ---------- Text helpers ----------

    private static void describe(Icon icon, String line1, String line2) {
        if (line1 != null) {
            icon.line(line1, ChatFormatting.GRAY);
        }
        if (line2 != null) {
            icon.line(line2, ChatFormatting.GRAY);
        }
    }

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(n);
        };
    }

    static String title(String upper) {
        return upper.charAt(0) + upper.substring(1).toLowerCase(Locale.ROOT);
    }
}
