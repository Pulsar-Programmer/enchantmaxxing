package net.nosam08.enchantmaxxing.menus.quick;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;

/**
 * A menu someone made: a title, a grid of buttons, and optionally a skin of its own and a list of
 * FTT menus to pin itself into. Read from {@code config/ftt/menus/<name>.json} (the player's own),
 * {@code assets/<namespace>/ftt_menus/<name>.json} (resource packs and mods), or built in code by a
 * mod through {@code FttMenus.registerMenu}.
 *
 * <p>Plain Java: text, icons and action types stay as strings until the menu is shown, so menus can
 * be parsed and tested without the game.
 *
 * @param id      {@code namespace:name}; the player's own menus use the {@code player} namespace
 * @param title   shown at the top of the menu, and on its button when pinned or listed in the hub
 * @param icon    item id or {@code sprite:<id>} for the menu's button in the hub, or null
 * @param skin    skin id the menu is drawn in while it's open, or null for the player's chosen skin
 * @param columns how many buttons sit side by side
 * @param pinTo   FTT menus that get a button opening this one ({@code ftt:maxing_bar}, {@code ftt:anvil_order})
 * @param buttons the buttons, row by row
 * @param source  who made it, which decides what its buttons may do
 */
public record QuickMenuDef(
    String id,
    Text title,
    @Nullable String icon,
    @Nullable String skin,
    int columns,
    List<String> pinTo,
    List<ButtonDef> buttons,
    Source source
) {

    /** Who wrote a menu. Only the player's own files may run chat commands. */
    public enum Source {
        /** {@code config/ftt/menus}: the player wrote it themselves. */
        PLAYER,
        /** A resource pack, including one a server sends. */
        RESOURCE_PACK,
        /** Another mod, through the API. */
        MOD
    }

    /** Text that is either shown as written or looked up in the language files. */
    public record Text(String value, boolean translate) {
        public static Text literal(String value) {
            return new Text(value, false);
        }

        public static Text key(String key) {
            return new Text(key, true);
        }
    }

    /**
     * One button.
     *
     * @param label    its text; with {@code iconOnly} it goes in the tooltip instead
     * @param icon     item id, or {@code sprite:<id>} for a GUI sprite, or null
     * @param iconOnly draw a small square button with only the icon
     * @param tooltip  extra hover text, or null
     * @param color    text color override as ARGB, or null for the skin's
     * @param action   the action type, like {@code ftt:maxing} or {@code command}
     * @param params   the rest of the action object, read by the action type
     * @param problem  why the button can't work (shown on it, greyed out), or null when it's fine
     */
    public record ButtonDef(
        Text label,
        @Nullable String icon,
        boolean iconOnly,
        @Nullable Text tooltip,
        @Nullable Integer color,
        String action,
        JsonObject params,
        @Nullable String problem
    ) {
        public ButtonDef withProblem(String problem) {
            return new ButtonDef(label, icon, iconOnly, tooltip, color, action, params, problem);
        }
    }
}
