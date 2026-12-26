package net.nosam08.enchantmaxxing.config;

import com.mojang.blaze3d.platform.InputConstants;

import main.walksy.lib.api.config.option.Category;
import main.walksy.lib.api.config.option.Option;
import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import main.walksy.lib.api.config.value.WLKeyMapping;
import net.minecraft.client.KeyMapping;

/**
 * FTT's keybinds, and the "Controls" config category that lists them.
 *
 * <p>WalksyLib can only show keybinds created through {@link WLKeyMapping}. Each one registers an
 * ordinary vanilla {@link KeyMapping}, so the keys also appear in Minecraft's Controls screen and are
 * saved in {@code options.txt}, not in FTT's config file.
 *
 * <p>The keybinds are created when this class is first used. Both FTT's client initializer and
 * WalksyLib's (which builds the config) use it, and either one may run first.
 */
public final class FttControls {

    /** Translation key of the heading FTT's keybinds sit under in Minecraft's Controls screen. */
    private static final String KEY_CATEGORY = "key.category.enchantify.main";

    private static final WLKeyMapping OPEN_MENU =
        WLKeyMapping.create("key.enchantify.opengui", InputConstants.KEY_X, KEY_CATEGORY);
    private static final WLKeyMapping ORDERING =
        WLKeyMapping.create("key.enchantify.ordering", InputConstants.KEY_Y, KEY_CATEGORY);
    // Unbound by default.
    private static final WLKeyMapping GRAPH =
        WLKeyMapping.create("key.enchantify.graph", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY);
    private static final WLKeyMapping VIEWER =
        WLKeyMapping.create("key.enchantify.viewer", InputConstants.KEY_I, KEY_CATEGORY);
    private static final WLKeyMapping TRIMS =
        WLKeyMapping.create("key.enchantify.trims", InputConstants.KEY_J, KEY_CATEGORY);

    private FttControls() {}

    public static KeyMapping openMenu() {
        return vanilla(OPEN_MENU);
    }

    public static KeyMapping ordering() {
        return vanilla(ORDERING);
    }

    public static KeyMapping graph() {
        return vanilla(GRAPH);
    }

    public static KeyMapping viewer() {
        return vanilla(VIEWER);
    }

    public static KeyMapping trims() {
        return vanilla(TRIMS);
    }

    /** The config category listing every FTT keybind. */
    static Category category() {
        return Category.builder("Controls")
            .group(OptionGroup.builder("Controls")
                .option(keybind("Open Enchantmaxxing Menu", OPEN_MENU,
                    "Opens the enchantment menu for the item you are hovering or holding."))
                .option(keybind("Open Anvil Ordering Menu", ORDERING,
                    "Opens the menu showing the cheapest order to combine your books and gear."))
                .option(keybind("Open Order Graph", GRAPH,
                    "Opens the order graph for the item you are hovering or holding, if it has an active task."))
                .option(keybind("Open Enchantment Viewer", VIEWER,
                    "Shows the enchantments of the item you are hovering, or all of them."))
                .option(keybind("Open Trim Maxxing", TRIMS,
                    "Plans the trims for your armor. Turn on Trim Maxxing in Labs first."))
                .build())
            .build();
    }

    private static Option<WLKeyMapping> keybind(String name, WLKeyMapping key, String description) {
        return Options.ofKeybind(name, key).description(description).build();
    }

    /** The vanilla keybind behind {@code key}; WalksyLib does not expose it directly. */
    private static KeyMapping vanilla(WLKeyMapping key) {
        return KeyMapping.get(key.name());
    }
}
