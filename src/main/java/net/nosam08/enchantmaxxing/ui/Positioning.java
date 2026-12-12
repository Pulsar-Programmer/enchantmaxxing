package net.nosam08.enchantmaxxing.ui;

/**
 * Where a child goes inside its parent. {@link #layout()} lets the parent's flow place it;
 * {@link #absolute} puts it at a pixel offset from the parent's content area; {@link #relative}
 * places it by percent, where 0 is flush with the start edge and 100 flush with the end edge.
 */
public record Positioning(Type type, int x, int y) {

    public enum Type { LAYOUT, ABSOLUTE, RELATIVE }

    private static final Positioning LAYOUT = new Positioning(Type.LAYOUT, 0, 0);

    public static Positioning layout() {
        return LAYOUT;
    }

    public static Positioning absolute(int x, int y) {
        return new Positioning(Type.ABSOLUTE, x, y);
    }

    public static Positioning relative(int xPercent, int yPercent) {
        return new Positioning(Type.RELATIVE, xPercent, yPercent);
    }

    public boolean isLayout() {
        return this.type == Type.LAYOUT;
    }
}
