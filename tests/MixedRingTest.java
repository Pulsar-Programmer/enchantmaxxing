package net.nosam08.enchantmaxxing.emm.stars;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Box;

/** Names and icons together around the star chart. */
class MixedRingTest {

    @Test
    void labelsNeverOverlapOrLeaveTheScreenOrCoverTheControls() {
        for (int[] screen : new int[][] { { 320, 240 }, { 427, 240 }, { 640, 360 }, { 853, 480 } }) {
            int w = screen[0], h = screen[1];
            var controls = List.of(new Box(5, h - 25, 107, 20), new Box(w - 85, h - 25, 80, 20), new Box(w - 62, 5, 57, 20));
            for (int count = 1; count <= StarChart.PAGE_SIZE; count++) {
                for (int icons = 1; icons <= 4; icons++) {
                    int every = icons;
                    var chart = new StarChart(IntStream.range(0, count).mapToObj(i -> new StarChart.Seed("e" + i, 0, 5, false)).toList(),
                        (a, b) -> false, StarChart.Curses.BOTTOM, true, true);
                    var at = MixedRing.of(chart.pages().getFirst(), w, h, star -> Integer.parseInt(star.id.substring(1)) % every == 1, star -> 90, controls);
                    var labels = at.rays.stream().map(ray -> ray.label).toList();
                    String where = count + " stars at " + w + "x" + h;
                    for (Box a : labels) {
                        assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.width() <= w && a.y() + a.height() <= h, where);
                        for (Box b : labels) assertTrue(a == b || !a.overlaps(b), where);
                        for (Box b : controls) assertFalse(a.overlaps(b), where);
                        double dx = Math.max(0, Math.max(a.x() - at.cx, at.cx - a.x() - a.width()));
                        double dy = Math.max(0, Math.max(a.y() - at.cy, at.cy - a.y() - a.height()));
                        assertTrue(a.width() == 0 || Math.hypot(dx, dy) >= at.rim, where + ": outside the circle");
                    }
                }
            }
        }
    }
}
