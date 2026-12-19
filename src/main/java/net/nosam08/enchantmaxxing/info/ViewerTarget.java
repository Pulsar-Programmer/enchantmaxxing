package net.nosam08.enchantmaxxing.info;

/**
 * What the Enchantment Viewer key opens for the item under the mouse, by how many enchantments the
 * item carries (stored ones, for a book).
 */
public enum ViewerTarget {
    /** No enchantments: the grid of every enchantment. */
    CATALOG,
    /** Exactly one: that enchantment's page. */
    PAGE,
    /** Several: a short list of the item's enchantments to pick from, each opening its page. */
    PICKER;

    public static ViewerTarget forCount(int enchantments) {
        if (enchantments <= 0) return CATALOG;
        if (enchantments == 1) return PAGE;
        return PICKER;
    }
}
