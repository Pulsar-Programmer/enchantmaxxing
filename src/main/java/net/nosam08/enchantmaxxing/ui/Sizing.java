package net.nosam08.enchantmaxxing.ui;

import java.util.function.IntSupplier;

/**
 * How a component decides its size along one axis.
 * <ul>
 *   <li>{@link #fixed(int)}: exactly that many pixels.</li>
 *   <li>{@link #content()}: as big as its contents.</li>
 *   <li>{@link #fill(int)}: a percentage of the space its parent gives it.</li>
 *   <li>{@link #expand(int)}: a percentage of the space left over in its parent's flow after the
 *       other children are placed.</li>
 * </ul>
 */
public record Sizing(Method method, int value) {

    public enum Method { FIXED, CONTENT, FILL, EXPAND }

    public static Sizing fixed(int pixels) {
        return new Sizing(Method.FIXED, pixels);
    }

    public static Sizing content() {
        return new Sizing(Method.CONTENT, 0);
    }

    /** Content size plus {@code padding} pixels on each side. */
    public static Sizing content(int padding) {
        return new Sizing(Method.CONTENT, padding);
    }

    public static Sizing fill() {
        return fill(100);
    }

    public static Sizing fill(int percent) {
        return new Sizing(Method.FILL, percent);
    }

    public static Sizing expand() {
        return expand(100);
    }

    public static Sizing expand(int percent) {
        return new Sizing(Method.EXPAND, percent);
    }

    public boolean isContent() {
        return this.method == Method.CONTENT;
    }

    public boolean isExpand() {
        return this.method == Method.EXPAND;
    }

    /** Resolves this sizing to pixels, given the space on offer and a way to measure the content. */
    public int inflate(int space, IntSupplier contentSize) {
        return switch (this.method) {
            case FIXED -> this.value;
            case CONTENT -> contentSize.getAsInt() + this.value * 2;
            case FILL, EXPAND -> Math.round((this.value / 100f) * space);
        };
    }
}
