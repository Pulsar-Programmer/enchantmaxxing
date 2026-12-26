package net.nosam08.enchantmaxxing.labs;

/** Which menu X opens. The config screen shows these names. */
public enum MenuStyle {
    /** The list of buttons ({@link net.nosam08.enchantmaxxing.emm.EnchantmaxMenu}). */
    CLASSIC,
    /** Rows of diamonds, like an upgrade screen ({@link net.nosam08.enchantmaxxing.emm.upgrade.UpgradeMenu}). */
    DIAMOND,
    /** Rays around the item, one per enchantment ({@link net.nosam08.enchantmaxxing.emm.stars.StarChartMenu}). */
    STAR_CHART
}
