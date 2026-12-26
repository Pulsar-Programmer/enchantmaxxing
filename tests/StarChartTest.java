import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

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
            rivals("riptide|loyalty", "riptide|channeling"), Curses.BOTTOM);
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
    void toggleGoesToTheTopAndBack() {
        var chart = trident();
        var loyalty = chart.star("loyalty");
        chart.toggle(loyalty);
        assertEquals(3, loyalty.goal());
        chart.toggle(loyalty);
        assertEquals(0, loyalty.goal());
    }

    @Test
    void completeMeansNothingLeftToGain() {
        var chart = trident();
        assertFalse(chart.complete());
        chart.toggle(chart.star("loyalty"));
        chart.toggle(chart.star("impaling"));
        assertFalse(chart.complete(), "channeling is still open");
        chart.toggle(chart.star("channeling"));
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

        var top = new StarChart(List.of(seed("a", 0, 1), new Seed("curse", 0, 1, true), seed("b", 0, 1)), NONE, Curses.TOP);
        var topLayout = ChartLayout.of(top.pages().getFirst(), 480, 270, s -> 60, List.of());
        assertEquals("curse", topLayout.rays.getFirst().star.id);
        assertEquals(-1.0, topLayout.rays.getFirst().sin, 1e-6);
    }

    @Test
    void bigListsAreSplitWithoutBreakingFamilies() {
        var seeds = IntStream.range(0, 60).mapToObj(i -> seed("e" + i, 0, 1 + i % 5)).toList();
        // Families of four: e0-e3, e4-e7, ...
        BiPredicate<String, String> fours = (a, b) -> Integer.parseInt(a.substring(1)) / 4 == Integer.parseInt(b.substring(1)) / 4;
        var chart = new StarChart(seeds, fours, Curses.BOTTOM);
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
                var chart = new StarChart(seeds, NONE, Curses.BOTTOM);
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
        var chart = new StarChart(seeds, NONE, Curses.BOTTOM);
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
}
