package net.nosam08.enchantmaxxing.ui;

public enum VerticalAlignment {
    TOP, CENTER, BOTTOM;

    /** Offset that aligns something {@code size} tall inside {@code space}. */
    public int align(int size, int space) {
        return switch (this) {
            case TOP -> 0;
            case CENTER -> space / 2 - size / 2;
            case BOTTOM -> space - size;
        };
    }
}
