import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.workspace.plan.Piece;
import net.nosam08.enchantmaxxing.workspace.plan.Plan;
import net.nosam08.enchantmaxxing.workspace.plan.PlanNode;
import net.nosam08.enchantmaxxing.workspace.plan.Step;
import net.nosam08.enchantmaxxing.workspace.plan.WorkPenaltyPlanner;

/** The workspace planner, checked against a search over every possible anvil order. */
class WorkPenaltyPlannerTest {

    // ------------------------------------------------------------ brute force

    /** A thing on the table: its work penalty, enchantment cost as a sacrifice, and whether it's the object. */
    private record Thing(int pwp, int cost, boolean object) {}

    /** Cheapest way to combine everything into the object with vanilla's rules, every step under cap. */
    private static int brute(List<Thing> things, int cap, Map<String, Integer> memo) {
        if (things.size() == 1) return things.get(0).object() ? 0 : Integer.MAX_VALUE;
        List<String> keys = new ArrayList<>();
        for (Thing t : things) keys.add(t.pwp() + "/" + t.cost() + "/" + t.object());
        keys.sort(null);
        String key = cap + "|" + String.join(",", keys);
        Integer known = memo.get(key);
        if (known != null) return known;

        int best = Integer.MAX_VALUE;
        for (int i = 0; i < things.size(); i++) {
            for (int j = 0; j < things.size(); j++) {
                if (i == j) continue;
                Thing t = things.get(i), s = things.get(j);
                if (s.object()) continue; // the object never goes in the right slot
                int step = t.pwp() + s.pwp() + s.cost();
                if (step >= cap) continue;
                List<Thing> next = new ArrayList<>();
                for (int k = 0; k < things.size(); k++) if (k != i && k != j) next.add(things.get(k));
                next.add(new Thing(Math.max(t.pwp(), s.pwp()) * 2 + 1, t.cost() + s.cost(), t.object()));
                int rest = brute(next, cap, memo);
                if (rest != Integer.MAX_VALUE) best = Math.min(best, step + rest);
            }
        }
        memo.put(key, best);
        return best;
    }

    private static int brute(int objectPwp, List<Piece> pieces, int cap) {
        List<Thing> things = new ArrayList<>();
        things.add(new Thing(objectPwp, 0, true));
        for (Piece p : pieces) things.add(new Thing(p.pwp(), p.enchantCost(), false));
        return brute(things, cap, new HashMap<>());
    }

    // ------------------------------------------------------------ replaying a plan

    /** Replays the steps with vanilla's rules and checks every number the plan reports. */
    private static void assertConsistent(int objectPwp, List<Piece> pieces, Plan plan) {
        int[] used = new int[pieces.size()];
        int total = 0;
        boolean over = false;
        for (Step step : plan.steps()) {
            int expected = step.target().pwp + step.sacrifice().pwp + enchants(step.sacrifice(), pieces);
            assertEquals(expected, step.cost(), "step " + step.number() + " cost");
            assertEquals(WorkPenaltyPlanner.combinePwp(step.target().pwp, step.sacrifice().pwp), step.resultPwp());
            assertFalse(step.sacrifice().holdsObject(), "the object went in the right slot");
            assertEquals(step.target().holdsObject(), step.ontoObject());
            assertEquals(step.cost() >= WorkPenaltyPlanner.TOO_EXPENSIVE, step.tooExpensive());
            total += step.cost();
            over |= step.tooExpensive();
        }
        count(plan.root(), used);
        for (int i = 0; i < used.length; i++) assertEquals(1, used[i], "piece " + i + " used once");
        assertEquals(total, plan.totalCost());
        assertEquals(over, plan.tooExpensive());
        assertEquals(plan.root().pwp, plan.finalPwp());
        assertTrue(plan.root().holdsObject());
        // Steps come in an order you can actually do: both inputs exist before each step.
        List<PlanNode> made = new ArrayList<>();
        for (Step step : plan.steps()) {
            for (PlanNode input : List.of(step.target(), step.sacrifice())) {
                if (!input.isLeaf()) assertTrue(made.stream().anyMatch(m -> m == input), "input made earlier");
            }
            made.add(parent(plan.root(), step.target(), step.sacrifice()));
        }
    }

    private static PlanNode parent(PlanNode node, PlanNode target, PlanNode sacrifice) {
        if (node.isLeaf()) return null;
        if (node.target == target && node.sacrifice == sacrifice) return node;
        PlanNode found = parent(node.target, target, sacrifice);
        return found != null ? found : parent(node.sacrifice, target, sacrifice);
    }

    private static int enchants(PlanNode node, List<Piece> pieces) {
        if (node.isLeaf()) return node.piece == PlanNode.OBJECT ? 0 : pieces.get(node.piece).enchantCost();
        return enchants(node.target, pieces) + enchants(node.sacrifice, pieces);
    }

    private static void count(PlanNode node, int[] used) {
        if (node.isLeaf()) {
            if (node.piece != PlanNode.OBJECT) used[node.piece]++;
            return;
        }
        count(node.target, used);
        count(node.sacrifice, used);
    }

    // ------------------------------------------------------------ tests

    @Test
    void nothingToDo() {
        Plan plan = WorkPenaltyPlanner.solve(3, List.of());
        assertEquals(0, plan.totalCost());
        assertEquals(3, plan.finalPwp());
        assertTrue(plan.steps().isEmpty());
    }

