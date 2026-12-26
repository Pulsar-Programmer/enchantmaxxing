package net.nosam08.enchantmaxxing.emm.afterfuse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * Afterfuse: lays the Enchantmax menu out so an enchantment that belongs to several buckets is shown, and
 * picked, only once.
 *
 * <h2>The model</h2>
 * Enchantments that are linked by incompatibilities (directly or through a chain) form a <em>group</em>.
 * Inside a group, a <em>bucket</em> is a largest set of enchantments that can all go on the item together,
 * which in graph terms is a maximal independent set of the incompatibility graph. Each bucket becomes a
 * column. An enchantment that sits in several buckets is drawn as one wide button across all of them.
 *
 * <h2>Choices</h2>
 * Modded groups often hold many enchantments that are interchangeable: they clash with each other and with
 * exactly the same others. Counted one by one they multiply the buckets (nine of one kind and six of another
 * already make 54), so they are first folded into a single cell, a <em>choice</em>, and everything below
 * works on choices. An enchantment with no such twins is a choice of one.
 *
 * <h2>What is and isn't possible</h2>
 * One button can only cover its buckets if those columns are side by side. Asking for a column order where
 * every enchantment's buckets are adjacent is the <em>consecutive-ones property</em>. Some groups have no
 * such order: whichever way the columns go, some enchantment ends up with a gap. That is the wall issue
 * #51 ran into, and it is real, not a bug in the old code. The cleanest correct response is to:
 * <ol>
 *   <li>pick the column order that splits as few buttons as possible (exact search for up to
 *       {@value #EXACT_ORDER_LIMIT} columns, a local search beyond that, which vanilla never gets close to);
 *       when a gap-free order exists this finds it, so nothing is split;</li>
 *   <li>draw any enchantment that still has a gap as linked pieces of the <em>same</em> button, so picking
 *       it in one place picks it everywhere and it is still never selected twice;</li>
 *   <li>keep the picks themselves correct without relying on the layout at all: picks are tracked per
 *       enchantment ({@link AfterfuseSelection}), and picking something drops only the picks that truly
 *       conflict with it.</li>
 * </ol>
 * Minimising the number of pieces in general is NP-hard (consecutive block minimisation), which is why the
 * exact search is capped; the cap only affects how pretty a huge modded group looks, never which
 * combinations can be picked.
 */
public final class Afterfuse {

    /** Groups with more buckets than this are drawn as one plain column instead of a grid. */
    public static final int MAX_BUCKETS = 64;
    /** Column counts up to this are ordered by an exact search; larger ones by a local search. */
    public static final int EXACT_ORDER_LIMIT = 14;

    private Afterfuse() {}

    /**
     * Builds the Afterfuse layout for a set of enchantments.
     *
     * @param items the enchantments to show
     * @param incompatible whether two enchantments can't share an item; read in both directions, so a
     *        one-sided exclusive set still counts
     * @param order display order, used to keep the result stable and for ties
     */
    public static <T> List<AfterfuseGroup<T>> plan(Collection<? extends T> items, BiPredicate<? super T, ? super T> incompatible, Comparator<? super T> order) {
        List<T> sorted = new ArrayList<>(new LinkedHashSet<T>(items));
        sorted.sort(order);
        int n = sorted.size();

        boolean[][] conflict = new boolean[n][n];
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                T a = sorted.get(i);
                T b = sorted.get(j);
                if (incompatible.test(a, b) || incompatible.test(b, a)) {
                    conflict[i][j] = conflict[j][i] = true;
                    union(parent, i, j);
                }
            }
        }

        Map<Integer, List<Integer>> components = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            components.computeIfAbsent(find(parent, i), k -> new ArrayList<>()).add(i);
        }

        List<AfterfuseGroup<T>> groups = new ArrayList<>();
        for (List<Integer> members : components.values()) {
            List<T> groupItems = new ArrayList<>();
            boolean[][] sub = new boolean[members.size()][members.size()];
            for (int a = 0; a < members.size(); a++) {
                groupItems.add(sorted.get(members.get(a)));
                for (int b = 0; b < members.size(); b++) {
                    sub[a][b] = conflict[members.get(a)][members.get(b)];
                }
            }
            groups.add(group(groupItems, sub));
        }
        return groups;
    }

    /** Lays out one connected group. {@code conflict} is indexed like {@code items}. */
    static <T> AfterfuseGroup<T> group(List<T> items, boolean[][] conflict) {
        int n = items.size();
        if (n == 1) {
            return new AfterfuseGroup<>(items, List.of(List.of(items.get(0))),
                List.of(new AfterfuseCell<>(List.of(items.get(0)), 0, 0, 1, 0, 1)), 1, false);
        }

        List<List<Integer>> twins = choices(conflict);
        int m = twins.size();
        List<List<T>> choices = new ArrayList<>();
        boolean[][] between = new boolean[m][m];
        for (int a = 0; a < m; a++) {
            choices.add(twins.get(a).stream().<T>map(items::get).toList());
            for (int b = 0; b < m; b++) between[a][b] = a != b && conflict[twins.get(a).get(0)][twins.get(b).get(0)];
        }

        List<BitSet> buckets = maximalCompatibleSets(between, MAX_BUCKETS);
        if (buckets == null) {
            List<AfterfuseCell<T>> cells = new ArrayList<>();
            for (int i = 0; i < m; i++) cells.add(new AfterfuseCell<>(choices.get(i), i, 0, 1, 0, 1));
            return new AfterfuseGroup<>(items, List.of(items), cells, m, true);
        }

        int[] order = orderColumns(buckets);
        List<BitSet> ordered = new ArrayList<>();
        for (int c : order) ordered.add(buckets.get(c));
        return layout(items, choices, ordered);
    }

    /** Folds together items that clash with each other and with exactly the same others. */
    static List<List<Integer>> choices(boolean[][] conflict) {
        Map<BitSet, List<Integer>> byClashes = new LinkedHashMap<>();
        for (int i = 0; i < conflict.length; i++) {
            BitSet clashes = new BitSet();
            for (int j = 0; j < conflict.length; j++) if (i == j || conflict[i][j]) clashes.set(j);
            byClashes.computeIfAbsent(clashes, k -> new ArrayList<>()).add(i);
        }
        return new ArrayList<>(byClashes.values());
    }

    // ------------------------------------------------------------------ buckets

    /**
     * Every largest set of mutually compatible items (Bron–Kerbosch with pivoting on the compatibility
     * graph), sorted so the result doesn't depend on hashing. Returns {@code null} if there are more than
     * {@code limit} of them.
     */
    public static List<BitSet> maximalCompatibleSets(boolean[][] conflict, int limit) {
        int n = conflict.length;
        BitSet[] compatible = new BitSet[n];
        for (int i = 0; i < n; i++) {
            compatible[i] = new BitSet(n);
            for (int j = 0; j < n; j++) {
                if (i != j && !conflict[i][j]) compatible[i].set(j);
            }
        }
        List<BitSet> out = new ArrayList<>();
        BitSet all = new BitSet(n);
        all.set(0, n);
        if (!bronKerbosch(new BitSet(n), all, new BitSet(n), compatible, out, limit)) {
            return null;
        }
        out.sort(Afterfuse::compareSets);
        return out;
    }

    private static boolean bronKerbosch(BitSet r, BitSet p, BitSet x, BitSet[] nbr, List<BitSet> out, int limit) {
        if (p.isEmpty() && x.isEmpty()) {
            out.add((BitSet) r.clone());
            return out.size() <= limit;
        }
        // Pivot on the vertex with the most neighbours left in P, to skip redundant branches.
        int pivot = -1;
        int best = -1;
        BitSet px = (BitSet) p.clone();
        px.or(x);
        for (int u = px.nextSetBit(0); u >= 0; u = px.nextSetBit(u + 1)) {
            BitSet t = (BitSet) p.clone();
            t.and(nbr[u]);
            if (t.cardinality() > best) {
                best = t.cardinality();
                pivot = u;
            }
        }
        BitSet candidates = (BitSet) p.clone();
        candidates.andNot(nbr[pivot]);
        for (int v = candidates.nextSetBit(0); v >= 0; v = candidates.nextSetBit(v + 1)) {
            BitSet r2 = (BitSet) r.clone();
            r2.set(v);
            BitSet p2 = (BitSet) p.clone();
            p2.and(nbr[v]);
            BitSet x2 = (BitSet) x.clone();
            x2.and(nbr[v]);
            if (!bronKerbosch(r2, p2, x2, nbr, out, limit)) return false;
            p.clear(v);
            x.set(v);
        }
        return true;
    }

    /** Orders sets by their members, lowest index first; a set that holds the lower index comes first. */
    static int compareSets(BitSet a, BitSet b) {
        BitSet diff = (BitSet) a.clone();
        diff.xor(b);
        int first = diff.nextSetBit(0);
        if (first < 0) return 0;
        return a.get(first) ? -1 : 1;
    }

    // ------------------------------------------------------------------ column order

    /**
     * Number of buttons needed for this column order: for every item, the number of separate runs of
     * columns that hold it. The smallest possible value is the number of items, reached exactly when every
     * item's columns are side by side.
     */
    public static int segments(List<BitSet> columns, int[] order) {
        int total = 0;
        BitSet previous = new BitSet();
        for (int c : order) {
            BitSet fresh = (BitSet) columns.get(c).clone();
            fresh.andNot(previous);
            total += fresh.cardinality();
            previous = columns.get(c);
        }
        return total;
    }

    /**
     * The column order with the fewest buttons. Adding column {@code j} after column {@code i} starts a new
     * button for every item in {@code j} but not in {@code i}, so this is a shortest Hamiltonian path with
     * those costs: solved exactly (Held–Karp) for up to {@value #EXACT_ORDER_LIMIT} columns, and by a
     * nearest-neighbour start plus 2-opt and move improvements beyond that.
     */
    public static int[] orderColumns(List<BitSet> columns) {
        int k = columns.size();
        if (k <= 1) return k == 0 ? new int[0] : new int[] {0};

        int[][] cost = new int[k][k];
        int[] first = new int[k];
        for (int j = 0; j < k; j++) {
            first[j] = columns.get(j).cardinality();
            for (int i = 0; i < k; i++) {
                BitSet fresh = (BitSet) columns.get(j).clone();
                fresh.andNot(columns.get(i));
                cost[i][j] = fresh.cardinality();
            }
        }

        int[] order = k <= EXACT_ORDER_LIMIT ? exactOrder(cost, first) : heuristicOrder(columns, cost, first);
        // A reversed order needs the same buttons; keep whichever reads closer to the original bucket order.
        int[] reversed = order.clone();
        reverse(reversed, 0, k - 1);
        return Arrays.compare(reversed, order) < 0 ? reversed : order;
    }

    private static int[] exactOrder(int[][] cost, int[] first) {
        int k = first.length;
        int full = (1 << k) - 1;
        int inf = Integer.MAX_VALUE / 2;
        int[][] dp = new int[1 << k][k];
        byte[][] from = new byte[1 << k][k];
        for (int[] row : dp) Arrays.fill(row, inf);
        for (int j = 0; j < k; j++) {
            dp[1 << j][j] = first[j];
            from[1 << j][j] = -1;
        }
        for (int mask = 1; mask <= full; mask++) {
            for (int last = 0; last < k; last++) {
                int here = dp[mask][last];
                if (here >= inf || (mask & (1 << last)) == 0) continue;
                for (int next = 0; next < k; next++) {
                    if ((mask & (1 << next)) != 0) continue;
                    int nm = mask | (1 << next);
                    int value = here + cost[last][next];
                    if (value < dp[nm][next]) {
                        dp[nm][next] = value;
                        from[nm][next] = (byte) last;
                    }
                }
            }
        }
        int end = 0;
        for (int j = 1; j < k; j++) {
            if (dp[full][j] < dp[full][end]) end = j;
        }
        int[] order = new int[k];
        int mask = full;
        int at = end;
        for (int pos = k - 1; pos >= 0; pos--) {
            order[pos] = at;
            int prev = from[mask][at];
            mask &= ~(1 << at);
            at = prev;
        }
        return order;
    }

    private static int[] heuristicOrder(List<BitSet> columns, int[][] cost, int[] first) {
        int k = first.length;
        int[] best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int start = 0; start < k; start++) {
            int[] order = new int[k];
            boolean[] used = new boolean[k];
            order[0] = start;
            used[start] = true;
            for (int pos = 1; pos < k; pos++) {
                int prev = order[pos - 1];
                int pick = -1;
                for (int j = 0; j < k; j++) {
                    if (!used[j] && (pick < 0 || cost[prev][j] < cost[prev][pick])) pick = j;
                }
                order[pos] = pick;
                used[pick] = true;
            }
            improve(columns, order);
            int score = segments(columns, order);
            if (score < bestScore) {
                bestScore = score;
                best = order;
            }
        }
        return best;
    }

    /** 2-opt (reverse a stretch) and move (lift one column elsewhere) until neither helps. */
    private static void improve(List<BitSet> columns, int[] order) {
        int k = order.length;
        int score = segments(columns, order);
        boolean better = true;
        while (better) {
            better = false;
            for (int i = 0; i < k - 1 && !better; i++) {
                for (int j = i + 1; j < k && !better; j++) {
                    int[] tryOrder = order.clone();
                    reverse(tryOrder, i, j);
                    int s = segments(columns, tryOrder);
                    if (s < score) {
                        System.arraycopy(tryOrder, 0, order, 0, k);
                        score = s;
                        better = true;
                    }
                }
            }
            for (int i = 0; i < k && !better; i++) {
                for (int j = 0; j < k && !better; j++) {
                    if (i == j) continue;
                    int[] tryOrder = move(order, i, j);
                    int s = segments(columns, tryOrder);
                    if (s < score) {
                        System.arraycopy(tryOrder, 0, order, 0, k);
                        score = s;
                        better = true;
                    }
                }
            }
        }
    }

    private static void reverse(int[] a, int i, int j) {
        while (i < j) {
            int t = a[i];
            a[i++] = a[j];
            a[j--] = t;
        }
    }

    private static int[] move(int[] a, int from, int to) {
        List<Integer> list = new ArrayList<>();
        for (int v : a) list.add(v);
        int v = list.remove(from);
        list.add(to, v);
        int[] out = new int[a.length];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i);
        return out;
    }

    // ------------------------------------------------------------------ rows

    /**
     * Turns ordered columns into cells. Each run of columns holding a choice becomes one cell. Cells are
     * placed left to right, longer ones first, each on the highest row that is free across its whole width.
     * Taken in order of their first column, that first-fit never uses more rows than the tallest column, so
     * the grid is as short as the buckets allow.
     */
    static <T> AfterfuseGroup<T> layout(List<T> items, List<List<T>> choices, List<BitSet> ordered) {
        int n = choices.size();
        int k = ordered.size();

        record Seg(int item, int start, int span, int part) {}
        List<Seg> segs = new ArrayList<>();
        int[] parts = new int[n];
        for (int i = 0; i < n; i++) {
            int c = 0;
            while (c < k) {
                if (!ordered.get(c).get(i)) {
                    c++;
                    continue;
                }
                int start = c;
                while (c < k && ordered.get(c).get(i)) c++;
                segs.add(new Seg(i, start, c - start, parts[i]++));
            }
        }
        segs.sort(Comparator.comparingInt(Seg::start)
            .thenComparing(Comparator.comparingInt(Seg::span).reversed())
            .thenComparingInt(Seg::item)
            .thenComparingInt(Seg::part));

        List<boolean[]> taken = new ArrayList<>();
        List<AfterfuseCell<T>> cells = new ArrayList<>();
        for (Seg seg : segs) {
            int row = 0;
            while (true) {
                if (row == taken.size()) taken.add(new boolean[k]);
                boolean free = true;
                for (int c = seg.start(); c < seg.start() + seg.span(); c++) {
                    if (taken.get(row)[c]) {
                        free = false;
                        break;
                    }
                }
                if (free) break;
                row++;
            }
            for (int c = seg.start(); c < seg.start() + seg.span(); c++) taken.get(row)[c] = true;
            cells.add(new AfterfuseCell<>(choices.get(seg.item()), row, seg.start(), seg.span(), seg.part(), parts[seg.item()]));
        }

        List<List<T>> columns = new ArrayList<>();
        for (int c = 0; c < k; c++) {
            List<AfterfuseCell<T>> here = new ArrayList<>();
            for (AfterfuseCell<T> cell : cells) {
                if (cell.start() <= c && c <= cell.end()) here.add(cell);
            }
            here.sort(Comparator.comparingInt(AfterfuseCell::row));
            List<T> column = new ArrayList<>();
            for (AfterfuseCell<T> cell : here) column.addAll(cell.items());
            columns.add(column);
        }

        return new AfterfuseGroup<>(items, columns, cells, taken.size(), false);
    }

    // ------------------------------------------------------------------ union-find

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a);
        int rb = find(parent, b);
        if (ra != rb) parent[Math.max(ra, rb)] = Math.min(ra, rb);
    }
}
