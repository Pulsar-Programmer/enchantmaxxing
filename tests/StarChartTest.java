import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.stars.ChartDrag;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout;
import net.nosam08.enchantmaxxing.emm.stars.StarChart;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Curses;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Seed;

/** The star chart menu's rules (which stars put which out, pages) and where it puts things. */
class StarChartTest {

    private static final BiPredicate<String, String> NONE = (a, b) -> false;

    private static Seed seed(String id, int base, int max) {
        return new Seed(id, base, max, false);
    }

    private static BiPredicate<String, String> rivals(String... pairs) {
        return (a, b) -> {
            for (String pair : pairs) if (Set.of(pair.split("\\|")).equals(Set.of(a, b))) return true;
            return false;
        };
    }

    /** A trident: Riptide refuses Loyalty and Channeling, which are fine together. */
    private static StarChart trident() {
        return new StarChart(
            List.of(seed("loyalty", 0, 3), seed("impaling", 2, 5), seed("riptide", 0, 3), seed("channeling", 0, 1), new Seed("vanishing", 0, 1, true)),
            rivals("riptide|loyalty", "riptide|channeling"), Curses.BOTTOM, false, false);
    }

    @Test
    void lightingAStarPutsOutOnlyItsRivals() {
        var chart = trident();
        assertTrue(chart.choose(chart.star("loyalty"), 3));
        assertTrue(chart.choose(chart.star("channeling"), 1));
        assertEquals(3, chart.star("loyalty").goal(), "loyalty and channeling go together");
        assertTrue(chart.star("riptide").eclipsed());

        chart.choose(chart.star("riptide"), 2);
        assertFalse(chart.star("loyalty").chosen());
        assertFalse(chart.star("channeling").chosen());
        assertEquals(1, chart.chosenCount());
    }

    @Test
    void levelsTheItemHasAreNotGoals() {
        var chart = trident();
        var impaling = chart.star("impaling");
        assertEquals(2, impaling.level());
        assertFalse(chart.choose(impaling, 2), "already there");
        chart.choose(impaling, 9);
        assertEquals(5, impaling.goal(), "never past the highest level");
        chart.choose(impaling, 1);
        assertFalse(impaling.chosen(), "below the item's level clears the goal");
        assertEquals(2, impaling.level());
    }

    @Test
    void completeMeansNothingLeftToGain() {
        var chart = trident();
        assertFalse(chart.complete());
        chart.choose(chart.star("loyalty"), 9);
        chart.choose(chart.star("impaling"), 9);
        assertFalse(chart.complete(), "channeling is still open");
        chart.choose(chart.star("channeling"), 9);
        assertTrue(chart.complete(), "riptide is ruled out and curses don't count");
        chart.choose(chart.star("loyalty"), 2);
        assertFalse(chart.complete());
        chart.clear();
        assertEquals(0, chart.chosenCount());
    }

    @Test
    void rivalsSitTogetherAndCursesGoWhereTheyAreSet() {
        var bottom = trident().pages();
        assertEquals(1, bottom.size());
        var ids = bottom.getFirst().stars().stream().map(s -> s.id).toList();
        assertEquals(List.of("vanishing", "loyalty", "riptide", "channeling", "impaling"), ids);

        var layout = ChartLayout.of(bottom.getFirst(), 480, 270, s -> 60, List.of());
        assertEquals(1.0, layout.rays.getFirst().sin, 1e-6, "the curse points straight down");

        var top = new StarChart(List.of(seed("a", 0, 1), new Seed("curse", 0, 1, true), seed("b", 0, 1)), NONE, Curses.TOP, false, false);
        var topLayout = ChartLayout.of(top.pages().getFirst(), 480, 270, s -> 60, List.of());
        assertEquals("curse", topLayout.rays.getFirst().star.id);
        assertEquals(-1.0, topLayout.rays.getFirst().sin, 1e-6);
    }

    @Test
    void bigListsAreSplitWithoutBreakingFamilies() {
        var seeds = IntStream.range(0, 60).mapToObj(i -> seed("e" + i, 0, 1 + i % 5)).toList();
        // Families of four: e0-e3, e4-e7, ...
        BiPredicate<String, String> fours = (a, b) -> Integer.parseInt(a.substring(1)) / 4 == Integer.parseInt(b.substring(1)) / 4;
        var chart = new StarChart(seeds, fours, Curses.BOTTOM, false, false);
        assertEquals(60, chart.pages().stream().mapToInt(p -> p.stars().size()).sum());
        for (var page : chart.pages()) {
            assertTrue(page.stars().size() <= StarChart.PAGE_SIZE);
            assertEquals(0, page.stars().size() % 4, "no family is split");
        }
    }