    @Test
    void oneFreshBookOnABlankItem() {
        Plan plan = WorkPenaltyPlanner.solve(0, List.of(Piece.fresh("sharpness", 5)));
        assertEquals(5, plan.totalCost());
        assertEquals(1, plan.finalPwp());
        assertEquals(1, plan.steps().size());
    }

    @Test
    void aHeavyBookMakesTheObjectHeavyToo() {
        // A book with work penalty 3 onto a blank item: 0 + 3 + 2 levels, and the item ends at 7, not 1.
        Plan plan = WorkPenaltyPlanner.solve(0, List.of(new Piece("combined", 3, 2)));
        assertEquals(5, plan.totalCost());
        assertEquals(7, plan.finalPwp());
    }

    @Test
    void fourCheapBooksCostWhatVanillaCharges() {
        // The case PR #123's tests flagged: four books of cost 1. The Y menu's solver says 9, but vanilla charges at least 10.
        List<Piece> books = List.of(Piece.fresh("a", 1), Piece.fresh("b", 1), Piece.fresh("c", 1), Piece.fresh("d", 1));
        Plan plan = WorkPenaltyPlanner.solve(0, books);
        assertEquals(brute(0, books, Integer.MAX_VALUE), plan.totalCost());
        assertConsistent(0, books, plan);
    }

    @Test
    void matchesBruteForceOnRandomPools() {
        Random random = new Random(86);
        int[] pwps = {0, 0, 0, 1, 3, 7};
        for (int round = 0; round < 400; round++) {
            int n = 1 + random.nextInt(5);
            int objectPwp = pwps[random.nextInt(pwps.length)];
            List<Piece> pieces = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                pieces.add(new Piece("p" + i, pwps[random.nextInt(pwps.length)], 1 + random.nextInt(8)));
            }
            Plan plan = WorkPenaltyPlanner.solve(objectPwp, pieces);
            int capped = brute(objectPwp, pieces, WorkPenaltyPlanner.TOO_EXPENSIVE);
            int expected = capped != Integer.MAX_VALUE ? capped : brute(objectPwp, pieces, Integer.MAX_VALUE);
            assertEquals(expected, plan.totalCost(), "pool " + pieces + " on object pwp " + objectPwp);
            assertEquals(capped == Integer.MAX_VALUE, plan.tooExpensive());
            assertConsistent(objectPwp, pieces, plan);
        }
    }

    @Test
    void avoidsTooExpensiveStepsWhenItCan() {
        // Four heavy books: the cheapest order overall may have a 40+ step; a survival-safe one must be found.
        List<Piece> books = List.of(Piece.fresh("a", 16), Piece.fresh("b", 16), Piece.fresh("c", 14), Piece.fresh("d", 12));
        Plan plan = WorkPenaltyPlanner.solve(0, books);
        int capped = brute(0, books, WorkPenaltyPlanner.TOO_EXPENSIVE);
        assertNotEquals(Integer.MAX_VALUE, capped);
        assertFalse(plan.tooExpensive());
        assertEquals(capped, plan.totalCost());
        assertConsistent(0, books, plan);
    }

    @Test
    void marksPlansThatCantAvoidTooExpensive() {
        Plan plan = WorkPenaltyPlanner.solve(31, List.of(Piece.fresh("a", 10)));
        assertTrue(plan.tooExpensive());
        assertEquals(41, plan.totalCost());
        assertTrue(plan.steps().get(0).tooExpensive());
    }

    @Test
    void stepsAreGroupedIntoRoundsEndingOnTheObject() {
        List<Piece> books = new ArrayList<>();
        for (int i = 0; i < 6; i++) books.add(Piece.fresh("b" + i, 2 + i));
        Plan plan = WorkPenaltyPlanner.solve(0, books);
        int round = 0;
        for (int i = 0; i < plan.steps().size(); i++) {
            Step step = plan.steps().get(i);
            assertEquals(i + 1, step.number());
            assertTrue(step.round() == round || step.round() == round + 1);
            if (step.round() != round) {
                round = step.round();
                assertTrue(i == 0 || plan.steps().get(i - 1).ontoObject(), "a round ends by applying to the object");
            }
        }
        assertTrue(plan.steps().get(plan.steps().size() - 1).ontoObject());
    }

    @Test
    void eightBooksPlanQuickly() {
        List<Piece> books = new ArrayList<>();
        for (int i = 0; i < 8; i++) books.add(new Piece("b" + i, i % 3 == 0 ? 1 : 0, 1 + i));
        long start = System.nanoTime();
        Plan plan = WorkPenaltyPlanner.solve(1, books);
        assertTrue((System.nanoTime() - start) / 1_000_000 < 2000, "took too long");
        assertConsistent(1, books, plan);
    }

    @Test
    void orderStringUsesTheModsFormat() {
        Plan plan = WorkPenaltyPlanner.solve(0, List.of(Piece.fresh("minecraft:sharpness;5", 5)));
        assertEquals("(OBJ,minecraft:sharpness;5)", plan.orderString(i -> "minecraft:sharpness;5"));
    }

    @Test
    void rejectsTooManyPieces() {
        List<Piece> many = new ArrayList<>();
        for (int i = 0; i <= WorkPenaltyPlanner.MAX_PIECES; i++) many.add(Piece.fresh("x" + i, 1));
        assertThrows(IllegalArgumentException.class, () -> WorkPenaltyPlanner.solve(0, many));
    }
}
