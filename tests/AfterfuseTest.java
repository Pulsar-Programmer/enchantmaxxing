import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiPredicate;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.afterfuse.Afterfuse;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseCell;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseGroup;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseSelection;

/**
 * Afterfuse (#44, #51). These run on plain strings, so they need no Minecraft classes: the layout and
 * the picks are generic over the enchantment type.
 */
class AfterfuseTest {

    /** An incompatibility graph written as "A-B C-D". */
    private static BiPredicate<String, String> edges(String spec) {
        Set<String> pairs = new HashSet<>();
        for (String e : spec.trim().split("\\s+")) {
            if (e.isEmpty()) continue;
            String[] ab = e.split("-");
            pairs.add(ab[0] + "|" + ab[1]);
            pairs.add(ab[1] + "|" + ab[0]);
        }
        return (a, b) -> pairs.contains(a + "|" + b);
    }

    private static List<AfterfuseGroup<String>> plan(String items, String spec) {
        return Afterfuse.plan(List.of(items.split(" ")), edges(spec), Comparator.naturalOrder());
    }

    private static AfterfuseGroup<String> only(List<AfterfuseGroup<String>> groups) {
        List<AfterfuseGroup<String>> multi = groups.stream().filter(g -> !g.single()).toList();
        assertEquals(1, multi.size(), "expected exactly one linked group");
        return multi.get(0);
    }

