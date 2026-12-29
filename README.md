# Final Tinted Touch

FTT helps you fully max out the enchantments on your gear. It is even compatible with mods that add new or modify existing enchantments!

To start, hover over an item and press X to open up a menu to that lets you choose which enchantments should be present in your maxed out items.
The menu features the list of all enchantments in the game, with the bars indicating incompatible paths. (ex. Sharpness | Bane of Arthropods | Smite; Loyalty, Channeling | Riptide)
It will let you choose certain profiles to save and configure.
If you have default profiles on, what is regarded as the best build will be automatically configured - note that this does not consider modded enchants.

Hovering over an item that is configured will list in orange the enchantments that need to be applied to the item to max it out. You can choose which items to show this menu on, including modded ones.

# Particularities

To open the maxing menu, you can press X while:
- Holding an Item in your Hand
- Handling an Item in a GUI
- Holding an Item in a GUI

Autofusing is a special mechanism to make the UI of the Enchantment Modification Menu a lot better by fusing options together across different paths.
Toggle UI is a different implementation of the selecting of Enchantments during the Enchantment Modification Menu.

You can press Y to open a menu of current tasks that are assigned. You can click the circle next to a task to see the graph of which order it should combine in, or you can also see it inlay. You can also assign a button to open the enchantmax graph of something naturally.

# Config

This mod is compatible with ModMenu.
The complete list of Config material is listed in `src/main/net/nosam08/enchantmaxxing/config/EnchantifyConfig.java`.
It's formatted in `json5` if you want to edit the file in config directly.

Everything this mod remembers lives under `config`, in plain readable files you can open, back up, or hand to a friend:

- `config/enchantify.json5` is the config itself; every option from `EnchantifyConfig.java`.
- `config/ftt/profiles/{profile_name}.json` is one file per green Profile you make. The name you type becomes the file name.
- `config/ftt/sp/<world>/profiles.json` and `config/ftt/mp/<server>/profiles.json` hold the live maxxing jobs you have started, kept per world and per server so a singleplayer save and a multiplayer server never step on each other.
- The White **Default** Profiles ride along inside the mod at `assets/enchantmaxxing/defaults.json`.

# Version Nomenclature

The nomenclature follows (MAJOR).(MINOR).(MINISCULE)

In a standardized UPDATE model to be specified with CHANGELOG, it is presented as the following:

| Type      | Repo Pattern | Description                    |
| --------- | ------------ | ------------------------------ |
| Major     | Milestone    | Large Update                   |
| Minor     | Issue        | New Feature                    |
| Miniscule | Commit       | Bug Fix, Dependency Bump, etc. |

Releases typically follow the (MILESTONE).(ISSUE).(COMMIT) pattern. Version 1.0.0 is essentially an MVP.

---

# The Slop Line

Everything below this line is written by AI, not the maintainer. That is the point of the line: it lets you tell at a glance which words are the maintainer's and which are not.

# Enchantment Tooltips

