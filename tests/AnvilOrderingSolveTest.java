import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.aom.ds.SimEnchantment;
import net.nosam08.enchantmaxxing.aom.ds.SimItem;
import net.nosam08.enchantmaxxing.aom.actors.*;

/**
 * Checks the anvil-ordering solver (the subset DP in {@link AnvilOrdering#solve}) against an
 * independent brute force, and checks that the order string it returns really costs what it claims.
 */
class AnvilOrderingSolveTest {

    // ---- helpers ---------------------------------------------------------------------------

    private static ArrayList<SimEnchantment> pool(int... costs) {
        var list = new ArrayList<SimEnchantment>();
        for (int i = 0; i < costs.length; i++) {
            list.add(new SimEnchantment(0, costs[i], "e" + i + ";1"));
        }
        return list;
    }

    /** Plain exhaustive search over the same moves as the solver, with no memo or canonical keys. */
    private static int bruteForce(int oPwp, List<int[]> pool) {
        if (pool.size() == 1) {
            int[] x = pool.get(0);
            return oPwp + x[0] + x[1];
        }
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < pool.size(); i++) {
            int[] x = pool.get(i);
            var rest = new ArrayList<>(pool);
            rest.remove(i);
            best = Math.min(best, oPwp + x[0] + x[1] + bruteForce(AnvilOrdering.adv(oPwp), rest));
        }
        for (int i = 0; i < pool.size(); i++) {
            for (int j = 0; j < pool.size(); j++) {
                if (i == j) continue;
                int[] a = pool.get(i), b = pool.get(j);
                var rest = new ArrayList<int[]>();
                for (int k = 0; k < pool.size(); k++) if (k != i && k != j) rest.add(pool.get(k));
                rest.add(new int[]{AnvilOrdering.adv(Math.max(a[0], b[0])), a[1] + b[1]});
                best = Math.min(best, a[0] + b[0] + b[1] + bruteForce(oPwp, rest));
            }
        }
        return best;
    }

    private static List<int[]> asPairs(List<SimEnchantment> e) {
        var out = new ArrayList<int[]>();
        for (var x : e) out.add(new int[]{x.pwp, x.cost});
        return out;
    }

    /** One step of the parsed order: a leaf (OBJ or an enchantment) or a combine of two parts. */
    private record Node(String leaf, Node left, Node right) {
        boolean isLeaf() { return leaf != null; }
    }

    /** Parses "(left,right)" nesting into a tree; leaves are OBJ or an "id;level" token. */
    private static Node parse(String order) {
        Deque<Node> stack = new ArrayDeque<>();
        var buffer = new StringBuilder();
        for (char c : order.toCharArray()) {
            if (c == '(') continue;
            if (c == ',' || c == ')') {
                if (buffer.length() > 0) {
                    stack.push(new Node(buffer.toString(), null, null));
                    buffer.setLength(0);
                }
                if (c == ')') {
                    Node right = stack.pop();
                    Node left = stack.pop();
                    stack.push(new Node(null, left, right));
                }
            } else {
                buffer.append(c);
            }
        }
        if (stack.isEmpty()) return new Node(buffer.toString(), null, null);
        assertEquals(1, stack.size(), "order string should reduce to one tree: " + order);
        return stack.pop();
    }

    /** {pwp, enchantment value, levels spent so far} for a subtree, using the solver's cost model. */
    private static int[] price(Node n, int objPwp, Map<String, SimEnchantment> byId, boolean vanillaObjectRule) {
        if (n.isLeaf()) {
            if (n.leaf().equals("OBJ")) return new int[]{objPwp, 0, 0};
            var e = byId.get(n.leaf());
            assertNotNull(e, "unknown leaf " + n.leaf());
            return new int[]{e.pwp, e.cost, 0};
        }
        int[] l = price(n.left(), objPwp, byId, vanillaObjectRule);
        int[] r = price(n.right(), objPwp, byId, vanillaObjectRule);
        boolean ontoObject = containsObj(n.left());
        int step = l[0] + r[0] + r[1];
        int pwp = (ontoObject && !vanillaObjectRule)
            ? AnvilOrdering.adv(l[0])                   // solver: object penalty only
            : AnvilOrdering.adv(Math.max(l[0], r[0]));  // vanilla: the higher of the two
        return new int[]{pwp, l[1] + r[1], l[2] + r[2] + step};
    }

    private static boolean containsObj(Node n) {
        if (n.isLeaf()) return n.leaf().equals("OBJ");
        return containsObj(n.left()) || containsObj(n.right());
    }

    private static int leafCount(Node n) {
        return n.isLeaf() ? 1 : leafCount(n.left()) + leafCount(n.right());
    }

    // ---- tests -----------------------------------------------------------------------------

    @Test
    void advIsTheVanillaPriorWorkPenaltyStep() {
        assertEquals(1, AnvilOrdering.adv(0));
        assertEquals(3, AnvilOrdering.adv(1));
        assertEquals(7, AnvilOrdering.adv(3));
        assertEquals(15, AnvilOrdering.adv(7));
        assertEquals(31, AnvilOrdering.adv(15));
    }

    @Test
    void emptyPoolCostsNothing() {
        var result = AnvilOrdering.solve(new SimItem(0, "OBJ"), new ArrayList<>());
        assertEquals("OBJ", result.getA());
        assertEquals(0, result.getB());
    }

    @Test
    void singleEnchantmentIsAppliedDirectly() {
        var result = AnvilOrdering.solve(new SimItem(3, "OBJ"), pool(5));
        assertEquals("(OBJ,e0;1)", result.getA());
        assertEquals(3 + 0 + 5, result.getB());
    }

    @Test
    void twoEnchantmentsAreAppliedOneAfterTheOther() {
        var result = AnvilOrdering.solve(new SimItem(0, "OBJ"), pool(2, 4));
        // Applying both straight on: 0+2, then 1+4. Merging them first would cost 1 more.
        assertEquals(7, result.getB());
        assertTrue(result.getA().equals("((OBJ,e0;1),e1;1)") || result.getA().equals("((OBJ,e1;1),e0;1)"),
            result.getA());
    }

    @Test
    void solverMatchesBruteForceOnRandomPools() {
        var rng = new Random(107);
        for (int round = 0; round < 300; round++) {
            int n = 1 + rng.nextInt(6);
            var e = new ArrayList<SimEnchantment>();
            for (int i = 0; i < n; i++) {
                // Books start with no work penalty: that's what request() passes, and the subset DP
                // only models fresh books.
                e.add(new SimEnchantment(0, 1 + rng.nextInt(8), "e" + i + ";1"));
            }
            int objPwp = new int[]{0, 1, 3, 7}[rng.nextInt(4)];

            var result = AnvilOrdering.solve(new SimItem(objPwp, "OBJ"), e);
            assertEquals(bruteForce(objPwp, asPairs(e)), result.getB(),
                "round " + round + " objPwp=" + objPwp + " pool=" + describe(e));
        }
    }

    @Test
    void orderStringCostsWhatTheSolverReports() {
        var rng = new Random(2026);
        for (int round = 0; round < 300; round++) {
            int n = 1 + rng.nextInt(6);
            var e = new ArrayList<SimEnchantment>();
            Map<String, SimEnchantment> byId = new HashMap<>();
            for (int i = 0; i < n; i++) {
                var x = new SimEnchantment(0, 1 + rng.nextInt(9), "minecraft:e" + i + ";" + (1 + rng.nextInt(5)));
                e.add(x);
                byId.put(x.identifier, x);
            }
            int objPwp = new int[]{0, 1, 3}[rng.nextInt(3)];

            var result = AnvilOrdering.solve(new SimItem(objPwp, "OBJ"), e);
            Node tree = parse(result.getA());

            assertEquals(n + 1, leafCount(tree), "every enchantment and the item appear once: " + result.getA());
            assertTrue(containsObj(tree.left()) || tree.isLeaf(), "the item ends up as the final target");
            assertEquals(result.getB(), price(tree, objPwp, byId, false)[2],
                "round " + round + " order " + result.getA());
        }
    }

    @Test
    void solveDoesNotMutateItsInputs() {
        var o = new SimItem(1, "OBJ");
        var e = pool(3, 1, 4, 1, 5);
        var before = describe(e);
        AnvilOrdering.solve(o, e);
        assertEquals(1, o.pwp);
        assertEquals(5, e.size());
        assertEquals(before, describe(e));
    }

    @Test
    void costDoesNotDependOnInputOrder() {
        var e = pool(6, 1, 3, 8, 2);
        int expected = AnvilOrdering.solve(new SimItem(0, "OBJ"), e).getB();
        var rng = new Random(5);
        for (int i = 0; i < 20; i++) {
            var shuffled = new ArrayList<>(e);
            Collections.shuffle(shuffled, rng);
            assertEquals(expected, AnvilOrdering.solve(new SimItem(0, "OBJ"), shuffled).getB());
        }
    }

    @Test
    void largeProfileSolvesQuickly() {
        // A fully-maxed netherite sword is ~7 enchantments; give it headroom.
        var e = pool(5, 3, 3, 2, 2, 3, 1, 4);
        long start = System.nanoTime();
        var result = AnvilOrdering.solve(new SimItem(0, "OBJ"), e);
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(result.getB() > 0);
        assertTrue(ms < 20_000, "8 enchantments took " + ms + " ms");
    }

    /**
     * Known bug, found while writing these tests (issue #107). In vanilla, any anvil combine gives
     * the result a work penalty of adv(max(left, right)). The solver uses adv(item) when a book is
     * put onto the item, so after a merged book (penalty 1) goes onto a fresh item it thinks the
     * item's penalty is 1 when the game makes it 3. For four level-1 books of cost 1 it reports 9
     * levels, but its own order costs 11 in game. Enable this once the solver is fixed.
     */
    @Test
    @Disabled("Known bug: solver ignores the book's work penalty when combining onto the item")
    void reportedCostMatchesVanillaAnvilRules() {
        var e = pool(1, 1, 1, 1);
        Map<String, SimEnchantment> byId = new HashMap<>();
        for (var x : e) byId.put(x.identifier, x);
        var result = AnvilOrdering.solve(new SimItem(0, "OBJ"), e);
        assertEquals(result.getB(), price(parse(result.getA()), 0, byId, true)[2], result.getA());
    }

    private static String describe(List<SimEnchantment> e) {
        var sb = new StringBuilder();
        for (var x : e) sb.append('[').append(x.identifier).append(' ').append(x.pwp).append(' ').append(x.cost).append(']');
        return sb.toString();
    }
}