    private static AfterfuseCell<String> cell(AfterfuseGroup<String> g, String item) {
        return g.cells().stream().filter(c -> c.items().contains(item)).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------ examples

    @Test
    void bowKeepsMendingAndInfinityApartAndEverythingElseAlone() {
        var groups = plan("Flame Infinity Mending Power Punch Unbreaking", "Infinity-Mending");
        assertEquals(5, groups.size());
        var g = only(groups);
        assertEquals(List.of(List.of("Infinity"), List.of("Mending")), g.columns());
        assertTrue(g.contiguous());
    }

    @Test
    void tridentPutsLoyaltyAndChannelingTogetherOppositeRiptide() {
        var g = only(plan("Channeling Loyalty Riptide", "Riptide-Loyalty Riptide-Channeling"));
        assertEquals(2, g.columnCount());
        assertTrue(g.columns().contains(List.of("Riptide")));
        assertTrue(g.columns().stream().anyMatch(c -> new HashSet<>(c).equals(Set.of("Channeling", "Loyalty"))));
    }

    @Test
    void sharedEnchantmentSpansItsBucketsAsOneButton() {
        // A path A-B-C-D: buckets {A,C}, {A,D}, {B,D}. A and D each sit in two buckets.
        var g = only(plan("A B C D", "A-B B-C C-D"));
        assertEquals(3, g.columnCount());
        assertTrue(g.contiguous(), g.display());
        assertEquals(4, g.segments());
        assertEquals(2, cell(g, "A").span());
        assertEquals(2, cell(g, "D").span());
        assertEquals(1, cell(g, "B").span());
        assertEquals(1, cell(g, "C").span());
    }

    @Test
    void whenNoOrderCanSpanEverythingOnlyOneButtonIsSplit() {
        // A path D-A-B-C-E. Its buckets {A,C}, {A,E}, {C,D}, {B,D,E} would need four neighbouring pairs
        // (for A, C, D and E) in a row of four columns, which only has three. So some button must split:
        // this is the case #51 hit. The best layout splits exactly one.
        var g = only(plan("A B C D E", "A-B A-D B-C C-E"));
        assertEquals(4, g.columnCount());
        assertFalse(g.contiguous());
        assertEquals(6, g.segments());
        long split = g.cells().stream().filter(AfterfuseCell::split).map(AfterfuseCell::items).distinct().count();
        assertEquals(1, split);
    }

    @Test
    void cliqueIsOneColumnEach() {
        var g = only(plan("Blast Fire Projectile Protection",
            "Blast-Fire Blast-Projectile Blast-Protection Fire-Projectile Fire-Protection Projectile-Protection"));
        assertEquals(4, g.columnCount());
        assertEquals(1, g.rowCount());
        assertTrue(g.contiguous());
    }

    /** "a0 a1 .." and "b0 b1 ..": all of one kind clash, X clashes with every a, Y with every b, and X with Y. */
    private static String twoKinds(int as, int bs) {
        var spec = new StringBuilder("X-Y");
        for (int i = 0; i < as; i++) {
            spec.append(" X-a").append(i);
            for (int j = 0; j < i; j++) spec.append(" a").append(j).append("-a").append(i);
        }
        for (int i = 0; i < bs; i++) {
            spec.append(" Y-b").append(i);
            for (int j = 0; j < i; j++) spec.append(" b").append(j).append("-b").append(i);
        }
        return spec.toString();
    }

    private static String itemsOf(String spec) {
        return String.join(" ", new java.util.TreeSet<>(List.of(spec.split("[ -]"))));
    }

    /** One enchantment more or less, such as a hidden curse, must not flip the layout or bring splits. */
    @Test
    void theLayoutDoesNotFlipWithTheSizeOfTheGroup() {
        for (int as = 2; as <= 12; as++) {
            String spec = twoKinds(as, 6);
            var g = only(plan(itemsOf(spec), spec));
            assertTrue(g.contiguous(), as + " and 6:\n" + g.display());
            assertEquals(3, g.columnCount(), as + " and 6");
            checkLayout(g, edges(spec));
            assertEquals(bruteBuckets(g.items(), edges(spec)), expand(g));
        }
    }

    @Test
    void theSameEnchantmentsAlwaysGiveTheSameLayout() {
        String spec = twoKinds(7, 5) + " c0-c1 c1-c2 c2-c3 c3-c4 c4-a0";
        List<String> items = new ArrayList<>(List.of(itemsOf(spec).split(" ")));
        String expected = only(plan(String.join(" ", items), spec)).display();
        Random random = new Random(3);
        for (int i = 0; i < 20; i++) {
            java.util.Collections.shuffle(items, random);
            assertEquals(expected, only(plan(String.join(" ", items), spec)).display());
        }
    }

    /** Enchantments Encore's bow: 69 buckets one by one, three columns once twins are folded together. */
    @Test
    void interchangeableEnchantmentsFoldIntoOneCell() {
        var spec = new StringBuilder("Infinity-Mending Infinity-Replenish");
        List<String> repairs = new ArrayList<>(), shots = new ArrayList<>();
        for (int i = 0; i < 9; i++) repairs.add("Repair" + i);
        for (int i = 0; i < 6; i++) shots.add("Shot" + i);
        for (var kind : List.of(repairs, shots)) {
            for (String a : kind) {
                spec.append(' ').append(a).append(kind == repairs ? "-Mending" : "-Infinity");
                for (String b : kind) if (a.compareTo(b) < 0) spec.append(' ').append(a).append('-').append(b);
            }
        }
        String items = "Infinity Mending Replenish " + String.join(" ", repairs) + " " + String.join(" ", shots);
        var g = only(plan(items, spec.toString()));
        assertFalse(g.partial());
        assertEquals(3, g.columnCount());
        assertEquals(5, g.cells().size(), g.display());
        assertEquals(repairs, cell(g, "Repair0").items());
        assertEquals(shots, cell(g, "Shot0").items());
        assertEquals(2, cell(g, "Shot0").span());
        checkLayout(g, edges(spec.toString()));
    }

    @Test
    void oneSidedIncompatibilityStillCounts() {
        BiPredicate<String, String> oneWay = (a, b) -> a.equals("A") && b.equals("B");
        var groups = Afterfuse.plan(List.of("A", "B"), oneWay, Comparator.naturalOrder());
        assertEquals(1, groups.size());
        assertEquals(2, groups.get(0).columnCount());
    }

    @Test
    void longChainsStayInOneGroup() {
        // The old stc merged by fixed indices and could split a chain like this into two groups.
        var groups = plan("A B C D E F G H", "H-G G-F F-E E-D D-C C-B B-A");
        assertEquals(1, groups.size());
    }

    /** No size limit: groups whose buckets can't be listed still get a grid that tells the whole truth. */
    @Test
    void hugeGroupsStillShowExactlyWhichEnchantmentsWorkTogether() {
        Random random = new Random(64);
        for (int kind = 0; kind < 4; kind++) {
            List<String> items = new ArrayList<>();
            Set<String> pairs = new HashSet<>();
            int n = 80;
            for (int i = 0; i < n; i++) items.add("E" + i);
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    boolean clash = switch (kind) {
                        case 0 -> j == i + 1; // One long chain.
                        case 1 -> i == 0 && j % 2 == 1 || i % 2 == 1 && j == i + 1; // A hub on 39 pairs: over 2^39 buckets.
                        default -> random.nextInt(100) < (kind == 2 ? 10 : 50);
                    };
                    if (clash) pairs.add(i + "|" + j);
                }
            }
            BiPredicate<String, String> inc = (a, b) -> pairs.contains(idx(a) + "|" + idx(b)) || pairs.contains(idx(b) + "|" + idx(a));

            long start = System.nanoTime();
            var groups = Afterfuse.plan(items, inc, Comparator.comparingInt(AfterfuseTest::idx));
            long ms = (System.nanoTime() - start) / 1_000_000;
            assertTrue(ms < 2000, "opening the menu took " + ms + " ms");

            var g = groups.stream().max(Comparator.comparingInt(x -> x.items().size())).orElseThrow();
            assertTrue(g.partial());
            checkLayout(g, inc);
            for (String a : g.items()) {
                for (String b : g.items()) {
                    boolean meet = g.columns().stream().anyMatch(c -> c.contains(a) && c.contains(b));
                    var cell = cell(g, a).items();
                    if (!cell.contains(b)) assertEquals(!inc.test(a, b), meet, a + " and " + b);
                }
            }
        }
    }

    // ------------------------------------------------------------------ properties on random graphs

    @Test
    void randomGraphsGetCorrectBucketsAndTheFewestButtons() {
        Random random = new Random(44_51);
        for (int round = 0; round < 400; round++) {
            int n = 2 + random.nextInt(7);
            List<String> items = new ArrayList<>();
            for (int i = 0; i < n; i++) items.add("E" + i);
            boolean[][] conflict = new boolean[n][n];
            int density = 20 + random.nextInt(50);
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    if (random.nextInt(100) < density) conflict[i][j] = conflict[j][i] = true;
                }
            }
            BiPredicate<String, String> inc = (a, b) -> conflict[idx(a)][idx(b)];

            var groups = Afterfuse.plan(items, inc, Comparator.comparingInt(AfterfuseTest::idx));

            // Every enchantment appears in exactly one group, and groups are exactly the connected parts.
            Set<String> seen = new HashSet<>();
            for (var g : groups) for (String s : g.items()) assertTrue(seen.add(s));
            assertEquals(new HashSet<>(items), seen);
            for (var g : groups) {
                for (var h : groups) {
                    if (g == h) continue;
                    for (String a : g.items()) for (String b : h.items()) assertFalse(inc.test(a, b));
                }
            }

            for (var g : groups) {
                checkLayout(g, inc);
                if (g.single()) continue;
                // Buckets are exactly the maximal compatible sets.
                if (!g.partial()) assertEquals(bruteBuckets(g.items(), inc), expand(g));
                // No column order needs fewer buttons (checked by trying every order where that is quick).
                if (g.columnCount() <= 8) assertEquals(bruteMinExtra(g), g.extraButtons(), g.display());
            }
        }
    }

    @Test
    void picksStayCompatibleAndAlwaysFitABucket() {
        Random random = new Random(51);
        for (int round = 0; round < 200; round++) {
            int n = 3 + random.nextInt(6);
            List<String> items = new ArrayList<>();
            for (int i = 0; i < n; i++) items.add("E" + i);
            boolean[][] conflict = new boolean[n][n];
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    if (random.nextInt(100) < 40) conflict[i][j] = conflict[j][i] = true;
                }
            }
            BiPredicate<String, String> inc = (a, b) -> conflict[idx(a)][idx(b)];
            var groups = Afterfuse.plan(items, inc, Comparator.comparingInt(AfterfuseTest::idx));
            var selection = new AfterfuseSelection<String>(inc);
            for (int step = 0; step < 20; step++) {
                String e = items.get(random.nextInt(n));
                if (random.nextInt(4) == 0) selection.unpick(e);
                else selection.pick(e, 1);
                Set<String> picked = selection.picks().keySet();
                for (String a : picked) for (String b : picked) assertFalse(inc.test(a, b));
                for (var g : groups) {
                    boolean any = g.columns().stream().anyMatch(c -> picked.stream().allMatch(p -> !g.items().contains(p) || c.contains(p)));
                    assertTrue(any || g.partial(), "picks " + picked + " fit no bucket of\n" + g.display());
                }
            }
        }
    }

    // ------------------------------------------------------------------ selection

    @Test
    void switchingBucketsKeepsTheSharedPick() {
        // Buckets {A,C}, {A,D}, {B,D}. Pick A and C, then D: C goes (it conflicts with D), A stays.
        var inc = edges("A-B B-C C-D");
        var s = new AfterfuseSelection<String>(inc);
        s.pick("A", 1);
        s.pick("C", 2);
        assertEquals(List.of("C"), s.pick("D", 3));
        assertEquals(Map.of("A", 1, "D", 3), s.picks());
        assertTrue(s.blocked("B"));
        assertFalse(s.blocked("A"));
    }

    @Test
    void changingALevelKeepsThePick() {
        var s = new AfterfuseSelection<String>(edges("A-B"));
        s.pick("A", 1);
        assertTrue(s.pick("A", 3).isEmpty());
        assertEquals(Map.of("A", 3), s.picks());
        assertTrue(s.unpick("A"));
        assertFalse(s.unpick("A"));
    }

    // ------------------------------------------------------------------ helpers

    private static int idx(String s) {
        return Integer.parseInt(s.substring(1));
    }

    /** Cells don't overlap, each covers only columns that hold its item, and each membership is drawn once. */
    private static void checkLayout(AfterfuseGroup<String> g, BiPredicate<String, String> inc) {
        int k = g.columnCount();
        String[][] grid = new String[g.rowCount()][k];
        for (var c : g.cells()) {
            assertTrue(c.span() >= 1);
            for (int col = c.start(); col <= c.end(); col++) {
                assertNull(grid[c.row()][col], "overlap at row " + c.row() + " col " + col + "\n" + g.display());
                grid[c.row()][col] = c.items().toString();
                assertTrue(g.columns().get(col).containsAll(c.items()));
            }
        }
        int tallest = 0;
        for (int col = 0; col < k; col++) {
            List<String> column = g.columns().get(col);
            int at = col;
            tallest = Math.max(tallest, (int) g.cells().stream().filter(c -> c.start() <= at && at <= c.end()).count());
            assertEquals(column.size(), new HashSet<>(column).size());
            for (String item : column) {
                int count = 0;
                for (var c : g.cells()) if (c.items().contains(item) && c.start() <= col && col <= c.end()) count++;
                assertEquals(1, count, item + " drawn " + count + " times in column " + col);
            }
            {
                for (var c : g.cells()) {
                    if (col < c.start() || col > c.end()) continue;
                    for (String a : c.items()) {
                        for (String b : column) {
                            assertEquals(c.items().contains(b) && !a.equals(b), inc.test(a, b), a + " and " + b + " in column " + col);
                        }
                    }
                }
            }
        }
        assertEquals(tallest, g.rowCount(), "grid is taller than its tallest bucket");
        for (String item : g.items()) {
            long parts = g.cells().stream().filter(c -> c.items().contains(item)).count();
            for (var c : g.cells()) if (c.items().contains(item)) assertEquals(parts, c.parts());
        }
    }

    /** The buckets a grid stands for: from every column, each way to take one item from each of its cells. */
    private static Set<Set<String>> expand(AfterfuseGroup<String> g) {
        Set<Set<String>> out = new HashSet<>();
        for (int col = 0; col < g.columnCount(); col++) {
            List<Set<String>> sets = List.of(Set.of());
            for (var c : g.cells()) {
                if (col < c.start() || col > c.end()) continue;
                List<Set<String>> next = new ArrayList<>();
                for (var set : sets) {
                    for (String item : c.items()) {
                        var more = new HashSet<>(set);
                        more.add(item);
                        next.add(more);
                    }
                }
                sets = next;
            }
            for (var set : sets) assertTrue(out.add(set), "two columns stand for " + set);
        }
        return out;
    }

    private static Set<Set<String>> bruteBuckets(List<String> items, BiPredicate<String, String> inc) {
        int n = items.size();
        List<Set<String>> independent = new ArrayList<>();
        for (int mask = 1; mask < (1 << n); mask++) {
            boolean ok = true;
            for (int i = 0; i < n && ok; i++) {
                for (int j = i + 1; j < n && ok; j++) {
                    if ((mask >> i & 1) == 1 && (mask >> j & 1) == 1
                        && (inc.test(items.get(i), items.get(j)) || inc.test(items.get(j), items.get(i)))) ok = false;
                }
            }
            if (!ok) continue;
            Set<String> set = new HashSet<>();
            for (int i = 0; i < n; i++) if ((mask >> i & 1) == 1) set.add(items.get(i));
            independent.add(set);
        }
        Set<Set<String>> maximal = new HashSet<>();
        for (Set<String> s : independent) {
            boolean max = true;
            for (Set<String> t : independent) if (t.size() > s.size() && t.containsAll(s)) max = false;
            if (max) maximal.add(s);
        }
        return maximal;
    }

    /** The fewest extra buttons any order of these columns needs. A cell with several items draws several. */
    private static int bruteMinExtra(AfterfuseGroup<String> g) {
        List<List<String>> cells = g.cells().stream().map(AfterfuseCell::items).distinct().toList();
        int[] weights = cells.stream().mapToInt(List::size).toArray();
        List<BitSet> cols = new ArrayList<>();
        for (List<String> column : g.columns()) {
            BitSet b = new BitSet();
            for (int i = 0; i < cells.size(); i++) if (column.contains(cells.get(i).get(0))) b.set(i);
            cols.add(b);
        }
        int[] order = new int[cols.size()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        int[] best = {Integer.MAX_VALUE};
        permute(order, 0, cols, weights, best);
        return best[0] - g.items().size();
    }

    private static void permute(int[] a, int k, List<BitSet> cols, int[] weights, int[] best) {
        if (k == a.length) {
            best[0] = Math.min(best[0], Afterfuse.segments(cols, a, weights));
            return;
        }
        for (int i = k; i < a.length; i++) {
            int t = a[k]; a[k] = a[i]; a[i] = t;
            permute(a, k + 1, cols, weights, best);
            t = a[k]; a[k] = a[i]; a[i] = t;
        }
    }
}
