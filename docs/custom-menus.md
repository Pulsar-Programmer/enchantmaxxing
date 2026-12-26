# Making FTT's menus your own

FTT's menus can be restyled and extended three ways, from "click a button" to "write a mod":

1. **Skins** change how every FTT menu looks: panels, buttons, scrollbars and text colors.
   Pick one in the menu hub, or make your own in a resource pack.
2. **Quick menus** are your own menus of buttons, written as small JSON files. Buttons can open
   FTT's menus, start a saved build on your item, switch skins, open other menus, or run a chat command.
3. **The menu API** lets other mods add buttons to FTT's menus, add new button actions, and
   draw their own screens in the player's skin.

Press **U** (rebind it in Controls under "Open Menus and Skins") to open the menu hub. It lists every
quick menu, has the skin picker at the bottom, and shows a red line if any of your files has a problem;
hover it to see what's wrong. Press U again to close it. Pressed while hovering an item in your
inventory, the hub's buttons act on that item; otherwise they act on the item in your hand.

---

## 1. Skins

### Switching skins

Open the hub (U) and click **◄** or **►** next to "Skin". Every FTT menu changes right away, and
your choice is saved in `config/ftt/skin.json`. FTT ships with:

| Skin        | Look |
| ----------- | ---- |
| Classic     | FTT's original dark gray panels and vanilla buttons |
| Enchanted   | Deep purple panels, flat violet buttons that glow teal when hovered |
| Nether      | Crimson panels with ember-orange edges |
| The End     | Near-black panels, pale end-stone text, magenta highlights |
| Parchment   | A light, paper-colored skin with dark text |

### Making a skin

A skin is one JSON file in a resource pack, at:

```
<your pack>/assets/<namespace>/ftt_skins/<name>.json
```

Its id is `<namespace>:<name>`. Use your own namespace for new skins; use `enchantmaxxing` with the
same file name to replace one of FTT's (for example `assets/enchantmaxxing/ftt_skins/nether.json`).

**A file only needs what it changes.** Everything you leave out comes from the Classic skin, or from
the skin named in `"extends"`. This is a complete skin:

```json
{
  "name": "Ocean",
  "extends": "enchantmaxxing:enchanted",
  "panel": { "fill": "#0E2A3A" },
  "button": { "border": "#2FA8D8", "hovered_border": "#9FF6FF" }
}
```

Enable the pack, then open any FTT menu (or press Reload in the hub) and pick it.

### Every skin field

Colors are written `"#RRGGBB"` (solid) or `"#AARRGGBB"` (with see-through-ness, `00` = invisible,
`FF` = solid).

| Field | What it colors |
| ----- | -------------- |
| `name` | The name shown in the skin picker. |
| `extends` | Skin id to start from. Without a namespace it means FTT's, so `"nether"` is `"enchantmaxxing:nether"`. |
| `backdrop.top`, `backdrop.bottom` | The dark wash over the game behind a whole menu, top to bottom. `backdrop.color` sets both. |
| `panel.fill`, `.light`, `.shade`, `.rim` | The dark panels most menus sit on: inside, top-left edge, bottom-right edge, outer border. |
| `light_panel.*` | The same four, for light inventory-style panels. |
| `inset.fill`, `.shadow`, `.light` | Recessed wells, like an inventory slot. |
| `text` | Plain white text in menus is drawn in this color instead. |
| `button.style` | `"sprites"` (pictures, like vanilla) or `"flat"` (painted from the colors below). |
| `button.sprites.normal`, `.hovered`, `.disabled` | GUI sprite ids for `"sprites"` buttons. Default: `minecraft:widget/button`, `minecraft:widget/button_highlighted`, `minecraft:widget/button_disabled`. |
| `button.fill`, `.hovered_fill`, `.disabled_fill` | Inside of `"flat"` buttons. |
| `button.border`, `.hovered_border` | One-pixel edge of `"flat"` buttons. |
| `button.text`, `.hovered_text`, `.disabled_text` | Button text, for both styles. |
| `button.text_shadow` | `true` or `false`: a drop shadow under button text. Turn it off for light buttons. |
| `scrollbar.style` | `"sprites"` or `"flat"`. |
| `scrollbar.sprites.track`, `.handle` | Sprite ids for `"sprites"` scrollbars. |
| `scrollbar.track`, `.handle` | Colors for `"flat"` scrollbars. |
| `recolor` | Swaps colors FTT uses for others, `{ "#from": "#to" }`. See below. |

**Your own button pictures.** Point the sprite fields at sprites in your pack. A sprite id
`mypack:fancy/button` is the picture at `assets/mypack/textures/gui/sprites/fancy/button.png`. Add a
`.png.mcmeta` next to it with vanilla's nine-slice settings so it stretches to any button width:

```json
{ "gui": { "scaling": { "type": "nine_slice", "width": 200, "height": 20, "border": 3 } } }
```

