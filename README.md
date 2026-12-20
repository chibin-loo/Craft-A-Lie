# Craft-A-Lie

A social deduction minigame for Minecraft. Everyone gets a secret word except the **imposter**, who only gets a vague clue. Go out, find an item that fits the word, bring it back and explain yourself. Then vote on who was faking it.

> Fabric mod for Minecraft **26.3**. Everything runs on the host's side, so friends joining your world shouldn't need to install it.

## How a game goes

1. **Start.** Everyone online gets a role. Crew members see the secret word (say, *Spider*); the imposter sees only a hint (*Night*). Everyone gets the same kit (diamond tools, an elytra, rockets and steak, or the host's own custom kit) plus a **Craft-A-Lie star** in their hotbar.
2. **Gather.** A timer starts and everyone heads off to find something related to the word. The imposter has to guess what might fit and blend in. A bell rings at one minute and 30 seconds left.
3. **Show & tell.** When time's up, everyone is pulled back to a circle around the meeting spot (0, 0 unless the host sets it). Hold up your item and explain how it relates. Depending on the setting, everyone talks freely, or people **take turns** in a random order with the time split evenly. When everyone clicks **Ready to move on**, show & tell ends early.
4. **More rounds.** By default there are two rounds with the same word, so the imposter gets another chance to adjust and the crew gets more evidence.
5. **Vote.** Click a player's head in the star menu, click a name in chat, or use `/craftalie vote <player>`. A tie gets one revote.
6. **Last chance.** If the crew catches the imposter, the imposter gets one guess at the word. Guess right and they steal the win.

The crew wins by catching the imposter **and** surviving the guess. The imposter wins by escaping the vote or guessing the word.

## Installing

You need:

- Minecraft **26.3** with [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer
- [Fabric API](https://modrinth.com/mod/fabric-api) for 26.3
- Java 25 (the Minecraft launcher already includes this)

Download `craft-a-lie-<version>.jar` from the [Releases page](https://github.com/chibin-loo/Craft-A-Lie/releases), put it and Fabric API into your `mods` folder, and launch the game.

**Who needs it?** Only the person hosting: the singleplayer world you open to friends (for example with Essential), or the server. The mod adds no new blocks or items, and the settings menu is built from a normal chest screen, so everyone else can join with their usual client.

## Setting up a game

As the host, run:

```
/craftalie menu
```

This opens the settings menu, which has four tabs:

| Tab | What's in it |
| --- | --- |
| **Game** | Gather, show & tell, vote and guess timers; show & tell order (free talk or take turns); meeting spot (click to set it where you're standing); host star; number of rounds; minimum players; PvP; sounds |
| **Words** | What the imposter is told (hint, category or both); word source (built-in, your own, or both); your custom words; which categories and difficulties can come up; a live count of the word pool |
| **Kit** | Kit type (standard or custom); the custom kit editor; the standard kit's tools, Efficiency, unbreakable tools, elytra, rockets and steak; clearing inventories; keeping the kit on death |
| **Hosts** | Everyone online. The host can make people co-hosts or hand hosting over |

**Controls:** click a toggle to switch it on or off. On numbers, left-click goes up and right-click goes down, and shift-click moves in bigger steps. Shift-click **Reset to defaults** to undo every setting (your custom words, custom kit and hosts are kept).

When you're ready, click **Start game** at the bottom. Settings lock while a game is running.

Anyone who isn't a host gets a read-only view, so they can check the rules before you start. When a host closes the menu, everyone sees one chat line summing up what changed.

Everything is saved to `config/craftalie.json`: settings, custom words, the custom kit and the host list all survive restarts.

## During a game: the Craft-A-Lie star

Everyone gets a nether star called **Craft-A-Lie** in their hotbar. Right-click it to open the game menu:

- **Your word**: your secret word, or the imposter's clue. Click to show it on screen again.
- **Ready to move on**: during show & tell, shows how many people are ready. When everyone is, it ends early.
- **I'm done presenting**: when it's your turn, passes to the next person.
- **Vote**: during the vote, click a player's head. You can change your vote until time's up.
- **Make your guess**: for a caught imposter. Puts `/craftalie guess` in your chat box.
- **Host controls** (hosts only): skip someone's turn; skip to show & tell, end show & tell or end the vote early; stop the game; open settings.

If you drop the star or lose it when you die, it comes back within a second. It's removed when the game ends.

Between games, hosts and co-hosts keep a star of their own, and right-clicking it opens the settings menu. Turn off **Host star** on the Game tab if you'd rather not carry it.

### Joining and leaving mid-game

- Anyone who joins while a game is running spectates until it ends, then goes back to the game mode they had.
- A player who drops out can rejoin and carry on with the same word.
- If the imposter leaves, the crew wins.
- When taking turns, someone who leaves is skipped, and the vote doesn't wait for people who have gone.

## Custom words

On the **Words** tab, click **Custom words** to see your own list (it's hidden from non-hosts so it doesn't spoil the game). Click a word to change its difficulty, or shift-click to delete it.

Chest menus can't take typing, so words are added in chat. Click **Add a word** and the command is filled in for you:

```
/craftalie word add <item|block|mob|mechanic> <easy|medium|hard> Word | Hint
/craftalie word add mob hard Creaking | Pale garden
/craftalie word add item medium Golden Carrot | Healing | gold carrot, carrots
```

The part after a second `|` lists other spellings to accept when the imposter guesses. A word is refused if it's already in the list, or if the hint is part of the word (or the word is part of the hint), since that would give it away.

Set **Word source** to *Custom* to play only your words, or *Both* to mix them in.

## Custom kits

On the **Kit** tab, click **Edit custom kit** (or run `/craftalie kit`). The editor looks like your inventory:

- The top three rows are your main inventory.
- The fourth row is your hotbar.
- The five slots below that are helmet, chestplate, leggings, boots and off-hand.

Drag items in, or click **Copy my inventory** to start from what you're carrying. In creative, middle-click items to copy them in. The kit saves when you close the editor, and the kit type switches to *Custom*.

Everyone then gets exactly that kit, slot for slot, with armor worn. Rockets in the kit are topped back up each round if **Refill rockets** is on, and **Keep kit on death** works the same as with the standard kit.

## Hosts and co-hosts

- The **host** starts out as the world owner (singleplayer or Essential) or a server operator.
- The host can make anyone a **co-host**. Co-hosts can do everything the host can (change settings, start, stop and skip) except manage who the hosts are.
- The host can **hand hosting over** to someone else and become a regular player.

Use the **Hosts** tab (click a head to make or remove a co-host, shift-click to hand over hosting) or these commands:

```
/craftalie host                     see who's hosting
/craftalie host add <player>        make a co-host
/craftalie host remove <player>     remove a co-host (co-hosts can remove themselves)
/craftalie host transfer <player>   hand hosting over
/craftalie host claim               world owner / operators: take hosting back
```

The world owner and operators can always claim hosting back, so nobody gets locked out.

## Commands

| Command | Who | What it does |
| --- | --- | --- |
| `/craftalie menu` | Everyone | Opens the settings menu (read-only unless you're a host) |
| `/craftalie role` | Everyone | Shows your word or clue again |
| `/craftalie ready` | Everyone | Ready to move on from show & tell (again to take it back) |
| `/craftalie done` | Presenter | Ends your turn in turn-based show & tell |
| `/craftalie vote <player>` | Everyone | Votes during the voting phase |
| `/craftalie guess <word>` | Imposter | Your one guess after being caught |
| `/craftalie status` | Everyone | Current phase and round |
| `/craftalie settings` | Everyone | Lists every setting in chat |
| `/craftalie host` | Everyone | Shows who's hosting (see above for the rest) |
| `/craftalie start` / `stop` | Hosts | Starts or stops a game |
| `/craftalie skip` | Hosts | Skips the current turn in turn-based show & tell; otherwise skips ahead (gathering → show & tell, ends show & tell, or ends the vote) |
| `/craftalie skip phase` | Hosts | Ends the whole current part, even when taking turns |
| `/craftalie set <setting> <value>` | Hosts | Changes a setting without the menu |
| `/craftalie words` | Hosts | Opens the custom words list |
| `/craftalie word add` / `remove <word>` / `list` | Hosts | Manages custom words from chat |
| `/craftalie kit` | Hosts | Opens the custom kit editor |

"Hosts" means the host and any co-hosts.

## Settings reference

Everything in the menu can also be changed with `/craftalie set`.

| Setting | `/craftalie set …` | Default | Range |
| --- | --- | --- | --- |
| Gather time (seconds) | `gather` | 300 | 10 to 3600 |
| Show & tell time (seconds) | `meeting` | 180 | 10 to 900 |
| Show & tell order | `order` | free | free / turns |
| Vote time (seconds) | `vote` | 45 | 10 to 300 |
| Guess time (seconds) | `guess` | 30 | 10 to 120 |
| Rounds | `rounds` | 2 | 1 to 10 |
| Min players | `minplayers` | 3 | 1 to 16 |
| PvP while gathering | `pvp` | false | true / false |
| Sounds | `sounds` | true | true / false |
| Host star between games | `hoststar` | true | true / false |
| Meeting spot | `spot` (where you stand) or `spot <x> <z>` | 0, 0 | overworld; not changed by reset |
| Imposter clue | `clue` | hint | hint / category / both |
| Word source | `words` | both | built_in / custom / both |
| Word categories | `category <item\|block\|mob\|mechanic> <true\|false>` | all on | |
| Word difficulties | `difficulty <easy\|medium\|hard> <true\|false>` | all on | |
| Kit type | `kit` | standard | standard / custom |
| Pickaxe | `pickaxe` | both | silk_touch / regular / both |
| Axe, shovel, sword | `axe`, `shovel`, `sword` | true | true / false |
| Efficiency level | `efficiency` | 3 | 0 to 5 |
| Unbreakable tools | `unbreakable` | true | true / false |
| Elytra | `elytra` | true | true / false |
| Rockets | `rockets` | 2 | 0 to 64 |
| Refill rockets each round | `refreshrockets` | true | true / false |
| Steak | `food` | 64 | 0 to 64 |
| Clear inventories at start | `clearinventory` | true | true / false |
| Keep kit on death | `keepkit` | true | true / false |

## The words

There are 145 built-in words across four categories (plus any you add yourself):

| | Easy | Medium | Hard | Total |
| --- | --- | --- | --- | --- |
| Item | 16 | 14 | 11 | 41 |
| Block | 14 | 12 | 9 | 35 |
| Mob | 13 | 17 | 17 | 47 |
| Mechanic | 8 | 10 | 4 | 22 |

**Difficulty** is about how hard it is for the crew to find something that fits during one gather round:

- **Easy:** everyone knows it, and something related is a few minutes from almost any spawn (Bread, Cow, Torch, Fishing).
- **Medium:** most players know it, but you'll need a particular biome, a cave, a village or a short craft (Compass, Bee, Bell, Enchanting).
- **Hard:** rare, deep, far away or in another dimension, or it takes real Minecraft knowledge to connect an item to it (Warden, Beacon, Trident, Bartering).

For mob words you bring something linked to the mob, like leather for Cow or string for Spider.

**Hints** are themes, not descriptions. A hint is never one of the words and never part of the word it belongs to, and most hints are shared by several words. *Night*, for example, could mean Bed, Zombie, Skeleton, Spider or Sleeping. That way the imposter has room to bluff, and a caught imposter can't just read the answer off the hint.

When the imposter guesses, case, spaces, punctuation and plurals don't matter (`Bows!` counts for Bow), and common alternatives are accepted (`gapple` for Golden Apple, `dog` for Wolf, `xp` for Experience).

The full list is in [`WordList.java`](src/main/java/com/artlu/craftalie/game/WordList.java).

## Tips for a good game

- **3 to 8 players** works best. With fewer than 3, voting doesn't mean much.
- For new groups, start with **Easy and Medium** words only and set the imposter clue to **Both**.
- For experienced groups, turn on **Hard** words and set the clue to **Category** only.
- Set the meeting spot somewhere central with varied terrain around it: stand there and click **Meeting spot** on the Game tab.

## Building from source

```
git clone https://github.com/chibin-loo/Craft-A-Lie.git
cd Craft-A-Lie
./gradlew build
```

The mod jar ends up in `build/libs/`. Use the one without `-sources` in its name. On Windows, use `gradlew.bat build`.

To try it in a development copy of Minecraft, run `./gradlew runClient`.

### Tests

```
./gradlew test          # unit tests: voting, word matching, custom words, the word list
./gradlew runGameTest   # in-game tests: whole games played by fake players on a test server
```

The in-game tests (in `src/gametest`) start a headless server and play complete games with fake players. They cover every way a game can end, multiple rounds, ties and revotes, taking turns, people joining and leaving, damage and keeping the kit on death, hosts, the chest menus and the config file. `./gradlew build` runs both sets of tests before building the jar.

## License

MIT: anyone can use, change and share this mod, as long as the copyright notice stays with it. See [LICENSE](LICENSE).
