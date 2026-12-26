package net.nosam08.enchantmaxxing.aom.rules;

import java.util.Arrays;
import java.util.TreeSet;

import net.nosam08.enchantmaxxing.aom.actors.SolveQueue;

/**
 * The cheapest combine order under a set of {@link AnvilRules}, skipping every step the anvil would
 * refuse. Prices steps exactly like {@link net.nosam08.enchantmaxxing.aom.graph.AnvilPlan}: both work
 * penalties plus the right item's enchantments, and the result carries the larger penalty, grown once.
 *
 * <p>An order is the item plus a few books, each fused from single enchantments and then put on the
 * item. A book's penalty depends only on how many fuses deep it is (its height), so:
 * <ul>
 * <li>{@code fuse[h][s]} is the cheapest way to fuse the set s into one book of height h.</li>
 * <li>{@code apply[p][s]} is the cheapest way to have s on the item with it at the p-th penalty.</li>
 * </ul>
 * Anything both dearer and more penalized than an alternative is dropped on the way, since a lower
 * penalty never makes a later step cost more. No Minecraft classes, so it can be tested on its own.
 */
public final class AnvilRulesSolver {

    public record Result(String order, int cost) {}

    private static final long INF = Long.MAX_VALUE / 4;

    private final int[] value;
    private final String[] id;
    private final AnvilRules rules;
    private final int n, full;
    /** Total enchantment value of each set of enchantments. */
    private final int[] sum;
    /** Work penalty of a book of each height. */
    private final int[] penalty;

    private final long[][] fuse;
    /** How each fuse was made: its left half, and both halves' heights. */
    private final int[][] left;
    private final byte[][] left_height, right_height;

    private AnvilRulesSolver(int[] value, String[] id, AnvilRules rules) {
        this.value = value;
        this.id = id;
        this.rules = rules;
        this.n = value.length;
        this.full = (1 << n) - 1;
        this.sum = new int[full + 1];
        for (int s = 1; s <= full; s++) sum[s] = sum[s & (s - 1)] + value[Integer.numberOfTrailingZeros(s)];
        this.penalty = new int[n];
        for (int h = 1; h < n; h++) penalty[h] = rules.next(penalty[h - 1], 0);
        this.fuse = new long[n][full + 1];
        this.left = new int[n][full + 1];
        this.left_height = new byte[n][full + 1];
        this.right_height = new byte[n][full + 1];
    }

    /**
     * The cheapest order whose every step is allowed, or the cheapest one without the limit if there is
     * none.
     *
     * @param item_penalty the item's work penalty before the first step
     * @param value what each enchantment costs as the right item
     * @param id each enchantment's token in the order string, such as {@code minecraft:sharpness;5}
     */
    public static Result solve(int item_penalty, int[] value, String[] id, AnvilRules rules) {
        if (value.length == 0) return new Result("OBJ", 0);
        int start = Math.min(item_penalty, PenaltyGrowth.MAX);
        var solver = new AnvilRulesSolver(value, id, rules);
        solver.fuse_books();
        var result = solver.apply_books(start);
        return result != null ? result : solve(start, value, id, rules.without_limit());
    }

    private void fuse_books() {
        for (long[] row : fuse) Arrays.fill(row, INF);
        for (int i = 0; i < n; i++) fuse[0][1 << i] = 0;

        for (int h = 1; h < n; h++) {
            for (int s = 1; s <= full; s++) {
                SolveQueue.check();
                if (Integer.bitCount(s) <= h) continue; // h fuses deep takes at least h + 1 enchantments
                long best = INF; // a taller book is only worth it when it's cheaper than every shorter one
                for (int lower = 0; lower < h; lower++) best = Math.min(best, fuse[lower][s]);

                int low = s & -s, rest = s ^ low;
                for (int b = rest; b > 0; b = (b - 1) & rest) { // each split into two halves once
                    int a = s ^ b;
                    int right = sum[a] >= sum[b] ? b : a; // the lighter half goes on the right
                    for (int other = 0; other < h; other++) {
                        long step = (long) penalty[h - 1] + penalty[other] + sum[right];
                        if (rules.too_expensive(step)) break;
                        best = try_fuse(h, s, a, b, h - 1, other, right, step, best);
                        best = try_fuse(h, s, a, b, other, h - 1, right, step, best);
                    }
                }
            }
        }
    }

    private long try_fuse(int h, int s, int a, int b, int ha, int hb, int right, long step, long best) {
        long cost = fuse[ha][a] + fuse[hb][b] + step;
        if (cost >= best) return best;
        fuse[h][s] = cost;
        left[h][s] = s ^ right;
        left_height[h][s] = (byte) (right == b ? ha : hb);
        right_height[h][s] = (byte) (right == b ? hb : ha);
        return cost;
    }

    /** Puts books on the item, or returns null if every way there has a step that's Too Expensive. */
    private Result apply_books(int start) {
        // Every penalty the item can reach: its own or a book's, grown up to n times.
        var reachable = new TreeSet<Integer>();
        for (int uses = 0, own = start, book = 0; uses <= n; uses++) {
            reachable.add(own);
            reachable.add(book);
            own = rules.next(own, 0);
            book = rules.next(book, 0);
        }
        int[] item = reachable.stream().mapToInt(Integer::intValue).toArray();

        long[][] apply = new long[item.length][full + 1];
        for (long[] row : apply) Arrays.fill(row, INF);
        int[][] from = new int[item.length][full + 1], book = new int[item.length][full + 1];
        byte[][] height = new byte[item.length][full + 1];
        apply[Arrays.binarySearch(item, start)][0] = 0;

        for (int s = 0; s < full; s++) {
            long cheapest = INF; // among lower penalties
            for (int p = 0; p < item.length; p++) {
                SolveQueue.check();
                if (apply[p][s] >= cheapest) continue;
                cheapest = apply[p][s];
                int rest = full ^ s;
                for (int h = 0; h < n; h++) {
                    int next = Arrays.binarySearch(item, rules.next(item[p], penalty[h]));
                    if (next < 0) break; // taller than any book that's left could be
                    for (int b = rest; b > 0; b = (b - 1) & rest) {
                        if (fuse[h][b] >= INF) continue;
                        long step = (long) item[p] + penalty[h] + sum[b];
                        if (rules.too_expensive(step)) continue;
                        long cost = apply[p][s] + fuse[h][b] + step;
                        if (cost >= apply[next][s | b]) continue;
                        apply[next][s | b] = cost;
                        from[next][s | b] = p;
                        book[next][s | b] = b;
                        height[next][s | b] = (byte) h;
                    }
                }
            }
        }

        int end = 0; // the lowest final penalty wins ties
        for (int p = 1; p < item.length; p++) if (apply[p][full] < apply[end][full]) end = p;
        if (apply[end][full] >= INF) return null;

        // Walk back from the last book, building the order around the item.
        String before = "", after = "";
        for (int s = full, p = end; s > 0; ) {
            int b = book[p][s];
            before += "(";
            after = "," + book_order(b, height[p][s]) + ")" + after;
            p = from[p][s];
            s ^= b;
        }
        return new Result(before + "OBJ" + after, (int) Math.min(apply[end][full], Integer.MAX_VALUE));
    }

    /** Writes the book on s of height h as nested "(left,right)". */
    private String book_order(int s, int h) {
        if (h == 0) return id[Integer.numberOfTrailingZeros(s)];
        int a = left[h][s];
        return "(" + book_order(a, left_height[h][s]) + "," + book_order(s ^ a, right_height[h][s]) + ")";
    }
}
