package net.nosam08.enchantmaxxing.ui;

/** Spacing around a component (margins) or inside a container (padding). */
public record Insets(int top, int bottom, int left, int right) {
    private static final Insets NONE = new Insets(0, 0, 0, 0);

    /** Same argument order as owo-ui: top, bottom, left, right. */
    public static Insets of(int top, int bottom, int left, int right) {
        return new Insets(top, bottom, left, right);
    }

    public static Insets of(int all) {
        return new Insets(all, all, all, all);
    }

    /** {@code horizontal} on the left and right, {@code vertical} on the top and bottom. */
    public static Insets both(int horizontal, int vertical) {
        return new Insets(vertical, vertical, horizontal, horizontal);
    }

    public static Insets horizontal(int amount) {
        return new Insets(0, 0, amount, amount);
    }

    public static Insets vertical(int amount) {
        return new Insets(amount, amount, 0, 0);
    }

    public static Insets top(int amount) {
        return new Insets(amount, 0, 0, 0);
    }

    public static Insets bottom(int amount) {
        return new Insets(0, amount, 0, 0);
    }

    public static Insets left(int amount) {
        return new Insets(0, 0, amount, 0);
    }

    public static Insets right(int amount) {
        return new Insets(0, 0, 0, amount);
    }

    public static Insets none() {
        return NONE;
    }

    /** Left plus right. */
    public int horizontal() {
        return this.left + this.right;
    }

    /** Top plus bottom. */
    public int vertical() {
        return this.top + this.bottom;
    }
}
