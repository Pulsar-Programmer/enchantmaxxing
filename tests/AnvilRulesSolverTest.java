import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.aom.graph.AnvilPlan;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRules;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRulesSolver;
import net.nosam08.enchantmaxxing.aom.rules.PenaltyGrowth;

/** The Labs "Anvil Rules" solver, checked against trying every order and against the prices the graph shows. */
class AnvilRulesSolverTest {

    private static final int NONE = Integer.MAX_VALUE;

    /** The cheapest way to finish the build by trying every move, or NONE. Books are {penalty, value}. */
    private static int bruteForce(int item, List<int[]> books, AnvilRules rules) {
        if (books.isEmpty()) return 0;
        int best = NONE;
        for (int i = 0; i < books.size(); i++) {
            int[] b = books.get(i);
            var rest = new ArrayList<>(books);
            rest.remove(i);
            int step = item + b[0] + b[1];
            if (!refused(step, rules)) best = Math.min(best, add(step, bruteForce(grow(item, b[0], rules), rest, rules)));

            for (int j = 0; j < rest.size(); j++) { // fuse b, on the right, into another book
                int[] a = rest.get(j);
                int fuse = a[0] + b[0] + b[1];
                if (refused(fuse, rules)) continue;
                var fused = new ArrayList<>(rest);
                fused.set(j, new int[]{grow(a[0], b[0], rules), a[1] + b[1]});
                best = Math.min(best, add(fuse, bruteForce(item, fused, rules)));
            }
        }
        return best;
    }

    // The rules written out again, so a mistake in AnvilRules can't agree with itself.

    private static boolean refused(int step, AnvilRules rules) {
        return rules.limit() != 0 && step >= rules.limit();
    }

    private static int grow(int left, int right, AnvilRules rules) {
        int larger = Math.max(left, right);
        return switch (rules.growth()) {
            case DOUBLES -> larger * 2 + 1;
            case ADDS_ONE -> larger + 1;
            case NEVER -> larger;
        };
    }

    private static int add(int step, int after) {
        return after == NONE ? NONE : step + after;
    }

    private static List<int[]> books(int[] value) {
        return Arrays.stream(value).mapToObj(v -> new int[]{0, v}).toList();
    }

    private static String[] ids(int n) {
        var id = new String[n];
        for (int i = 0; i < n; i++) id[i] = "e;" + i;
        return id;
    }

    private static AnvilRulesSolver.Result solve(int item, int[] value, AnvilRules rules) {
        return AnvilRulesSolver.solve(item, value, ids(value.length), rules);
    }

    /** The order as the graph prices it. */
    private static AnvilPlan plan(AnvilRulesSolver.Result result, int item, int[] value, AnvilRules rules) {
        return AnvilPlan.parse(result.order(), item, token -> value[Integer.parseInt(token.substring(2))], rules);
    }

    @Test
    void findsTheCheapestAllowedOrder() {
        var random = new Random(141);
        int allowed = 0, impossible = 0;
        for (int round = 0; round < 1500; round++) {
            int[] value = random.ints(1 + random.nextInt(5), 1, 13).toArray();
            int item = new int[]{0, 1, 3, 5, 7, 15}[random.nextInt(6)];
            var rules = new AnvilRules(new int[]{0, 40, 25, 15}[random.nextInt(4)],
                PenaltyGrowth.values()[random.nextInt(3)]);
            var result = solve(item, value, rules);
            var plan = plan(result, item, value, rules);
            String where = "item " + item + ", books " + Arrays.toString(value) + ", " + rules + ": " + result;

            assertEquals(plan.total(), result.cost(), "the graph shows the same cost, " + where);
            assertEquals(value.length + 1, plan.leaves.size(), where);
            assertEquals(value.length + 1, plan.leaves.stream().map(leaf -> leaf.token).distinct().count(), where);

            int expected = bruteForce(item, books(value), rules);
            if (expected != NONE) {
                assertEquals(expected, result.cost(), where);
                assertTrue(plan.too_expensive_steps().isEmpty(), where);
                if (rules.limit() > 0) allowed++;
            } else {
                assertEquals(bruteForce(item, books(value), rules.without_limit()), result.cost(), where);
                assertFalse(plan.too_expensive_steps().isEmpty(), "marked Too Expensive, " + where);
                impossible++;
            }
        }
        assertTrue(allowed > 100 && impossible > 100, allowed + " allowed, " + impossible + " impossible");
    }

    @Test
    void takesADearerOrderToStayUnderTheLimit() {
        int[] value = {6, 16, 11};
        var free = solve(7, value, AnvilRules.VANILLA.without_limit());
        var vanilla = solve(7, value, AnvilRules.VANILLA);
        assertTrue(plan(free, 7, value, AnvilRules.VANILLA).max_step() >= 40);
        assertTrue(plan(vanilla, 7, value, AnvilRules.VANILLA).max_step() < 40);
        assertTrue(vanilla.cost() > free.cost());
    }

    @Test
    void penaltiesTooLargeToAddUpStillSolve() {
        for (var growth : PenaltyGrowth.values()) {
            for (int limit : new int[]{0, 40}) {
                var result = solve(Integer.MAX_VALUE, new int[]{1, 2, 3}, new AnvilRules(limit, growth));
                assertTrue(result.cost() > 0, growth + " " + result);
                assertTrue(result.order().contains("OBJ"));
            }
        }
    }

    @Test
    void bigBuildsDoNotHang() {
        int[] value = {5, 3, 3, 2, 2, 3, 1, 4, 2, 1, 4, 2};
        for (var growth : PenaltyGrowth.values()) {
            for (int limit : new int[]{0, 40}) {
                assertTimeout(java.time.Duration.ofSeconds(20), () -> solve(0, value, new AnvilRules(limit, growth)));
            }
        }
    }
}
