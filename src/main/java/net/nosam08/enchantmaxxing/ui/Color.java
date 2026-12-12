package net.nosam08.enchantmaxxing.ui;

/** A packed ARGB color. */
public record Color(int argb) {
    public static final Color WHITE = new Color(0xFFFFFFFF);
    public static final Color BLACK = new Color(0xFF000000);

    public static Color ofArgb(int argb) {
        return new Color(argb);
    }

    /** Opaque color from 0xRRGGBB. */
    public static Color ofRgb(int rgb) {
        return new Color(0xFF000000 | (rgb & 0xFFFFFF));
    }
}
