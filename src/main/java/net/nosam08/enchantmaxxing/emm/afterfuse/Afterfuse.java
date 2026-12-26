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
 * <h2>Folding</h2>
 * Bucket counts multiply: nine interchangeable enchantments of one kind and six of another already make 54,
 * and most of them end up split. Enchantments that clash with each other and with exactly the same others can
 * instead be folded into a single cell, a <em>choice</em>, drawn as small columns side by side. Both ways are
 * laid out and the one that draws the fewest extra buttons wins, so adding or hiding one enchantment (a curse,
 * say) never flips a tidy group into a split one. On a tie every bucket keeps its own column.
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
 * combinations can be picked, or which enchantments share a column.
 */
public final class Afterfuse {

    /**
     * The most buckets that are laid out one by one. Counts can double with each enchantment, so past this a
     * group is always folded, and shown as a selection if that isn't enough (see {@link #coveringSets}).
     * There is no size past which a group is not drawn as a grid.
     */
    public static final int MAX_LISTED = 64;
    /** Column counts up to this are ordered by an exact search; larger ones by a local search. */
    public static final int EXACT_ORDER_LIMIT = 14;
    /** How many different first columns the local search tries. */
    private static final int SEARCH_STARTS = 16;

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

        List<List<Integer>> alone = new ArrayList<>();
        for (int i = 0; i < n; i++) alone.add(List.of(i));
        AfterfuseGroup<T> listed = grid(items, alone, conflict, false);
        if (listed != null && listed.contiguous()) return listed;

