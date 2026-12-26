package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Box;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Ray;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;

/**
 * Lays out a page where some stars have an icon and the others only a name. The circle keeps its
 * size whatever the names are, and a name gets the space from the circle to the edge of the screen.
 */
final class MixedRing {
    private MixedRing() {}

    private static final int MAX_RIM = 180;
    /** Between two labels, one above the other. */
    private static final int GAP = 2;
    /** From the rim to just outside the brackets around rivals. */
    private static final int BRACKET = 8;
    /** Room a narrow screen keeps beside the circle. */
    private static final int NAME = 90;

    static ChartLayout of(StarChart.Page page, int width, int height, Predicate<Star> hasIcon, ToIntFunction<Star> nameWidth, List<Box> keepClear) {
        List<Ray> rays = ChartLayout.rays(page);
        int cx = width / 2, cy = height / 2;
        int beside = ChartLayout.LABEL_GAP + ChartLayout.EDGE;
        int rim = Math.max(ChartLayout.MIN_RIM, Math.min(MAX_RIM, Math.min(cy - beside - ChartLayout.ICON, cx - beside - NAME)));
        for (boolean right : new boolean[] { true, false }) {
            List<Ray> side = new ArrayList<>();
            for (Ray ray : rays) if (ray.rightSide() == right) side.add(ray);
            side.sort(Comparator.comparingDouble(ray -> ray.sin));

            int count = side.size();
            int[] tall = new int[count], wantedY = new int[count];
            for (int i = 0; i < count; i++) {
                tall[i] = hasIcon.test(side.get(i).star) ? ChartLayout.ICON : ChartLayout.LABEL_HEIGHT;
                wantedY[i] = (int) Math.round(cy + (rim + ChartLayout.LABEL_GAP) * side.get(i).sin - tall[i] / 2.0);
            }
            int[] y = spread(wantedY, tall);
            for (int i = 0; i < count; i++) y[i] = Math.max(y[i], i == 0 ? ChartLayout.EDGE : y[i - 1] + tall[i - 1] + GAP);
            for (int i = count - 1; i >= 0; i--) {
                y[i] = Math.min(y[i], (i == count - 1 ? height - ChartLayout.EDGE : y[i + 1] - GAP) - tall[i]);
            }
            for (int i = 0; i < count; i++) {
                Star star = side.get(i).star;
                int wanted = tall[i] == ChartLayout.ICON ? ChartLayout.ICON : nameWidth.applyAsInt(star);
                int out = out(rim + ChartLayout.LABEL_GAP, y[i] - cy, tall[i]);
                int room = room(right ? cx + out : cx - out, right, width, y[i], tall[i], keepClear);
                if (room < wanted) {
                    // Above and below the circle there is some space to move closer.
                    int closer = Math.max(out(rim + BRACKET, y[i] - cy, tall[i]), out - wanted + room);
                    room += Math.max(0, out - closer);
                    out = Math.min(out, closer);
                }
                int w = Math.max(0, Math.min(wanted, room));
                side.get(i).label = new Box(right ? cx + out : cx - out - w, y[i], w, tall[i]);
            }
        }
        return new ChartLayout(cx, cy, rim, rays);
    }

    /**
     * Moves labels that would overlap apart, up and down alike, so that together they stay as close
     * to where they want to be as they can.
     */
    private static int[] spread(int[] wanted, int[] tall) {
        int count = wanted.length;
        // A run of touching labels moves as one: how far it moves, and how many labels it has.
        double[] shift = new double[count];
        int[] size = new int[count], before = new int[count];
        int runs = 0;
        for (int i = 0; i < count; i++) {
            before[i] = i == 0 ? 0 : before[i - 1] + tall[i - 1] + GAP;
            shift[runs] = wanted[i] - before[i];
            size[runs++] = 1;
            while (runs > 1 && shift[runs - 2] >= shift[runs - 1]) {
                runs--;
                shift[runs - 1] = (shift[runs - 1] * size[runs - 1] + shift[runs] * size[runs]) / (size[runs - 1] + size[runs]);
                size[runs - 1] += size[runs];
            }
        }
        int[] y = new int[count];
        for (int run = 0, i = 0; run < runs; run++) {
            for (int end = i + size[run]; i < end; i++) y[i] = (int) Math.round(shift[run]) + before[i];
        }
        return y;
    }

    /** How far to the side a label has to be so that no part of it is inside the circle. */
    private static int out(int ring, int top, int tall) {
        double near = top > 0 ? top : top + tall < 0 ? -(top + tall) : 0;
        return (int) Math.max(5, Math.round(Math.sqrt(Math.max(0, (double) ring * ring - near * near))));
    }

    /** The space from a point to the edge of the screen, or to a corner control on the way. */
    private static int room(int from, boolean right, int width, int y, int tall, List<Box> keepClear) {
        int room = (right ? width - from : from) - ChartLayout.EDGE;
        for (Box box : keepClear) {
            if (y >= box.y() + box.height() || box.y() >= y + tall) continue;
            int between = right ? box.x() - from : from - box.x() - box.width();
            if (between >= 0) room = Math.min(room, between - GAP);
        }
        return room;
    }
}
