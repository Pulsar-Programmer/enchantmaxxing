package net.nosam08.enchantmaxxing.ui;

/** An immutable width/height pair. */
public record Size(int width, int height) {
    public static Size of(int width, int height) {
        return new Size(width, height);
    }

    public static Size zero() {
        return new Size(0, 0);
    }
}
