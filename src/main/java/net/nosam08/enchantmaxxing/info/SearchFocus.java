package net.nosam08.enchantmaxxing.info;

/**
 * Whether a key goes to a focused search box or to the item under the mouse. The box keeps its focus
 * after a search, so moving the mouse since the last key means the player is done typing.
 */
public final class SearchFocus {

    /** How far the mouse moves, in GUI pixels, before it is more than a nudge. */
    private static final double NUDGE = 3;

    // A box focused from the start was left that way earlier, so nobody is typing in it yet.
    private boolean focused = true;
    private boolean typing = false;
    /** Where the mouse was at the last key. NaN, which is near everything, before the first one. */
    private double x, y;

    /** Called every tick with whether a box has focus. One that just got it is about to be typed in. */
    public void tick(boolean focused) {
        if (focused && !this.focused) this.typed(Double.NaN, Double.NaN);
        this.focused = focused;
    }

    /** A key was pressed with the mouse here. */
    public void typed(double x, double y) {
        this.typing = true;
        this.x = x;
        this.y = y;
    }

    public boolean pointing(double x, double y) {
        return !this.typing || Math.hypot(x - this.x, y - this.y) > NUDGE;
    }
}
