package net.nosam08.enchantmaxxing.workspace.plan;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the cheapest anvil plan when the pieces already carry work penalty, for example a book
 * that was made by combining two others, an item that has been to the anvil before, or a book
 * from a trade or a chest.
 *
 * <p>It follows vanilla's anvil rules exactly:
 * <ul>
 * <li>An anvil use costs the left item's work penalty plus the right item's work penalty plus
 *     the levels for the right item's enchantments ({@link Piece#enchantCost()}).</li>
 * <li>What comes out has work penalty {@code max(left, right) * 2 + 1}.</li>
 * </ul>
 * Because of the {@code max}, a heavy book makes the object heavier too, so the order books go on
 * matters. The planner keeps, for every subset of pieces, every combination of (work penalty,
 * cost) that no other one beats on both, and joins them. That is about 3^n merges of short lists,
 * which is quick for the 10 or so pieces a build uses.
 *
 * <p>Survival refuses an anvil use that costs 40 levels or more. The planner first looks for a
 * plan with every step under 40, and only if none exists returns the cheapest plan, marked
 * {@link Plan#tooExpensive()}. Ties go to the plan that leaves the object with less work penalty.
 */
public final class WorkPenaltyPlanner {

    /** Vanilla survival refuses an anvil use at this many levels or more. */
    public static final int TOO_EXPENSIVE = 40;
    /** More pieces than this take too long to plan exactly. */
    public static final int MAX_PIECES = 14;

    private WorkPenaltyPlanner() {}

    /** Work penalty after one anvil use: {@code max(left, right) * 2 + 1}. */
    public static int combinePwp(int left, int right) {
        return Math.max(left, right) * 2 + 1;
    }

    /** Cheapest plan that puts every piece onto an object with work penalty {@code objectPwp}. */
    public static Plan solve(int objectPwp, List<Piece> pieces) {
        if (objectPwp < 0) throw new IllegalArgumentException("objectPwp must be >= 0");
        if (pieces.size() > MAX_PIECES) {
            throw new IllegalArgumentException("At most " + MAX_PIECES + " pieces can be planned, got " + pieces.size());
        }
        if (pieces.isEmpty()) return Plan.empty(objectPwp);

        Plan capped = solve(objectPwp, pieces, TOO_EXPENSIVE);
        if (capped != null) return capped;
        return solve(objectPwp, pieces, Integer.MAX_VALUE);
    }

    /** One entry of a Pareto front: a way to get somewhere with this work penalty and this cost. */
    private record Entry(int pwp, int cost, PlanNode node) {}

    /** Adds {@code e} to a front kept sorted by pwp, dropping anything it beats. */
    private static void offer(List<Entry> front, Entry e) {
        for (Entry f : front) {
            if (f.pwp <= e.pwp && f.cost <= e.cost) return; // already beaten or tied
        }
        front.removeIf(f -> e.pwp <= f.pwp && e.cost <= f.cost);
        int i = 0;
        while (i < front.size() && front.get(i).pwp < e.pwp) i++;
        front.add(i, e);
    }

    /** The cheapest plan whose every step costs less than {@code cap}, or null if there is none. */
    private static Plan solve(int objectPwp, List<Piece> pieces, int cap) {
        int n = pieces.size(), full = (1 << n) - 1;

        int[] enchants = new int[full + 1]; // enchantment cost of each subset, as one sacrifice
        for (int s = 1; s <= full; s++) {
            enchants[s] = enchants[s & (s - 1)] + pieces.get(Integer.numberOfTrailingZeros(s)).enchantCost();
        }

        // books[s]: ways to fuse exactly the pieces in s into one book, without the object.
        @SuppressWarnings("unchecked")
        List<Entry>[] books = new List[full + 1];
        for (int s = 1; s <= full; s++) {
            List<Entry> front = new ArrayList<>(2);
            books[s] = front;
            if ((s & (s - 1)) == 0) {
                int i = Integer.numberOfTrailingZeros(s);
                front.add(new Entry(pieces.get(i).pwp(), 0, PlanNode.leaf(i, pieces.get(i).pwp())));
                continue;
            }
            int low = s & -s, rest = s ^ low;
            for (int sub = rest; ; sub = (sub - 1) & rest) {
                int a = low | sub, b = s ^ a; // each unordered split {a, b} once
                if (b != 0) {
                    // The lighter set of enchantments is the sacrifice: only its enchantments are charged.
                    int t = enchants[a] >= enchants[b] ? a : b, sac = s ^ t;
                    for (Entry et : books[t]) {
                        for (Entry es : books[sac]) {
                            int step = et.pwp + es.pwp + enchants[sac];
                            if (step >= cap) continue;
                            int pwp = combinePwp(et.pwp, es.pwp);
                            offer(front, new Entry(pwp, et.cost + es.cost + step,
                                PlanNode.merge(et.node, es.node, pwp, step)));
                        }
                    }
                }
                if (sub == 0) break;
            }
        }

        // done[m]: ways to have applied exactly the pieces in m to the object.
        @SuppressWarnings("unchecked")
        List<Entry>[] done = new List[full + 1];
        for (int m = 0; m <= full; m++) done[m] = new ArrayList<>(2);
        done[0].add(new Entry(objectPwp, 0, PlanNode.leaf(PlanNode.OBJECT, objectPwp)));

        for (int m = 0; m < full; m++) {
            if (done[m].isEmpty()) continue;
            int left = full ^ m;
            for (int b = left; b > 0; b = (b - 1) & left) {
                for (Entry eo : done[m]) {
                    for (Entry eb : books[b]) {
                        int step = eo.pwp + eb.pwp + enchants[b];
                        if (step >= cap) continue;
                        int pwp = combinePwp(eo.pwp, eb.pwp);
                        offer(done[m | b], new Entry(pwp, eo.cost + eb.cost + step,
                            PlanNode.merge(eo.node, eb.node, pwp, step)));
                    }
                }
            }
        }

        Entry best = null;
        for (Entry e : done[full]) {
            if (best == null || e.cost < best.cost || (e.cost == best.cost && e.pwp < best.pwp)) best = e;
        }
        if (best == null) return null;
        return toPlan(best);
    }

    /** Flattens the tree into steps: for each book in the order it goes on, build it, then apply it. */
    private static Plan toPlan(Entry best) {
        List<PlanNode> applications = new ArrayList<>();
        PlanNode node = best.node;
        while (!node.isLeaf()) { // the object chain runs down the left side
            applications.add(0, node);
            node = node.target;
        }

        List<Step> steps = new ArrayList<>();
        boolean tooExpensive = false;
        int round = 0;
        for (PlanNode apply : applications) {
            round++;
            tooExpensive |= emitBook(apply.sacrifice, round, steps);
            boolean over = apply.stepCost >= TOO_EXPENSIVE;
            tooExpensive |= over;
            steps.add(new Step(steps.size() + 1, round, apply.target, apply.sacrifice, apply.stepCost, apply.pwp, true, over));
        }
        return new Plan(best.node, List.copyOf(steps), best.cost, best.pwp, tooExpensive);
    }

    /** Adds the merges that build {@code book}, deepest first. Returns true if any is too expensive. */
    private static boolean emitBook(PlanNode book, int round, List<Step> steps) {
        if (book.isLeaf()) return false;
        boolean over = emitBook(book.target, round, steps);
        over |= emitBook(book.sacrifice, round, steps);
        boolean here = book.stepCost >= TOO_EXPENSIVE;
        steps.add(new Step(steps.size() + 1, round, book.target, book.sacrifice, book.stepCost, book.pwp, false, here));
        return over || here;
    }
}
