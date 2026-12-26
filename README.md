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

# Dependency Guide

The following table represents a guide for the dependencies used in what versions.

Starting with Minecraft 26.1, the game is **unobfuscated**: there are no Yarn mappings to download, the
build uses the non-remapping `net.fabricmc.fabric-loom` plugin, and **Java 25+** is required to run and to build.

| FTT               | Fabric Loader | Config Lib¹  | Owo Lib        | Mod Menu (optional) |
| ----------------- | ------------- | ------------ | -------------- | ------------------- |
| **2.1.0+26.4**    | 0.20.1        | 2.0.10+26.4  | —              | 22.0.0-rc.1         |
| 2.1.0+26.3        | 0.19.5        | 2.0.2+26.3   | —              | 21.0.0              |
| 2.1.0+26.2        | 0.19.5        | 1.0.12+26.2  | 0.13.1+26.2    | 20.0.3              |
| 2.1.0+26.1.x      | 0.19.3        | 1.0.11+26.1  | 0.13.0+26.1    | 18.0.0-beta.1       |
| 2.0.0+1.21.11     | 0.19.3        | 21.11.153    | 0.13.0+1.21.11 | 17.0.0              |
| 2.0.0+1.21.10     | 0.19.3        | 20.0.149     | 0.12.24+1.21.9 | 16.0.1              |
| 2.0.0+1.21.9      | 0.19.3        | 20.0.149     | 0.12.24+1.21.9 | 16.0.1              |
| 2.0.0+1.21.8      | 0.19.3        | 19.0.147     | 0.12.23+1.21.8 | 15.0.2              |
| 2.0.0+1.21.7      | 0.19.3        | 19.0.147     | 0.12.23+1.21.8 | 15.0.2              |
| 2.0.0+1.21.6      | 0.19.3        | 19.0.147     | 0.12.21+1.21.6 | 15.0.2              |
| 2.0.0+1.21.5      | 0.19.3        | 18.0.145     | 0.12.21+1.21.5 | 14.0.2              |
| 2.0.0+1.21.4      | 0.19.3        | 17.0.144     | 0.12.20+1.21.4 | 13.0.3              |

¹ **Config Lib**: from `2.1.0+26.1.x` onward FTT uses [WalksyLib](https://modrinth.com/mod/walksylib) for its
config screen and persistence (the value shown is the WalksyLib version). Releases `2.0.0` and earlier used
[Cloth Config](https://modrinth.com/mod/cloth-config) instead.

---

# The Slop Line

Everything below this line is written by AI, not the maintainer. That is the point of the line: it lets you tell at a glance which words are the maintainer's and which are not.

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

The solver thinks on its own thread, so even a monster build never stalls your game. You will see a quiet "Calculating..." while it works, then the answer drops in the moment it is ready. It remembers what it solved, so you only pay for the thinking once.

# The /cftt Command

Building gear in creative mode? Skip the anvil. Hold the item and type `/cftt mending 1`, and it lands on the item in your main hand.

- `/cftt <enchantment>` applies the enchantment's highest level, so `/cftt sharpness` gives Sharpness V.
- `/cftt <enchantment> <level>` sets exactly that level, up to 255. It replaces the level already on the item, so it can lower one too.
- `/cftt <enchantment> 0` takes the enchantment off.
- Hold a plain book and it becomes an enchanted book.

Names tab-complete, modded enchantments included, and `minecraft:` is optional. Like everything else in creative, `/cftt` does not stop you from stacking enchantments that normally clash. It only works while you are in creative mode, and since it runs on your side it works on any world or server where you are.

# Item Notes

Leave yourself a reminder on any item. Hold it in your main hand and type `/citemnote set <text>` in chat, and the note shows in the item's tooltip, under its enchantments. Type `\n` inside the text to start a new line; long notes wrap on their own.

- `/citemnote` shows the note on the item you are holding.
- `/citemnote set <text>` adds or replaces it (up to 256 characters).
- `/citemnote clear` removes it.

Pick the note's color with **Item Note Color**, in the config's Item Notes category. Notes stay on your side only: nothing about the item changes, and other players never see them. They are saved per world and per server in `config/ftt/itemnotes/sp/<world>.json` and `config/ftt/itemnotes/mp/<server>.json`. A note follows its item through the anvil, the enchanting table and the grindstone, and wear doesn't affect it. Two items that are exactly alike (same enchantments, name and work penalty) share one note.

# Anvil Workspace
The workspace plans a build with the books and gear you already have, and tells you where to get the rest.
- **Add items:** in any container, hover an item and press `J`. A copy goes into the workspace; your real item stays where it is. Press `J` anywhere else, or click the gold link in the `Y` menu, to open it.
- **Work penalty counted:** every item keeps its own work penalty, so books you combined before, gear that has been to the anvil and books from trades all plan correctly. The planner follows vanilla's rules exactly (the result's penalty is twice the larger side's, plus one) and avoids any step of 40 levels or more when it can.
- **Drag it like an inventory:** drag items between the 9 by 4 slots, or press "Lay out by plan" to line them up in the order you'll use them. Numbers on the slots show the step each item is first used in.
- **Where it came from:** right-click a slot to say where you got the item (enchanting table, villager, chest loot, fishing, trial vault, bartering, mob gear, or made at the anvil). Each source has its own color across the menu.
- **Where to start:** the build can start on the task's own item or on any workspace item of the same kind, such as a sword you enchanted at the table. "Where to start" compares them and stars the cheapest; click one, or double-click its slot, to build on it.
- **Still to get:** each missing enchantment lists where it comes from, as colored chips. Hover a chip for the place and tips.

Sources come from the enchantment's tags plus `assets/enchantmaxxing/ftt_sources/minecraft.json`. To add or correct entries, for example for modded enchantments, put a file of the same shape in `config/ftt/sources/`:
```json
{ "enchantments": { "mymod:frostbite": { "exclusive": true, "sources": [ { "kind": "loot", "where": "Igloo chests", "note": "" } ] } } }
```
Kinds: `table`, `villager`, `loot`, `fishing`, `vault`, `bartering`, `mob`, `anvil`. With `"exclusive": true` only the listed sources show; otherwise they are added to what the tags say.

# Owo Lib

Owo Lib is no longer needed from the release after `2.1.0+26.2`: FTT now draws its menus with its own
built-in UI code, so newer rows show "—" in the Owo Lib column of the Dependency Guide.