**Recolor.** FTT's menus use a handful of accent colors: green for your own profiles and the `+`
button, blue for save, red for delete and costs you can't afford, yellow for highlights. `recolor`
swaps them. A `"#RRGGBB"` replacement keeps the original's see-through-ness; an `"#AARRGGBB"`
replacement sets its own.

```json
"recolor": {
  "#40FF40": "#5FF0E8",
  "#55AAFF": "#FFD86A",
  "#FF5555": "#FF7AA8"
}
```

The colors you're most likely to want: `#40FF40` (green), `#80FF80` (green when hovered), `#55AAFF`
(blue), `#80C8FF` (blue when hovered), `#FF5555` / `#FF0000` (red), `#FFFF55` (yellow), `#80FF20` and
`#FF6060` (affordable and too expensive in the anvil menu), `#DDDDDD` (dividers), `#A0A0A0` (gray notes).

If a skin file has a mistake, it's skipped, the rest still load, and the hub's red problem line says
which field to fix.

---

## 2. Quick menus

### Where they live

| Place | Who it's for | Id |
| ----- | ------------ | -- |
| `config/ftt/menus/<name>.json` | You. The first time you open the hub, FTT writes `my_first_menu.json` there as a starting point. | `player:<name>` |
| `<pack>/assets/<namespace>/ftt_menus/<name>.json` | Resource packs, and mods that ship menus as assets. | `<namespace>:<name>` |
| Registered in code | Mods, through the API below. | whatever the mod picks |

If two menus have the same id, yours wins over a pack's, and a pack's wins over a mod's, so you can
always rework a menu someone else made. Edit a file, then press **Reload** in the hub to see it.

### A menu file

```json
{
  "title": "PvP Kit",
  "icon": "minecraft:netherite_sword",
  "skin": "nether",
  "columns": 2,
  "pin_to": ["ftt:maxing_bar"],
  "buttons": [
    { "label": "Max this item", "icon": "minecraft:enchanting_table", "action": "ftt:maxing" },
    { "label": "Sword build", "icon": "minecraft:diamond_sword",
      "tooltip": "Starts my saved 'PvP Sword' profile",
      "action": { "type": "ftt:profile", "profile": "PvP Sword" } },
    { "label": "Anvil order", "icon": "minecraft:anvil", "action": "ftt:anvil_order" },
    { "label": "Home", "icon": "minecraft:red_bed", "color": "#FFD86A",
      "action": { "type": "command", "command": "/home" } },
    { "label": "More", "icon": "sprite:minecraft:icon/search", "icon_only": true,
      "action": { "type": "ftt:menu", "menu": "tools" } }
  ]
}
```

| Field | Meaning |
| ----- | ------- |
| `title` | Shown at the top, and on the menu's button in the hub. Text, or `{ "translate": "some.lang.key" }`. Defaults to the file name. |
| `icon` | The menu's icon in the hub and wherever it's pinned. See icons below. |
| `skin` | Draw this menu in a particular skin while it's open, whatever skin you picked. |
| `columns` | Buttons per row, 1 to 6. Default 1. |
| `pin_to` | Puts a button that opens this menu into FTT's own menus: `"ftt:maxing_bar"` (bottom bar of the X menu) and `"ftt:anvil_order"` (top of the Y menu). |
| `buttons` | The buttons, in reading order. Up to 64. |

Each button:

| Field | Meaning |
| ----- | ------- |
| `label` | The button's text, or `{ "translate": "..." }`. |
| `icon` | An item id like `"minecraft:diamond"`, or `"sprite:<sprite id>"` for any GUI sprite, including ones from your resource packs. Once the Enchantment Viewer update is in, every enchantment has a sprite too, for example `"sprite:enchantify:enchantment/minecraft/mending"`. |
| `icon_only` | `true` makes a small square button with just the icon; the label moves into the tooltip. |
| `tooltip` | Extra text shown when hovering. |
| `color` | Text color for this button, like `"#FFD86A"`. |
| `action` | What it does: a type name like `"ftt:maxing"`, or an object `{ "type": ..., ...settings }`. |

A button with a mistake still shows up, greyed out, and hovering it says what to fix.

### Actions

| Type | Settings | What it does |
| ---- | -------- | ------------ |
| `ftt:maxing` | | Opens the maxing menu (the X menu) for the item. Unlike the X key, it always shows the menu, even with "Max Out Items by Default" on. |
| `ftt:anvil_order` | | Opens the anvil order menu (the Y menu). |
| `ftt:graph` | | Opens the order graph for the item, if it has a maxing task. |
| `ftt:profile` | `"profile"`: a saved profile's name, or `"default"` | Starts that build on the item, like choosing it in the X menu and pressing Apply. Goals the item already meets are skipped. |
| `ftt:menu` | `"menu"`: a menu id, or just its file name | Opens another quick menu. Its Back button returns here. |
| `ftt:hub` | | Opens the menu hub. |
| `ftt:skin` | `"skin"`: a skin id, `"next"` or `"previous"` | Switches your skin. |
| `ftt:close` | | Closes the menu. |
| `command` | `"command"`: the command, with or without `/`; `"keep_open"`: `true` to leave the menu open | Runs a chat command as you, as if you'd typed it. **Only works in your own menus** in `config/ftt/menus`, never in menus from resource packs, because servers can send resource packs. |

