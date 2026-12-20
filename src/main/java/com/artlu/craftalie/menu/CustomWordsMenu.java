package com.artlu.craftalie.menu;

import java.util.List;

import com.artlu.craftalie.game.Config;
import com.artlu.craftalie.game.CustomWords;
import com.artlu.craftalie.game.Difficulty;
import com.artlu.craftalie.game.GameManager;
import com.artlu.craftalie.game.GameSettings;
import com.artlu.craftalie.game.Hosts;
import com.artlu.craftalie.game.Sounds;
import com.artlu.craftalie.game.WordEntry;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The host's own words, 45 to a page. Words are typed in chat (chest menus
 * can't take typing), so "Add a word" drops the command into the chat box.
 */
public final class CustomWordsMenu extends ButtonMenu {
    private static final int PER_PAGE = 45;
    private static final int SLOT_BACK = 45;
    private static final int SLOT_PREV = 47;
    private static final int SLOT_ADD = 49;
    private static final int SLOT_NEXT = 51;
    private static final int SLOT_CLOSE = 53;

    private int page;

    public static void open(ServerPlayer player, MinecraftServer server, int page) {
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, p) -> new CustomWordsMenu(containerId, inventory, player, server, page),
                Component.literal("Custom Words")));
    }

    private CustomWordsMenu(int containerId, Inventory inventory, ServerPlayer viewer, MinecraftServer server,
            int page) {
        super(containerId, inventory, new SimpleContainer(SIZE), viewer, server);
        this.page = page;
        redraw();
    }

    private int pageCount() {
        return Math.max(1, (CustomWords.all().size() + PER_PAGE - 1) / PER_PAGE);
    }

    /** Sends the "type it in chat" prompt. Shared with /craftalie words add. */
    public static void sendAddPrompt(ServerPlayer player) {
        MutableComponent line = Component.literal("[Craft-A-Lie] ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("[Add a word]").withStyle(style -> style
                        .withColor(ChatFormatting.GREEN).withUnderlined(true)
                        .withClickEvent(new ClickEvent.SuggestCommand("/craftalie word add "))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal(
                                "Fills in the command for you")))))
                .append(Component.literal("  then type: category difficulty word | hint").withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(line);
        player.sendSystemMessage(Component.literal("   e.g. /craftalie word add mob hard Iron Golem | Village")
                .withStyle(ChatFormatting.DARK_GRAY));
        player.sendSystemMessage(Component.literal("   Extra spellings to accept: … | hint | golem, iron golems")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---------- Clicks ----------

    @Override
    protected void onButton(int slot, Click click) {
        if (slot == SLOT_CLOSE) {
            Sounds.uiClick(viewer);
            requestClose();
            return;
        }
        if (slot == SLOT_BACK) {
            Sounds.uiTab(viewer);
            switchTo(() -> SettingsMenu.open(viewer, server, SettingsMenu.Tab.WORDS));
            return;
        }
        if (!Hosts.canRun(viewer, server)) {
            deny("Only hosts can change custom words");
            return;
        }
        if (slot == SLOT_PREV && page > 0) {
            page--;
            Sounds.uiTab(viewer);
            redraw();
            return;
        }
        if (slot == SLOT_NEXT && page < pageCount() - 1) {
            page++;
            Sounds.uiTab(viewer);
            redraw();
            return;
        }
        if (slot == SLOT_ADD) {
            Sounds.uiClick(viewer);
            requestClose();
            sendAddPrompt(viewer);
            return;
        }
        int index = page * PER_PAGE + slot;
        List<WordEntry> words = CustomWords.all();
        if (slot >= PER_PAGE || index >= words.size()) {
            return;
        }
        if (GameManager.isRunning()) {
            deny("Custom words are locked while a game is running");
            return;
        }
        WordEntry entry = words.get(index);
        if (click.shift()) {
            CustomWords.remove(entry.word());
            tell("Removed \"" + entry.word() + "\"", ChatFormatting.YELLOW);
        } else {
            Difficulty[] all = Difficulty.values();
            Difficulty next = all[(entry.difficulty().ordinal() + (click.right() ? all.length - 1 : 1)) % all.length];
            CustomWords.replace(entry, new WordEntry(entry.word(), entry.hint(), entry.category(), next,
                    entry.aliases()));
        }
        Config.save(server);
        Sounds.uiClick(viewer);
        page = Math.min(page, pageCount() - 1);
        redraw();
    }

    // ---------- Drawing ----------

    @Override
    protected String state() {
        return page + "|" + CustomWords.all() + "|" + GameManager.isRunning() + "|" + Hosts.canRun(viewer, server)
                + "|" + GameSettings.wordSource;
    }

    @Override
    protected void render() {
        for (int i = 0; i < SIZE; i++) {
            set(i, i >= 45 ? Icon.filler(Items.STAINED_GLASS_PANE.black()) : net.minecraft.world.item.ItemStack.EMPTY);
        }
        List<WordEntry> words = CustomWords.all();
        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index >= words.size()) {
                break;
            }
            set(i, wordIcon(words.get(index)));
        }

        set(SLOT_BACK, Icon.of(Items.ARROW).name("Back to settings", ChatFormatting.WHITE).build());
        if (page > 0) {
            set(SLOT_PREV, Icon.of(Items.PAPER).name("◀ Previous page", ChatFormatting.WHITE).build());
        }
        if (page < pageCount() - 1) {
            set(SLOT_NEXT, Icon.of(Items.PAPER).name("Next page ▶", ChatFormatting.WHITE).build());
        }
        Icon add = Icon.of(Items.WRITABLE_BOOK).name("+ Add a word", ChatFormatting.GREEN, ChatFormatting.BOLD)
                .line(words.size() + " custom word" + (words.size() == 1 ? "" : "s")
                        + (pageCount() > 1 ? " · page " + (page + 1) + " of " + pageCount() : ""), ChatFormatting.AQUA)
                .line("Type the word and its hint in chat", ChatFormatting.GRAY);
        if (GameSettings.wordSource == GameSettings.WordSource.BUILT_IN) {
            add.blank().line("Word source is Built-in, so these", ChatFormatting.RED)
                    .line("won't come up. Change it on the", ChatFormatting.RED)
                    .line("Words tab to Custom or Both.", ChatFormatting.RED);
        }
        set(SLOT_ADD, add.blank().line("Click to add one", ChatFormatting.YELLOW).build());
        set(SLOT_CLOSE, closeButton());
    }

    private static net.minecraft.world.item.ItemStack wordIcon(WordEntry entry) {
        Item item = switch (entry.category()) {
            case ITEM -> Items.ITEM_FRAME;
            case BLOCK -> Items.GRASS_BLOCK;
            case MOB -> Items.CREEPER_HEAD;
            case MECHANIC -> Items.REDSTONE;
        };
        ChatFormatting color = switch (entry.difficulty()) {
            case EASY -> ChatFormatting.GREEN;
            case MEDIUM -> ChatFormatting.YELLOW;
            case HARD -> ChatFormatting.RED;
        };
        Icon icon = Icon.of(item).name(entry.word(), color, ChatFormatting.BOLD)
                .line(Icon.text("Hint: ", ChatFormatting.GRAY).append(Icon.text(entry.hint(), ChatFormatting.WHITE)))
                .line(Icon.text(entry.category().displayName() + " · ", ChatFormatting.GRAY)
                        .append(Icon.text(SettingsMenu.title(entry.difficulty().name()), color)));
        if (!entry.aliases().isEmpty()) {
            icon.line("Also accepts: " + String.join(", ", entry.aliases()), ChatFormatting.DARK_GRAY);
        }
        return icon.blank()
                .line("Click: change difficulty", ChatFormatting.YELLOW)
                .line("Shift-click: delete", ChatFormatting.YELLOW)
                .build();
    }
}
