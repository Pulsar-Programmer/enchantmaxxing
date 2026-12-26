import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.function.ToIntFunction;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.aom.graph.AnvilPlan;

/**
 * The step-by-step anvil plan behind the graph menu. It only needs an order string and a value per
 * book, so these run without booting Minecraft. Costs are checked by hand against vanilla's rules:
 * a step costs the right item's enchantment value plus both work penalties, and the result's work
 * penalty is 2 * max + 1.
 */
class AnvilPlanTest {

    /** Book values by token; anything else is worth 1. */
    private static ToIntFunction<String> values(Map<String, Integer> map) {
        return token -> map.getOrDefault(token, 1);
    }

    private static final ToIntFunction<String> ONES = token -> 1;

    @Test
    void bareObjectHasNoSteps() {
        var plan = AnvilPlan.parse("OBJ", 0, ONES);
        assertTrue(plan.root.is_leaf());
        assertTrue(plan.steps.isEmpty());
        assertEquals(0, plan.total());
        assertEquals(0, plan.final_pwp());
        assertEquals(0, plan.rounds());
    }

    @Test
    void oneBookOntoAFreshItem() {
        var plan = AnvilPlan.parse("(OBJ,a;1)", 0, values(Map.of("a;1", 4)));
        assertEquals(1, plan.steps.size());
        var step = plan.steps.get(0);
        assertEquals(1, step.step);
        assertEquals(1, step.round);
        assertEquals(4, step.enchant_cost);
        assertEquals(0, step.target_pwp);
        assertEquals(0, step.sacrifice_pwp);
        assertEquals(4, step.cost);
        assertEquals(1, step.pwp);
        assertTrue(step.holds_object);
        assertEquals(4, plan.total());
        assertEquals(1, plan.final_pwp());
    }

    @Test
    void chainedBooksPayTheItemsGrowingPenalty() {
        // OBJ + a, then + b, then + c, each worth 2: costs 2, 1+2, 3+2.
        var plan = AnvilPlan.parse("(((OBJ,a),b),c)", 0, token -> 2);
        assertEquals(3, plan.steps.size());
        assertEquals(2, plan.steps.get(0).cost);
        assertEquals(3, plan.steps.get(1).cost);
        assertEquals(5, plan.steps.get(2).cost);
        assertEquals(10, plan.total());
        assertEquals(7, plan.final_pwp());
        assertEquals(3, plan.rounds());
    }

    @Test
    void fusedBookCarriesItsPenaltyOntoTheItem() {
        // (b,c) first: costs c's value 3. Book now has pwp 1 and value 5.
        // OBJ + book: 5 + 0 + 1 = 6, and the item takes the larger penalty: 2 * 1 + 1 = 3.
        var plan = AnvilPlan.parse("(OBJ,(b,c))", 0, values(Map.of("b", 2, "c", 3)));
        var merge = plan.steps.get(0);
        var apply = plan.steps.get(1);
        assertFalse(merge.holds_object);
        assertEquals(3, merge.cost);
        assertEquals(1, merge.pwp);
        assertEquals(5, apply.enchant_cost);
        assertEquals(1, apply.sacrifice_pwp);
        assertEquals(6, apply.cost);
        assertEquals(3, apply.pwp);
        assertEquals(9, plan.total());
    }

    @Test
    void fourBooksOfOneCostElevenLikeVanilla() {
        // The pairing order for four 1-level books: two fuses (1 each), then each pair onto the item.
        // First pair: 2 + 0 + 1 = 3 (item now 3). Second pair: 2 + 3 + 1 = 6 (item now 7). Total 11.
        var plan = AnvilPlan.parse("((OBJ,(a,b)),(c,d))", 0, ONES);
        assertEquals(11, plan.total());
        assertEquals(7, plan.final_pwp());
    }

    @Test
    void startingPenaltyCountsOnEveryItemStep() {
        var plan = AnvilPlan.parse("((OBJ,a),b)", 3, ONES);
        assertEquals(1 + 3, plan.steps.get(0).cost);
        assertEquals(7, plan.steps.get(0).pwp);
        assertEquals(1 + 7, plan.steps.get(1).cost);
        assertEquals(15, plan.final_pwp());
        assertEquals(3, plan.start_pwp);
    }

    @Test
    void stepsAreNumberedRoundByRoundTopToBottom() {
        // Round 1: (a,b) and (c,d) and (OBJ,e). Round 2: OBJ-side + (a,b). Round 3: + (c,d).
        var plan = AnvilPlan.parse("(((OBJ,e),(a,b)),(c,d))", 0, ONES);
        assertEquals(5, plan.steps.size());
        int last_round = 0;
        double last_row = -1;
        for (int i = 0; i < plan.steps.size(); i++) {
            var step = plan.steps.get(i);
            assertEquals(i + 1, step.step);
            assertTrue(step.round >= last_round);
            if (step.round == last_round) assertTrue(step.row > last_row);
            last_round = step.round;
            last_row = step.row;
        }
        assertEquals(1, plan.steps.get(0).round);
        assertEquals(3, plan.rounds());
        assertSame(plan.root, plan.steps.get(plan.steps.size() - 1));
    }

    @Test
    void layoutPutsIngredientsFirstAndCombinesBetweenTheirInputs() {
        var plan = AnvilPlan.parse("((OBJ,a),(b,c))", 0, ONES);
        assertEquals(4, plan.leaves.size());
        assertEquals("OBJ", plan.leaves.get(0).token);
        for (int i = 0; i < plan.leaves.size(); i++) {
            assertEquals(0, plan.leaves.get(i).column);
            assertEquals(i, plan.leaves.get(i).row);
        }
        for (var step : plan.steps) {
            assertEquals(step.round, step.column);
            assertEquals((step.target.row + step.sacrifice.row) / 2.0, step.row);
            assertTrue(step.target.row < step.sacrifice.row, "left input sits above the right one");
        }
        assertEquals(2, plan.columns());
    }

    @Test
    void tooExpensiveStepsAreFlaggedAtForty() {
        // Step 1: 39 + 0 + 0 = 39, allowed. Step 2: 39 + 1 + 0 = 40, refused in Survival.
        var plan = AnvilPlan.parse("((OBJ,a),b)", 0, token -> 39);
        assertFalse(plan.steps.get(0).too_expensive());
        assertTrue(plan.steps.get(1).too_expensive());
        assertEquals(1, plan.too_expensive_steps().size());
        assertEquals(40, plan.max_step());
    }

    @Test
    void workPenaltyHelpers() {
        assertEquals(7, AnvilPlan.next_pwp(3, 1));
        assertEquals(1, AnvilPlan.next_pwp(0, 0));
        int[] ladder = {0, 1, 3, 7, 15, 31, 63};
        for (int uses = 0; uses < ladder.length; uses++) {
            assertEquals(ladder[uses], AnvilPlan.penalty_after(uses));
            assertEquals(uses, AnvilPlan.uses(ladder[uses]));
        }
    }

    @Test
    void whitespaceAndRealTokensParse() {
        var plan = AnvilPlan.parse("(OBJ, (minecraft:sharpness;5,minecraft:unbreaking;3))", 0,
            values(Map.of("minecraft:sharpness;5", 5, "minecraft:unbreaking;3", 3)));
        assertEquals("minecraft:sharpness;5", plan.steps.get(0).target.token);
        assertEquals(3, plan.steps.get(0).cost);
        assertEquals(8 + 1, plan.steps.get(1).cost);
    }
}