"The item" is the item you were hovering in your inventory when you opened the menu, or the item in
your hand. Actions that need one say so above the hotbar if there isn't one.

Mods can add more action types; their docs will say what they're called (they look like `"othermod:something"`).
If a button names an action from a mod that isn't installed, it's greyed out and says so.

---

## 3. For mod developers: the menu API

Everything is client-side, in `net.nosam08.enchantmaxxing.menus.api`. FTT is an optional dependency:
put your FTT code behind an entrypoint so none of it loads when FTT isn't installed.

**fabric.mod.json**

```json
"entrypoints": {
  "ftt-menus": ["com.example.mymod.compat.MyFttMenus"]
},
"suggests": { "enchantify": "*" }
```

**The entrypoint**, called once while the game starts:

```java
public class MyFttMenus implements FttMenusEntrypoint {
    @Override
    public void registerMenus() {
        // 1. A button in the X menu's bottom bar, shown only for swords.
        FttMenus.addButton(MenuSlot.MAXING_BAR,
            MenuButton.of(Component.literal("Share"), ctx -> MyMod.shareBuild(ctx.item()))
                .iconOnly(new ItemStack(Items.WRITABLE_BOOK))
                .tooltip(Component.literal("Copy this build to chat"))
                .visibleWhen(ctx -> ctx.item().is(ItemTags.SWORDS)));

        // 2. An action type menu files can use: { "type": "mymod:warp", "to": "spawn" }
        FttMenus.registerAction("mymod:warp", (params, source) -> {
            if (!params.has("to")) throw new IllegalArgumentException("needs \"to\"");
            String to = params.get("to").getAsString();
            return ctx -> { ctx.close(); MyMod.warp(to); };
        });

        // 3. A skin of your own, starting from Classic.
        FttMenus.registerSkin(MenuSkinParser.parse("mymod:midnight",
            JsonParser.parseString("{ \"name\": \"Midnight\", \"panel\": { \"fill\": \"#101828\" } }").getAsJsonObject(),
            MenuSkin.CLASSIC));
    }
}
```

What each piece does:

| Call | Use |
| ---- | --- |
| `FttMenus.addButton(slot, button)` | Adds a button to `MenuSlot.MAXING_BAR` (X menu bottom bar; `ctx.item()` is the item being maxed), `MenuSlot.ANVIL_ORDER` (top of the Y menu), or `MenuSlot.HUB` (the hub's list). |
| `MenuButton.of(label, action)` | A button. Add `.icon(stack)`, `.iconOnly(stack)`, `.tooltip(text)`, `.visibleWhen(ctx -> ...)`. |
| `FttMenus.registerAction(type, factory)` | Adds an action type for menu files. Read settings once in the factory and throw `IllegalArgumentException` with a plain message if they're wrong; FTT greys the button out and shows your message. `source` tells you who wrote the menu: check for `QuickMenuDef.Source.PLAYER` before doing anything that acts for the player, as `command` does. FTT's own `ftt:` types can't be replaced. |
| `FttMenus.registerMenu(def)` | Adds a whole quick menu built in code (a `QuickMenuDef`, the same shape as a file). Players and packs can replace it with a file of the same id. Shipping `assets/<yourmod>/ftt_menus/*.json` in your jar works too. |
| `FttMenus.registerSkin(skin)` | Adds a skin to the picker. Shipping `assets/<yourmod>/ftt_skins/*.json` works too. |
| `FttMenus.openMenu(id)`, `FttMenus.openHub()` | Open a quick menu or the hub from your own keybind or screen. |
| `FttMenus.skin()` | The player's current skin, to match it in your own screens. |

**Matching the skin in your own screens.** FTT's UI layer (`net.nosam08.enchantmaxxing.ui`) is the
easiest way: extend `BaseUIScreen`, and `Surface.DARK_PANEL`, `ButtonComponent`, `LabelComponent` and
`ScrollContainer.Scrollbar.vanilla()` all follow the skin by themselves. For plain vanilla screens,
`SkinPainter.panel(...)`, `SkinPainter.button(...)` (returns the text color to use) and
`SkinPainter.scrollbar(...)` draw the same pieces, and `FttMenus.skin().recolor(color)` maps your
accent colors through the skin.

A crash inside your button or a failing entrypoint is caught and logged with your mod's id; it won't
take FTT's menus down.