        List<List<Integer>> twins = choices(conflict);
        if (listed != null && twins.size() == n) return listed;
        AfterfuseGroup<T> folded = grid(items, twins, conflict, true);
        return listed != null && listed.extraButtons() <= folded.extraButtons() ? listed : folded;
    }

    /**
     * Lays out a group with the given choices as its cells. With too many buckets to list, returns
     * {@code null}, or a selection of them if {@code always}.
     */
    private static <T> AfterfuseGroup<T> grid(List<T> items, List<List<Integer>> members, boolean[][] conflict, boolean always) {
        int m = members.size();
        List<List<T>> choices = new ArrayList<>();
        int[] weights = new int[m];
        boolean[][] between = new boolean[m][m];
        for (int a = 0; a < m; a++) {
            choices.add(members.get(a).stream().<T>map(items::get).toList());
            weights[a] = members.get(a).size();
            for (int b = 0; b < m; b++) between[a][b] = a != b && conflict[members.get(a).get(0)][members.get(b).get(0)];
        }

        List<BitSet> buckets = maximalCompatibleSets(between, MAX_LISTED);
        boolean partial = buckets == null;
        if (partial && !always) return null;
        if (partial) buckets = coveringSets(between);

        List<BitSet> ordered = new ArrayList<>();
        for (int c : orderColumns(buckets, weights)) ordered.add(buckets.get(c));
        return layout(items, choices, ordered, partial);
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

    /**
     * A selection of the largest compatible sets, for groups with too many to list: enough that every item
     * is shown and any two compatible items meet in at least one set. Conflicts are between pairs, so two
     * items share a column exactly when they work together, just as if every set were there. Each set is
     * grown greedily towards the pairs not shown yet.
     */
    public static List<BitSet> coveringSets(boolean[][] conflict) {
        int n = conflict.length;
        BitSet[] missing = new BitSet[n];
        for (int i = 0; i < n; i++) {
            missing[i] = new BitSet(n);
            for (int j = 0; j < n; j++) if (!conflict[i][j]) missing[i].set(j); // Includes i itself.
        }
        List<BitSet> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            while (!missing[i].isEmpty()) {
                BitSet set = new BitSet(n);
                BitSet open = new BitSet(n);
                open.set(0, n);
                int next = i;
                while (next >= 0) {
                    set.set(next);
                    open.clear(next);
                    for (int j = 0; j < n; j++) if (conflict[next][j]) open.clear(j);
                    next = -1;
                    int best = -1;
                    for (int j = open.nextSetBit(0); j >= 0; j = open.nextSetBit(j + 1)) {
                        BitSet gain = (BitSet) missing[j].clone();
                        gain.and(set);
                        // The first partner must be new to i, so every round shows at least one more pair.
                        int score = gain.cardinality() + (gain.get(i) ? n : 0);
                        if (score > best) {
                            best = score;
                            next = j;
                        }
                    }
                }
                for (int a = set.nextSetBit(0); a >= 0; a = set.nextSetBit(a + 1)) missing[a].andNot(set);
                out.add(set);
            }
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
     * columns that hold it, times its weight. The smallest possible value is the sum of the weights, reached
     * exactly when every item's columns are side by side.
     */
    public static int segments(List<BitSet> columns, int[] order, int[] weights) {
        int total = 0;
        BitSet previous = new BitSet();
        for (int c : order) {
            BitSet fresh = (BitSet) columns.get(c).clone();
            fresh.andNot(previous);
            total += weigh(fresh, weights);
            previous = columns.get(c);
        }
        return total;
    }

    private static int weigh(BitSet set, int[] weights) {
        return set.stream().map(i -> weights[i]).sum();
    }

    /**
     * The column order with the fewest buttons, where item {@code i} draws {@code weights[i]} of them. Adding
     * column {@code j} after column {@code i} starts new buttons for every item in {@code j} but not in
     * {@code i}, so this is a shortest Hamiltonian path with those costs: solved exactly (Held–Karp) for up to
     * {@value #EXACT_ORDER_LIMIT} columns, and by a few nearest-neighbour starts plus 2-opt and move
     * improvements beyond that. The same columns always give the same order.
     */
    public static int[] orderColumns(List<BitSet> columns, int[] weights) {
        int k = columns.size();
        if (k <= 1) return k == 0 ? new int[0] : new int[] {0};

        int[][] cost = new int[k][k];
        int[] first = new int[k];
        for (int j = 0; j < k; j++) {
            first[j] = weigh(columns.get(j), weights);
            for (int i = 0; i < k; i++) {
                BitSet fresh = (BitSet) columns.get(j).clone();
                fresh.andNot(columns.get(i));
                cost[i][j] = weigh(fresh, weights);
            }
        }

        int[] order = k <= EXACT_ORDER_LIMIT ? exactOrder(cost, first) : heuristicOrder(columns, cost, weights);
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

    private static int[] heuristicOrder(List<BitSet> columns, int[][] cost, int[] weights) {
        int k = columns.size();
        int[] best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int s = 0; s < Math.min(k, SEARCH_STARTS); s++) {
            int start = s * k / Math.min(k, SEARCH_STARTS);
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
            improve(columns, order, weights);
            int score = segments(columns, order, weights);
            if (score < bestScore) {
                bestScore = score;
                best = order;
            }
        }
        return best;
    }

    /**
     * 2-opt (reverse a stretch) and move (lift one column elsewhere) until neither helps. Twice the number of
     * buttons is the number of items that start or stop between neighbouring columns, counting an empty
     * column at either end, so a change only has to look at the neighbours it touches.
     */
    private static void improve(List<BitSet> columns, int[] order, int[] weights) {
        int k = order.length;
        int[][] apart = new int[k + 1][k + 1];
        for (int a = 0; a <= k; a++) {
            for (int b = 0; b <= k; b++) {
                BitSet diff = a == k ? new BitSet() : (BitSet) columns.get(a).clone();
                if (b < k) diff.xor(columns.get(b));
                apart[a][b] = weigh(diff, weights);
            }
        }
        boolean better = true;
        while (better) {
            better = false;
            for (int i = 0; i < k - 1; i++) {
                for (int j = i + 1; j < k; j++) {
                    int before = i == 0 ? k : order[i - 1];
                    int after = j == k - 1 ? k : order[j + 1];
                    if (apart[before][order[j]] + apart[order[i]][after] < apart[before][order[i]] + apart[order[j]][after]) {
                        reverse(order, i, j);
                        better = true;
                    }
                }
            }
            for (int i = 0; i < k; i++) {
                int v = order[i];
                int before = i == 0 ? k : order[i - 1];
                int after = i == k - 1 ? k : order[i + 1];
                int saved = apart[before][v] + apart[v][after] - apart[before][after];
                for (int j = 0; j < k; j++) {
                    if (i == j) continue;
                    // Moving to j puts v between the columns that end up on either side of it.
                    int left = j > i ? order[j] : j == 0 ? k : order[j - 1];
                    int right = j < i ? order[j] : j == k - 1 ? k : order[j + 1];
                    if (apart[left][v] + apart[v][right] - apart[left][right] < saved) {
                        System.arraycopy(move(order, i, j), 0, order, 0, k);
                        better = true;
                        break;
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
    static <T> AfterfuseGroup<T> layout(List<T> items, List<List<T>> choices, List<BitSet> ordered, boolean partial) {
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

        return new AfterfuseGroup<>(items, columns, cells, taken.size(), partial);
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
