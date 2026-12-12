package net.nosam08.enchantmaxxing.ui;

public enum HorizontalAlignment {
    LEFT, CENTER, RIGHT;

    /** Offset that aligns something {@code size} wide inside {@code space}. */
    public int align(int size, int space) {
        return switch (this) {
            case LEFT -> 0;
            case CENTER -> space / 2 - size / 2;
            case RIGHT -> space - size;
        };
    }
}
