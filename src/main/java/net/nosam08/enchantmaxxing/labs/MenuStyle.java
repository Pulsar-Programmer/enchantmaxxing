package net.nosam08.enchantmaxxing.labs;

/** Which menu X opens. The config screen shows these names. */
public enum MenuStyle {
    /** The list of buttons ({@link net.nosam08.enchantmaxxing.emm.EnchantmaxMenu}). */
    CLASSIC,
    /** The list of buttons, drawn as diamonds with ribbons ({@link net.nosam08.enchantmaxxing.emm.diamond.DiamondMenu}). */
    DIAMOND,
    /** Rows of diamonds, like the gear upgrades in Deep Rock Galactic ({@link net.nosam08.enchantmaxxing.emm.upgrade.UpgradeMenu}). */
    DRG,
    /** Rays around the item, one per enchantment ({@link net.nosam08.enchantmaxxing.emm.stars.StarChartMenu}). */
    STAR_CHART
}
