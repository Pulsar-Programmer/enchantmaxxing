package net.nosam08.enchantmaxxing.workspace.plan;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides which of the books and gear you already own to use for a build, which enchantments
 * you still have to get, and the cheapest plan for the lot.
 *
 * <p>An owned piece is used only if it holds at least one needed enchantment at the needed level
 * or higher, and no two used pieces cover the same enchantment. Among the choices that leave the
 * fewest enchantments still to get, the one with the cheapest plan wins, because a book you
 * already have beats a trip to get another one.
 */
public final class Coverage {

    private Coverage() {}

    /** An enchantment the build still needs, and what a fresh book of it costs as a sacrifice. */
    public record Need(String id, int level, int bookCost) {}

    /**
     * Something you own that could go into the plan.
     *
     * @param key         a label for it, such as its workspace slot
     * @param enchants    every enchantment it holds, id to level
     * @param pwp         its work penalty
     * @param enchantCost levels its enchantments add when it is the sacrifice
     * @param usable      false when it can't go on the object at all (it clashes or is the wrong kind)
     */
    public record Owned(String key, Map<String, Integer> enchants, int pwp, int enchantCost, boolean usable) {}

    /** Where a planned piece comes from: an owned piece (by index) or a fresh book for a need. */
    public record Source(boolean owned, int index) {}

    /** An owned piece holding a needed enchantment, but below the needed level. */
    public record Partial(int owned, String id, int has, int needs) {}

    /**
     * @param used    indexes into the owned list that the plan uses
     * @param missing enchantments still to get, as fresh books
     * @param pieces  the planner's input, owned pieces first
     * @param sources for each piece, where it comes from
     * @param plan    the cheapest plan, or null when there are too many pieces to plan
     * @param partials  owned pieces that hold a needed enchantment at too low a level
     */
    public record Result(List<Integer> used, List<Need> missing, List<Piece> pieces, List<Source> sources,
                         Plan plan, List<Partial> partials) {}

    /** Most owned-piece choices that get a full plan worked out. */
    private static final int MAX_EVALUATED = 64;

    public static Result choose(int objectPwp, List<Need> needs, List<Owned> owned) {
        Map<String, Need> byId = new LinkedHashMap<>();
        for (Need need : needs) byId.put(need.id(), need);

        // Which needs each owned piece fully covers, and which it only nearly covers.
        List<Integer> useful = new ArrayList<>();
        List<Set<String>> covers = new ArrayList<>();
        List<Partial> partials = new ArrayList<>();
        for (int i = 0; i < owned.size(); i++) {
            Owned o = owned.get(i);
            if (!o.usable()) continue;
            Set<String> c = new java.util.LinkedHashSet<>();
            for (var e : o.enchants().entrySet()) {
                Need need = byId.get(e.getKey());
                if (need == null) continue;
                if (e.getValue() >= need.level()) c.add(e.getKey());
                else partials.add(new Partial(i, e.getKey(), e.getValue(), need.level()));
            }
            if (!c.isEmpty()) {
                useful.add(i);
                covers.add(c);
            }
        }

        // Every choice of non-overlapping useful pieces that can't take another one.
        List<List<Integer>> choices = new ArrayList<>();
        pick(0, useful, covers, new ArrayList<>(), new java.util.HashSet<>(), choices);

        int bestCovered = -1;
        for (List<Integer> c : choices) bestCovered = Math.max(bestCovered, covered(c, useful, covers));

        Result best = null;
        int evaluated = 0;
        for (List<Integer> c : choices) {
            if (covered(c, useful, covers) != bestCovered) continue;
            if (evaluated++ >= MAX_EVALUATED) break;
            Result r = build(objectPwp, needs, owned, c, useful, covers, partials);
            if (best == null || better(r, best)) best = r;
        }
        return best;
    }

    private static boolean better(Result a, Result b) {
        if (a.plan() == null) return false;
        if (b.plan() == null) return true;
        if (a.plan().tooExpensive() != b.plan().tooExpensive()) return !a.plan().tooExpensive();
        if (a.plan().totalCost() != b.plan().totalCost()) return a.plan().totalCost() < b.plan().totalCost();
        return a.plan().finalPwp() < b.plan().finalPwp();
    }

    private static int covered(List<Integer> choice, List<Integer> useful, List<Set<String>> covers) {
        int n = 0;
        for (int u : choice) n += covers.get(u).size();
        return n;
    }

    /** Depth-first search over the useful pieces, in their order. {@code choice} holds positions in {@code useful}. */
    private static void pick(int at, List<Integer> useful, List<Set<String>> covers, List<Integer> choice,
                             Set<String> taken, List<List<Integer>> out) {
        if (out.size() >= 4096) return;
        if (at == useful.size()) {
            // Keep only choices that can't take another piece.
            for (int u = 0; u < useful.size(); u++) {
                if (!choice.contains(u) && java.util.Collections.disjoint(covers.get(u), taken)) return;
            }
            out.add(new ArrayList<>(choice));
            return;
        }
        Set<String> c = covers.get(at);
        if (java.util.Collections.disjoint(c, taken)) {
            choice.add(at);
            taken.addAll(c);
            pick(at + 1, useful, covers, choice, taken, out);
            taken.removeAll(c);
            choice.remove(choice.size() - 1);
        }
        pick(at + 1, useful, covers, choice, taken, out);
    }

    private static Result build(int objectPwp, List<Need> needs, List<Owned> owned, List<Integer> choice,
                                List<Integer> useful, List<Set<String>> covers, List<Partial> partials) {
        List<Integer> used = new ArrayList<>();
        Set<String> got = new java.util.HashSet<>();
        List<Piece> pieces = new ArrayList<>();
        List<Source> sources = new ArrayList<>();
        for (int u : choice) {
            int index = useful.get(u);
            Owned o = owned.get(index);
            used.add(index);
            got.addAll(covers.get(u));
            pieces.add(new Piece(o.key(), o.pwp(), o.enchantCost()));
            sources.add(new Source(true, index));
        }
        List<Need> missing = new ArrayList<>();
        for (int i = 0; i < needs.size(); i++) {
            Need need = needs.get(i);
            if (got.contains(need.id())) continue;
            missing.add(need);
            pieces.add(Piece.fresh(need.id(), need.bookCost()));
            sources.add(new Source(false, i));
        }
        // A short owned piece that ended up unused for that enchantment is still worth a note.
        List<Partial> stillPartial = partials.stream().filter(s -> !got.contains(s.id())).toList();
        Plan plan = pieces.size() > WorkPenaltyPlanner.MAX_PIECES ? null : WorkPenaltyPlanner.solve(objectPwp, pieces);
        return new Result(List.copyOf(used), List.copyOf(missing), List.copyOf(pieces), List.copyOf(sources), plan, stillPartial);
    }
}
