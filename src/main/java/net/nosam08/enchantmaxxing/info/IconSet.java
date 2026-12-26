package net.nosam08.enchantmaxxing.info;

/** The built-in enchantment icon sets, picked in Labs. The config screen shows these names. */
public enum IconSet {
    /** Detailed little scenes. */
    ICON_SET_1("enchantment_set_1"),
    /** One bold symbol each, like status effect icons. */
    ICON_SET_2("enchantment_set_2"),
    /** Vanilla item models. */
    ICON_SET_3("enchantment_set_3"),
    /** Vanilla item textures, reworked for each enchantment. */
    ICON_SET_4("enchantment_set_4");

    /** Where the set lives under {@code textures/gui/sprites/}. */
    final String folder;

    IconSet(String folder) {
        this.folder = folder;
    }
}