Hover an enchantment in the maxing menu to see what it does. The Tooltips page of the config picks what the tooltip shows (the name, a short description, the max level and the enchantment's icon) or turns tooltips off. Turn everything but the icon off to see just the picture. The Icon Buttons option in the Labs page draws each enchantment as its icon instead of its name, and the name moves into the tooltip. Modded enchantments without an icon keep their names.

Descriptions use the `enchantment.<namespace>.<path>.desc` lang keys, the same ones the Enchantment Descriptions mod uses, so modded enchantments that ship those keys get a description too. A resource pack can reword any of them.

# Afterfuse

Modded enchantments can conflict in long chains, and the X menu then repeats the same enchantment in column after column. Turn on **Do Afterfuse in Menu** in the config to fold those repeats together.

- Everything inside one gray well is linked by conflicts. Whatever sits below the wells conflicts with nothing.
- Each column is a set that works together, and a wide button belongs to every column it covers. Side by side means pick one; stacked means they go together.
- When listing every combination would repeat enchantments, the ones that clash with all the same things share one row as small columns instead, above or below the ones they go with.
- Some chains cannot be folded completely. An enchantment that still has to appear twice gets a purple outline, and its copies act as one button: open, pick or drop one and the rest follow.
- Dimmed enchantments clash with something you picked. Click one to swap it in; its tooltip lists what you would lose.

Scroll from anywhere on the screen. Swipe sideways, hold Shift, or drag the bar under a well to move a wide group.

That is the Classic menu, and Diamond lays them out the same way. The other two [Menu Styles](#enchantmaxxing-menu) split a big tangle into choices instead, sets where everything excludes everything else, so five enchantment mods at once stay readable:

- **DRG** gives each choice its own tile. The enchantments left over share a tile too, joined by gray lines because they all go together.
- **Star Chart** puts each choice under its own bracket. A tangle that doesn't fit one page gets pages of its own.
- Two choices can still clash here and there. Point at an enchantment and the picks it would replace turn red, wherever they are.
- Dragging round the star chart swaps within a choice, but passes over anything that would undo a pick from another one. Click to swap those.

Small groups look the same either way, so nothing changes without mods.

# Profiles

A Profile is a remembered loadout; the exact set of enchantments and levels you want, saved once and ready to pour onto any item you press X over.

Open the menu and look to the bottom right. That little bar is the whole system: `[ + ✔ | None ]`. Click anywhere on it and a dropdown climbs upward, listing **None** at the top, then **Default**, then every Profile you have made glowing green below.

The green ones are yours. Press `+` to make a new one; it grabs whatever you have selected on screen right then and lets you name it. Press the blue `✔` to save over the active Profile after you tweak it. Press the red `✕` to delete one you are done with.

**None** and **Default** are White Profiles. They are read-only; you cannot rename them, save over them, or delete them.

**Default** is the best build (community standard) there is for that item, maxed all the way out and already curated so nothing fights anything else. Every item carries its own Default; a sword's is not a pickaxe's. It ships inside the mod, so it reads the same on every world you join. Modded items usually have none, and that is fine; they simply fall back to None.

Flip on `defaultX` and the menu steps out of the way completely. Press X over a piece of gear and its Default lands instantly. If there is no Default to find, the regular menu opens like always.

You build the loadout once. The gear remembers.

# The Hover Guide

Hover an item you have configured and the enchantments it still needs glow orange right under its name. It is the running checklist for that piece of gear, and you decide which items get one, modded gear included.

The list is alive. Apply an enchantment at the anvil and it crosses itself off; the orange shrinks every time you do real work. Grind the item back down and the whole task lets go with it. You never have to remember where you left off. The item remembers for you.

# Cheapest Anvil Order

Anvils keep score. Every combine raises the prior work penalty, and a clumsy order makes the levels balloon, sometimes all the way to "Too Expensive!" before the build is even done.

FTT runs the math so you do not have to. Press Y and it hands you the cheapest order to fuse your books and gear together, plus exactly what that order will cost. Bind a key in Controls and you can pull the same plan up as a graph for whatever item you are hovering, a little tree of what marries what and when.

Read the graph left to right. Your item and books start on the left, each number is a merge, and you do them in that order until you reach the finished item on the right. The upper item of each pair goes in the anvil's left slot, the lower one in the right. A red frame means Survival would call that merge Too Expensive.

The solver thinks on its own thread, so even a monster build never stalls your game. You will see a quiet "Calculating..." while it works, then the answer drops in the moment it is ready. Click the ✕ next to it to drop the task and stop the solve. It remembers what it solved, so you only pay for the thinking once.

# Controls

Every FTT key lives on one page: open FTT's config and pick **Controls**. Click a key and press the new one; press Escape instead to unbind it. If something else already uses that key, the page tells you. These are the same keys Minecraft's own Controls screen shows, so a change in either place counts in both.

| Action | Default key |
| --- | --- |
| Open Enchantmaxxing Menu | X |
| Open Anvil Ordering Menu | Y |
| Open Order Graph | Unbound |
| Open Enchantment Viewer | I |
| Trim Maxxing | J |

# Enchantment Viewer

Press I to see every enchantment in your world, vanilla and modded, grouped by the mod that adds it. Click one to open its page. Point at an enchanted book or at an enchantment in the X menu when you press I, or hold the book, and you go straight to that page. Escape takes you back to where you were, your inventory or chest included.

An item with several enchantments, pointed at or held, lists just those so you can pick one. Press I again for the full list. If you just searched for something, move the mouse onto an enchanted item and I opens it instead of typing an "i". This works in JEI, REI and EMI too: in the item list, the bookmarks and on recipe screens. None of them is required.

A page shows the enchantment's id and mod, where it comes from, its max level, rarity, anvil and enchanting table costs, slots, what it cannot be combined with (click one to open its page) and everything it goes on. If a mod like Enchantment Descriptions is installed, its description shows as well.

The Viewer draws at three quarters of your GUI Scale so more fits on screen, and it grows and shrinks with that setting. GUI Scales 1 and 2 are small enough already and stay as they are.

## Your own icons

Pick one of four icon sets with **Enchantment Icons** in Labs. A resource pack or a mod can add or replace any icon, whichever set is on, with a 16x16 PNG at:

```
assets/enchantify/textures/gui/sprites/enchantment/<namespace>/<path>.png
```

`<namespace>:<path>` is the enchantment's id, so Sharpness is `enchantment/minecraft/sharpness.png`. An enchantment without an icon shows as a regular enchanted book, so modded ones work without doing anything.

# The Checklist

Press Y, then click the ☑ beside an item to open its checklist: one line per enchantment it still needs.

| Box | Meaning |
| --- | --- |
| Empty | You still need this book. |
| Yellow bar | Partial. |
| Red | The constraint: the books your anvil order needs first. Go for these first. |
| Green check | Ready. |

Red follows the anvil order. It marks the missing books of the first combine you cannot do yet, and once you check those off it moves on to the next combine, so there is always a clear next target.

The word on the right is where the book is: **Inventory**, **Chest** (any container you have opened) or **Villager**. While a book is still missing it says where to get one instead: **Enchanting Table** for anything the table can roll, **Villager** for treasure enchantments like Mending, which can also turn up as loot.

Left-click a line to tick it, right-click to mark it partial, and click again to undo. Your ticks belong to that one item, and the hover guide marks a ticked enchantment with a green check. Apply a book at the anvil and its line drops off.

FTT spots books in your inventory straight away. Open a chest, barrel, shulker box, anvil or a villager's trades and the books there are remembered. Turn on **Autocheck** in Labs to have them marked for you.

Everything is saved per world in `config/ftt/sp/<world>/` or `config/ftt/mp/<server>/`: your ticks with their item in `profiles.json`, the books FTT has seen in `checklist.json`.

# Labs

Experiments live in the config's **Labs** category. They are off until you turn them on, and they may change or disappear.

## Enchantmaxxing Menu

- **Menu Style** picks the menu X opens. **Classic** is the list of buttons, **Diamond** is the [Diamond Menu](#diamond-menu), **DRG** is the [DRG Menu](#drg-menu) and **Star Chart** is the [Star Chart Menu](#star-chart-menu). All four share your Profiles. In DRG and Star Chart, opening an item you already configured starts from its current build.
- **Icon Buttons** draws each enchantment in the X menu as its icon, with the name in the tooltip. An enchantment without an icon keeps its name.
- **Glint** picks how selected enchantments look in the Classic, Diamond and DRG menus. **Default** is the usual glint, **Purple** is the sweeping glint Minecraft puts on enchanted items, and **Blue Fire** is animated blue flames.
- **Separate Builds** lets items that are exactly alike each have a build. With two blank diamond swords, press X for a Sharpness build, then again for a Smite build. Hovering either sword lists both, numbered 1/2 and 2/2, and the Y menu has a row for each. Enchant one sword and the build that wants that enchantment goes with it, while the other sword keeps the other build. If both want it the older build goes, and they trade places if a later enchantment shows that was wrong. Once every copy you have on you or in the open container has a build, X replaces the newest.

## Anvil Ordering

- **Technical AOM Graph** turns the order graph into the full plan, for when you want to know how it works and not just what to merge. It adds the total levels, steps, rounds, biggest step and final work penalty, the 0, 1, 3, 7, 15, 31, 63 penalty ladder, each merge's level cost, and a table of every anvil use. Purple lines mark what goes in the right slot. Steps in the same round can be done in any order. Point at a step in the graph or the table and it lights up in both.
- **Repair Guidance** adds a section under the order graph on keeping the item repaired once it is maxed: how much XP Mending needs for a full repair, how many anvil repairs are left, and a table of what each one costs with materials or a plain copy as the work penalty (WP) grows.
- **Vivid** gives the merge groups in the Y menu bright colors: gold for the pairs to merge first, then aqua, pink and white working outward. Without it the same steps are muted sand, slate, mauve and gray.

## Anvil Rules

For servers and modpacks that change the anvil. With **Anvil Rules** on, FTT plans under the settings below it, never picks a step the anvil would refuse, and prices the order graph and Repair Guidance the same way. If no order fits, the Y menu shows the cheapest one marked "Too Expensive!".

- **Too Expensive Limit** is the level cost at which the anvil refuses a step: 40 in vanilla, 0 for no limit.
- **Work Penalty** is how the penalty grows with each use: **Doubles** (vanilla: 0, 1, 3, 7, 15), **Adds One**, or **Never**.
- **Detect Mods** follows Too Cheap, No Too Expensive, Enchantments Unbound, Anvil Tweak and NoAddRepCost when they are installed next to FTT, over the two settings above. A mod that only runs on the server can't be seen from your side, so set the rules yourself there.

## Checklist

- **Inline** puts each checklist box right on its book in the Y menu, in place of the ☑ button. Click the book to tick it. A finished book turns gray, and a whole group turns gray once every book in it is finished, so whatever is still light is what you have left to do. The order graph gets the same boxes, and ticking a book in either place ticks it in both.
- **Autocheck** puts the partial bar on a book by itself once FTT finds one in your inventory, a container you opened or a villager's trades. The green check stays yours to give.

## Enchantment Viewer

- **Condensed** draws the Viewer at half your GUI Scale and boils each page down to pictures. The anvil and green number are the levels a max-level book adds, before work penalties. An enchanting table, emerald or chest means the table, villagers or loot can give it. The barrier marks what it cannot be combined with.
- **Enchantment Icons** sets the style in the Enchantment Viewer. **Icon Set 1** shows detailed scenes, **Icon Set 2** uses bold status effect symbols, **Icon Set 3** adds pixel effects to Minecraft items from your active resource pack (Flame wraps fire around an arrow, and Multishot shows three arrows), and **Icon Set 4** is vanilla items reworked for each enchantment.

# The /cftt Command

Building gear in creative mode? Skip the anvil. Hold the item and type `/cftt mending 1`, and it lands on the item in your main hand.

- `/cftt <enchantment>` applies the enchantment's highest level, so `/cftt sharpness` gives Sharpness V.
- `/cftt <enchantment> <level>` sets exactly that level, up to 255. It replaces the level already on the item, so it can lower one too.
- `/cftt <enchantment> 0` takes the enchantment off.
- Hold a plain book and it becomes an enchanted book.

Names tab-complete, modded enchantments included, and `minecraft:` is optional. Like everything else in creative, `/cftt` does not stop you from stacking enchantments that normally clash. It only works while you are in creative mode, and since it runs on your side it works on any world or server where you are.

# Item Notes

Turn on **Item Notes** in its own section under **Labs**. Hold an item in your main hand and type `/citemnote set <text>` in chat to add a note under its enchantments. Type `\n` inside the text to start a new line; long notes wrap on their own.

- `/citemnote` shows the note on the item you are holding.
- `/citemnote set <text>` adds or replaces it (up to 256 characters).
- `/citemnote clear` removes it.

Pick the note's color with **Item Note Color** in the same section. Notes stay on your side only: nothing about the item changes, and other players never see them. They are saved per world and per server in `config/ftt/itemnotes/sp/<world>.json` and `config/ftt/itemnotes/mp/<server>.json`. A note follows its item through the anvil, the enchanting table and the grindstone, and wear doesn't affect it. Two items that are exactly alike (same enchantments, name and work penalty) share one note.

# Trim Maxxing

Final Tinted Touch is the ultimate equipment maxxing toolkit and planner, and gear is not finished until it looks the part. X and Y plan its enchantments; J plans its trims, the same way.

Press J for your trim tasks. **New Task** makes one: pick a piece of gear, a trim and a material, then Done. The armor stand wears it with the rest of your armor; point at a trim or a material to see it before you pick it. Press J while pointing at a piece of gear, or with armor in your hand, to start with that piece.

A task looks like one in the Anvil Ordering Menu: the gear and its template in one box, the material around it. Click the ☑ beside it for its checklist. With **Inline** on in Labs, the same setting the enchantment checklist uses, the checkboxes are above the items instead: click a box or its item. Left-click marks it ready and right-click marks it partial, with the same yellow bar the enchantment checklist has. What is ready turns gray, and so does the box around it once it has all it needs.

FTT spots gear, templates and materials in your inventory and remembers the ones in containers you open. The checklist says where each one is, **Inventory** or **Chest**, and with **Autocheck** on in Labs they get the yellow bar by themselves. The green check stays yours to give, except that a task finishes on its own once you have the trimmed piece. If several tasks need the same thing, they are supplied from the top of the list.

Point at a template to see where to find it and how likely it is. The circle next to a task opens its page, with everything else found there and what copying it takes. J over a template in your inventory opens the same page.

The page shows the task on an armor stand too. Drag the stand to turn and tilt it or scroll to zoom. Click the ✕ to cancel a task.

**Preview** opens an armor stand to dress up in your tasks. Click a piece to put it on or take it off. It wears one piece in each place and holds a tool in each hand, and it is remembered for next time.

With the [Tool Trims](https://modrinth.com/mod/tool-trims-mod) mod installed, swords, tools, spears, bows, crossbows, tridents and maces can have tasks as well. Trims from data packs and other mods show up too. To say where one is found, add `assets/<namespace>/trims/trim_sources.json` to a resource pack, laid out like [the one FTT ships](src/main/resources/assets/enchantmaxxing/trims/trim_sources.json). Entries with the same id replace FTT's.

Tasks are saved per world in `trims.json`, next to `profiles.json`.

# Owo Lib

Owo Lib is no longer needed from the release after `2.1.0+26.2`: FTT now draws its menus with its own
built-in UI code, so newer rows show "—" in the Owo Lib column of the Dependency Guide.

# Diamond Menu

Set **Menu Style** in Labs to **Diamond** and X opens the classic menu with a purple diamond for each enchantment, holding its icon and level. Curses are red.

- The name is on a ribbon beside the diamond. Turn on **Icon Buttons** to move it to the tooltip.
- With **Toggle Max Level** off, clicking a diamond rolls its levels out on the ribbon. Ø takes the enchantment off.
- With **Do Afterfuse in Menu** on, a ribbon stretches over every column its enchantment goes with.

Everything else works as it does in the classic menu.

# DRG Menu

Set **Menu Style** in Labs to **DRG** and X opens an upgrade bench, after the gear modifications in Deep Rock Galactic. Your item floats on the left with a readout of the build so far; the right side is rows of diamonds.

- Every enchantment is one diamond. In a row, a gray line between two diamonds means they go together. No line means one or the other, so picking one drops its rival. Point at a diamond and the picks it would replace turn red.
- With **Toggle Max Level** on, a click switches a diamond on at its highest level, and another click switches it off.
- With it off, a click pops up the levels. Click the one you want, or the red `✕` to take the enchantment off. A right-click on the diamond takes it off too.
- Gray means it's already on the item.
- The squares along the top are your Profiles: None, Default (the star), then one per saved Profile. `+` saves the current picks as a new one; the blue `✔` and red `✕` save over or delete the active one.

Diamonds show the **Enchantment Icons** set picked in Labs, or an enchanted book with a few letters of the name for an enchantment without an icon. Point at one for its full name.

When mods fill the board up and **Do Afterfuse in Menu** is on, each choice becomes a tile with its diamonds close together, and small tiles share a line.

# Star Chart Menu

Set **Menu Style** in Labs to **Star Chart** and X opens a star chart. Each enchantment the item can take has a ray around it, and a point further out is a higher level.

![The star chart menu](https://raw.githubusercontent.com/Pulsar-Programmer/enchantmaxxing/main/docs/star-chart.png)

- Drag around the circle to max the item out in one go. Every ray the mouse passes lights up as far out as the mouse is, so with **Toggle Max Level** off, closer in means lower levels. Dragging over something that clashes with an earlier pick swaps to it. Curses are skipped.
- Click an icon for its highest level. Click it again to clear it.
- With **Toggle Max Level** on, each ray has one point, the highest level. Turn it off to click a point, or drag along a ray, for an exact level; the mouse wheel then changes it by one. A right click clears it.
- Enchantments that exclude each other are joined by a bracket. Clicking one replaces the other.
- Blue points are levels the item already has.
- Books and heavily modded items take several pages, one dot each. Scroll over empty space, click a dot or use the arrows. A dot is gold when its page has picks, and red when the enchantment under the mouse would replace one of them.

Enchantments without an icon, as in most mods, show an enchanted book, or their name when **Do Afterfuse in Menu** is on. Turn **Icon Buttons** off in Labs to see names for all of them, as in the picture.

# Dependency Guide

The following table represents a guide for the dependencies used in what versions.

Starting with Minecraft 26.1, the game is **unobfuscated**: there are no Yarn mappings to download, the
build uses the non-remapping `net.fabricmc.fabric-loom` plugin, and **Java 25+** is required to run and to build.

| FTT              | Fabric Loader | Config Lib¹        | Owo Lib        | Mod Menu (optional) |
| ---------------- | ------------- | ------------------ | -------------- | ------------------- |
| **3.0.0+26.4.1** | 0.20.1        | 2.0.12+26.4-26.4.1 | —              | 22.0.0-rc.3         |
| 3.0.0+26.4       | 0.20.1        | 2.0.10+26.4        | —              | 22.0.0-rc.1         |
| 2.1.0+26.4       | 0.20.1        | 2.0.10+26.4        | —              | 22.0.0-rc.1         |
| 2.1.0+26.3       | 0.19.5        | 2.0.2+26.3         | —              | 21.0.0              |
| 2.1.0+26.2       | 0.19.5        | 1.0.12+26.2        | 0.13.1+26.2    | 20.0.3              |
| 2.1.0+26.1.x     | 0.19.3        | 1.0.11+26.1        | 0.13.0+26.1    | 18.0.0-beta.1       |
| 2.0.0+1.21.11    | 0.19.3        | 21.11.153          | 0.13.0+1.21.11 | 17.0.0              |
| 2.0.0+1.21.10    | 0.19.3        | 20.0.149           | 0.12.24+1.21.9 | 16.0.1              |
| 2.0.0+1.21.9     | 0.19.3        | 20.0.149           | 0.12.24+1.21.9 | 16.0.1              |
| 2.0.0+1.21.8     | 0.19.3        | 19.0.147           | 0.12.23+1.21.8 | 15.0.2              |
| 2.0.0+1.21.7     | 0.19.3        | 19.0.147           | 0.12.23+1.21.8 | 15.0.2              |
| 2.0.0+1.21.6     | 0.19.3        | 19.0.147           | 0.12.21+1.21.6 | 15.0.2              |
| 2.0.0+1.21.5     | 0.19.3        | 18.0.145           | 0.12.21+1.21.5 | 14.0.2              |
| 2.0.0+1.21.4     | 0.19.3        | 17.0.144           | 0.12.20+1.21.4 | 13.0.3              |

¹ **Config Lib**: from `2.1.0+26.1.x` onward FTT uses [WalksyLib](https://modrinth.com/mod/walksylib) for its
config screen and persistence (the value shown is the WalksyLib version). Releases `2.0.0` and earlier used
[Cloth Config](https://modrinth.com/mod/cloth-config) instead.
