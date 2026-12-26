package net.nosam08.enchantmaxxing.emm.stars;

import java.util.function.ObjIntConsumer;

import org.jetbrains.annotations.Nullable;

import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Hit;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Ray;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;

/**
 * The left mouse button on the star chart, with no drawing and no Minecraft types. A click sets or
 * clears one star. Dragging along a ray sets its level, and dragging round the item lights every
 * star the mouse passes, as far out as the mouse is. Passing a rival from the
 * same family swaps to it. Curses are skipped, and so is anything that would undo a pick elsewhere.
 */
public final class ChartDrag {

    /** How far the mouse moves before a press counts as a drag. */
    private static final double START = 3;

    /** Gets every level to set, 0 to clear. */
    private final ObjIntConsumer<Ray> choose;

    private boolean pressed;
    private boolean dragging;
    /** The star being set right now, or null between stars. */
    @Nullable private Ray held;
    /** The press was on a chosen star, which a plain click clears. */
    private boolean clearOnRelease;
    private double lastX, lastY;

    public ChartDrag(ObjIntConsumer<Ray> choose) {
        this.choose = choose;
    }

    /** True once a press has become a drag. */
    public boolean dragging() {
        return this.dragging;
    }

    @Nullable
    public Ray held() {
        return this.held;
    }

    /** Empty sky counts too, so a drag round the item can start anywhere. */
    public void press(ChartLayout at, double x, double y) {
        this.stop();
        this.pressed = true;
        this.lastX = x;
        this.lastY = y;
        Hit hit = at.hit(x, y);
        if (hit == null) return;
        this.held = hit.ray();
        Star star = this.held.star;
        if (star.chosen() && (hit.onName() || hit.level() == star.goal())) this.clearOnRelease = true;
        else this.choose.accept(this.held, hit.onName() ? star.max : hit.level());
    }

    /** Returns whether the button was pressed on the sky. */
    public boolean move(ChartLayout at, double x, double y) {
        if (!this.pressed) return false;
        if (!this.dragging && Math.hypot(x - this.lastX, y - this.lastY) < START) return true;
        this.dragging = true;
        this.clearOnRelease = false;

        for (Hit hit : at.crossed(this.lastX, this.lastY, x, y)) {
            if (hit.ray() == this.held) continue;
            this.held = hit.level() > 0 && !hit.ray().star.curse && !hit.ray().star.reachesOut() ? hit.ray() : null;
            if (this.held != null) this.choose.accept(this.held, hit.level());
        }
        // Past half way to the next star, the last one keeps the level it has.
        if (this.held != null && at.nearest(x, y) == this.held) this.choose.accept(this.held, at.levelOut(this.held.star, x, y));
        this.lastX = x;
        this.lastY = y;
        return true;
    }

    /** Returns whether the button was pressed on the sky. */
    public boolean release() {
        if (!this.pressed) return false;
        if (this.clearOnRelease) this.choose.accept(this.held, 0);
        this.stop();
        return true;
    }

    public void stop() {
        this.pressed = false;
        this.dragging = false;
        this.held = null;
        this.clearOnRelease = false;
    }
}
