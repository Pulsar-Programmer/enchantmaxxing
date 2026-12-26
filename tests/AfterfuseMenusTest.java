import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.stars.ChartDrag;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout;
import net.nosam08.enchantmaxxing.emm.stars.StarChart;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Curses;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Page;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Seed;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;

/** Afterfuse in the Star Chart and DRG menus. */
class AfterfuseMenusTest {

    private static int number(String id) {
        return Integer.parseInt(id.substring(1));
    }

    private static List<Seed> seeds(int count) {
        return IntStream.range(0, count).mapToObj(i -> new Seed("e" + i, 0, 3, false)).toList();
    }

    /** Choices of {@code size}, where the last of each also refuses the first of the next. */
    private static BiPredicate<String, String> choices(int size, int upTo) {
        return (x, y) -> {
            int a = Math.min(number(x), number(y)), b = Math.max(number(x), number(y));
            return b < upTo && (a / size == b / size || a % size == size - 1 && b == a + 1);
        };
    }

    private static StarChart chart(int stars, BiPredicate<String, String> rivals, boolean afterfuse) {
        return new StarChart(seeds(stars), rivals, Curses.BOTTOM, true, afterfuse);
    }

    @Test
    void aGroupTooBigForAPageGetsPagesOfItsOwn() {
        // e0 to e49 are linked, in choices of five; e50 to e59 conflict with nothing.
        var chart = chart(60, choices(5, 50), true);
        assertEquals(60, chart.pages().stream().mapToInt(page -> page.stars().size()).sum());
        assertEquals(List.of(20, 20, 20), chart.pages().stream().map(page -> page.stars().size()).toList());
        for (Page page : chart.pages().subList(0, 2)) {
            for (Star star : page.stars()) assertTrue(number(star.id) < 50, "nothing else on its pages");
        }
        for (Page page : chart.pages()) {
            for (Star star : page.stars()) {
                for (Star rival : star.rivals()) {
                    if (StarChart.sameFamily(star, rival)) assertTrue(page.stars().contains(rival), "a choice is never cut in two");
                }
            }
        }
        assertEquals(1, chart(60, choices(5, 50), false).pages().stream().filter(page -> page.stars().size() == 50).count(), "one full page when off");
    }

    @Test
    void neighboursThatClashShareAPage() {
        var first = chart(60, choices(5, 50), true).pages().getFirst();
        assertEquals(List.of("e0", "e5", "e10", "e15"), first.stars().stream().map(star -> star.id).filter(id -> number(id) % 5 == 0).toList());
    }

    @Test
    void aChoiceBiggerThanAPageIsCutEvenly() {
        var chart = chart(50, (a, b) -> true, true);
        assertEquals(List.of(16, 17, 17), chart.pages().stream().map(page -> page.stars().size()).sorted().toList());
        chart.choose(chart.star("e0"), 3);
        chart.choose(chart.star("e49"), 3);
        assertEquals(1, chart.chosenCount());
    }

    private static ChartLayout layout(Page page) {
        return ChartLayout.ofIcons(page, 640, 360, List.of());
    }

    private static void sweep(StarChart chart, ChartLayout at, double from, double turn) {
        var drag = new ChartDrag((ray, level) -> chart.choose(ray.star, level));
        drag.press(at, at.cx + Math.cos(from) * at.rim, at.cy + Math.sin(from) * at.rim);
        for (int i = 1; i <= 120; i++) {
            double angle = from + turn * i / 120;
            drag.move(at, at.cx + Math.cos(angle) * at.rim, at.cy + Math.sin(angle) * at.rim);
        }
        drag.release();
    }

    @Test
    void draggingRoundPicksOneOfEachChoiceAndUndoesNothing() {
        var chart = chart(20, choices(5, 20), true);
        var at = layout(chart.pages().getFirst());
        double before = at.rays.getFirst().angle - 0.1;
        sweep(chart, at, before, 2 * Math.PI - 0.05);
        // The last of each choice wins. The next choice's first would undo it and is passed over.
        assertEquals(List.of("e4", "e9", "e14", "e19"), chart.stars().stream().filter(Star::chosen).map(star -> star.id).toList());

        // Backwards, each choice ends on its first, unless that would undo the one before it.
        chart.clear();
        chart.choose(chart.star("e4"), 3);
        sweep(chart, at, at.rays.get(9).angle + 0.05, at.rays.get(5).angle - at.rays.get(9).angle - 0.1);
        assertTrue(chart.star("e4").chosen(), "kept");
        assertTrue(chart.star("e6").chosen());
        assertFalse(chart.star("e5").chosen());
    }

    @Test
    void aClickStillSwapsAcrossChoices() {
        var chart = chart(20, choices(5, 20), true);
        chart.choose(chart.star("e4"), 3);
        var at = layout(chart.pages().getFirst());
        var ray = at.rays.stream().filter(r -> r.star.id.equals("e5")).findFirst().orElseThrow();
        var drag = new ChartDrag((r, level) -> chart.choose(r.star, level));
        drag.press(at, at.x(ray, at.rim), at.y(ray, at.rim));
        drag.release();
        assertTrue(chart.star("e5").chosen());
        assertFalse(chart.star("e4").chosen());
    }

    @Test
    void aCurseDoesNotTakeItsRivalsAlong() {
        var chart = new StarChart(List.of(new Seed("mending", 0, 1, false), new Seed("bad", 0, 1, true), new Seed("worse", 0, 1, true)),
            (a, b) -> !a.equals("worse") && !b.equals("worse"), Curses.TOP, true, true);
        var page = chart.pages().getFirst();
        assertEquals(1, page.curseCount());
        assertEquals("worse", page.stars().getFirst().id);
    }

    @Test
    void joinedRowsTouchAndLossesAreSeenAcrossRows() {
        var a = new Option<>("a", 0, 1);
        var b = new Option<>("b", 0, 1);
        var c = new Option<>("c", 0, 1);
        var d = new Option<>("d", 1, 1);
        var board = new UpgradeBoard<>(List.of(new Tier<>(List.of(a, b)), new Tier<>(List.of(c), true), new Tier<>(List.of(d))),
            (x, y) -> (x + y).equals("ab") || (x + y).equals("bc") || (x + y).equals("ad"));
        var rows = BoardLayout.of(board, 300).rows;
        int joined = rows.get(1).y() - rows.get(0).y() - rows.get(0).height();
        assertEquals(2, joined, "the strip starts two pixels above its row");
        assertTrue(rows.get(2).y() - rows.get(1).y() - rows.get(1).height() > joined);

        assertFalse(board.drops(c, b), "nothing picked yet");
        board.pick(b, 1);
        assertTrue(board.drops(c, b));
        board.pick(a, 1);
        assertFalse(board.drops(d, a), "already on the item, so it can't be picked");
        assertTrue(board.same_tier(a, b));
        assertFalse(board.same_tier(b, c));
    }
}