    @Test
    void namesNeverOverlapAndStayOnScreen() {
        for (int[] screen : new int[][] { { 320, 240 }, { 427, 240 }, { 480, 270 }, { 640, 360 }, { 960, 540 } }) {
            for (int count = 1; count <= StarChart.PAGE_SIZE; count++) {
                var seeds = IntStream.range(0, count).mapToObj(i -> seed("e" + i, 0, 5)).toList();
                var chart = new StarChart(seeds, NONE, Curses.BOTTOM, false, false);
                var layout = ChartLayout.of(chart.pages().getFirst(), screen[0], screen[1], s -> 110, List.of());
                var labels = layout.rays.stream().map(r -> r.label).toList();
                String where = count + " stars at " + screen[0] + "x" + screen[1];
                for (int i = 0; i < labels.size(); i++) {
                    var a = labels.get(i);
                    assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.width() <= screen[0] && a.y() + a.height() <= screen[1], where);
                    for (int j = i + 1; j < labels.size(); j++) {
                        var b = labels.get(j);
                        boolean apart = a.x() + a.width() <= b.x() || b.x() + b.width() <= a.x()
                            || a.y() + a.height() <= b.y() || b.y() + b.height() <= a.y();
                        assertTrue(apart, where);
                    }
                }
            }
        }
    }

    @Test
    void clickingALevelMarkFindsThatLevel() {
        var seeds = IntStream.range(0, StarChart.PAGE_SIZE).mapToObj(i -> seed("e" + i, 0, 1 + i % 5)).toList();
        var chart = new StarChart(seeds, NONE, Curses.BOTTOM, false, false);
        for (int[] screen : new int[][] { { 320, 240 }, { 427, 240 }, { 640, 360 } }) {
            var layout = ChartLayout.of(chart.pages().getFirst(), screen[0], screen[1], s -> 90, List.of());
            for (var ray : layout.rays) {
                for (int level = 1; level <= ray.star.max; level++) {
                    double radius = layout.radius(ray.star, level);
                    var hit = layout.hit(layout.x(ray, radius), layout.y(ray, radius));
                    assertNotNull(hit);
                    assertSame(ray, hit.ray());
                    assertEquals(level, hit.level());
                }
                var name = layout.hit(ray.label.x() + ray.label.width() / 2.0, ray.label.y() + 4);
                assertSame(ray, name.ray());
                assertTrue(name.onName());
            }
            assertNull(layout.hit(layout.cx, layout.cy), "the item itself isn't a star");
        }
    }

    private static ChartLayout icons(StarChart chart) {
        return ChartLayout.ofIcons(chart.pages().getFirst(), 640, 360, List.of());
    }

    private static ChartDrag drag(StarChart chart) {
        return new ChartDrag((ray, level) -> chart.choose(ray.star, level));
    }

    /** Presses at an angle and drags round the item at a steady distance, a few degrees at a time. */
    private static void sweep(ChartDrag drag, ChartLayout at, double radius, double from, double turn) {
        drag.press(at, at.cx + Math.cos(from) * radius, at.cy + Math.sin(from) * radius);
        for (int i = 1; i <= 90; i++) {
            double angle = from + turn * i / 90;
            drag.move(at, at.cx + Math.cos(angle) * radius, at.cy + Math.sin(angle) * radius);
        }
        drag.release();
    }

    @Test
    void draggingAllTheWayRoundMaxesTheItem() {
        for (double turn : new double[] { 2 * Math.PI, -2 * Math.PI }) {
            var chart = new StarChart(List.of(seed("loyalty", 0, 3), seed("impaling", 2, 5), seed("channeling", 0, 1),
                new Seed("vanishing", 0, 1, true)), NONE, Curses.BOTTOM, false, false);
            var at = icons(chart);
            var start = at.rays.stream().filter(r -> r.star.id.equals("loyalty")).findFirst().orElseThrow();
            sweep(drag(chart), at, at.rim, start.angle, turn);
            assertTrue(chart.complete());
            assertFalse(chart.star("vanishing").chosen(), "never picks up a curse");
        }
    }

    @Test
    void draggingCloserInLightsLowerLevels() {
        var chart = new StarChart(List.of(seed("a", 0, 5), seed("b", 0, 5), seed("c", 0, 5)), NONE, Curses.BOTTOM, false, false);
        var at = icons(chart);
        // From empty sky just before the first ray, past the first two, and on until just short of the third.
        double from = at.rays.get(0).angle - 0.5;
        sweep(drag(chart), at, at.radius(chart.star("a"), 3), from, at.rays.get(2).angle - 0.1 - from);
        assertEquals(3, chart.star("a").goal());
        assertEquals(3, chart.star("b").goal());
        assertFalse(chart.star("c").chosen());
    }

    @Test
    void draggingAcrossTheItemLightsNothingElse() {
        var chart = new StarChart(IntStream.range(0, 8).mapToObj(i -> seed("e" + i, 0, 3)).toList(), NONE, Curses.BOTTOM, false, false);
        var at = icons(chart);
        var ray = at.rays.get(0);
        var drag = drag(chart);
        drag.press(at, at.x(ray, at.rim), at.y(ray, at.rim));
        assertEquals(3, ray.star.goal());
        for (int out = at.rim; out > -at.rim; out -= 4) drag.move(at, at.x(ray, out) + 1, at.y(ray, out) + 1);
        assertEquals(0, chart.chosenCount(), "in to the item clears it, and out the other side starts nothing");
    }

    @Test
    void aClickClearsAChosenStarButADragKeepsIt() {
        var chart = trident();
        var at = icons(chart);
        var ray = at.rays.stream().filter(r -> r.star.id.equals("loyalty")).findFirst().orElseThrow();
        var drag = drag(chart);
        double x = ray.label.x() + ray.label.width() / 2.0, y = ray.label.y() + ray.label.height() / 2.0;
        drag.press(at, x, y);
        drag.release();
        assertEquals(3, ray.star.goal());
        drag.press(at, x, y);
        drag.move(at, x + 1, y);
        drag.release();
        assertFalse(ray.star.chosen(), "a click that wobbles is still a click");

        chart.choose(ray.star, 3);
        drag.press(at, x, y);
        drag.move(at, at.x(ray, at.radius(ray.star, 2)), at.y(ray, at.radius(ray.star, 2)));
        drag.release();
        assertEquals(2, ray.star.goal());
    }

    @Test
    void iconsNeverOverlapAndStayOnScreen() {
        for (int[] screen : new int[][] { { 320, 240 }, { 427, 240 }, { 480, 270 }, { 640, 360 }, { 960, 540 } }) {
            for (int count = 1; count <= StarChart.PAGE_SIZE; count++) {
                var chart = new StarChart(IntStream.range(0, count).mapToObj(i -> seed("e" + i, 0, 5)).toList(), NONE, Curses.BOTTOM, false, false);
                var labels = ChartLayout.ofIcons(chart.pages().getFirst(), screen[0], screen[1], List.of()).rays.stream().map(r -> r.label).toList();
                String where = count + " stars at " + screen[0] + "x" + screen[1];
                for (int i = 0; i < labels.size(); i++) {
                    var a = labels.get(i);
                    assertTrue(a.width() >= 11, where);
                    assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.width() <= screen[0] && a.y() + a.height() <= screen[1], where);
                    for (int j = i + 1; j < labels.size(); j++) {
                        var b = labels.get(j);
                        assertTrue(a.x() + a.width() <= b.x() || b.x() + b.width() <= a.x()
                            || a.y() + a.height() <= b.y() || b.y() + b.height() <= a.y(), where);
                    }
                }
            }
        }
    }

    @Test
    void draggingOverARivalSwapsToIt() {
        var chart = new StarChart(List.of(seed("sharpness", 0, 5), seed("smite", 0, 5), seed("looting", 0, 3)),
            rivals("sharpness|smite"), Curses.BOTTOM, false, false);
        var at = icons(chart);
        double from = at.rays.get(0).angle;
        assertEquals("smite", at.rays.get(1).star.id);
        sweep(drag(chart), at, at.rim, from, at.rays.get(1).angle + 0.1 - from);
        assertFalse(chart.star("sharpness").chosen());
        assertEquals(5, chart.star("smite").goal());
    }

    @Test
    void maxOnlyRaysHaveOnePoint() {
        var chart = new StarChart(List.of(seed("a", 0, 5), seed("b", 2, 5)), NONE, Curses.BOTTOM, true, false);
        var at = icons(chart);
        for (var ray : at.rays) {
            for (double out = ChartLayout.INNER; out <= at.rim; out++) {
                assertEquals(5, at.hit(at.x(ray, out), at.y(ray, out)).level(), "anywhere on the ray is the highest level");
            }
        }
        sweep(drag(chart), at, ChartLayout.INNER + 10, at.rays.get(0).angle, 2 * Math.PI);
        assertEquals(5, chart.star("a").goal());
        assertEquals(5, chart.star("b").goal());
    }
}
