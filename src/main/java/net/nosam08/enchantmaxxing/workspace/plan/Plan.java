package net.nosam08.enchantmaxxing.workspace.plan;

import java.util.List;

/**
 * A full anvil plan: every step in order, what it costs in total, and the work penalty the object
 * ends with.
 *
 * @param root         the finished object, as a tree of merges
 * @param steps        anvil uses in the order to do them
 * @param totalCost    sum of every step's cost
 * @param finalPwp     the object's work penalty after the last step
 * @param tooExpensive true if any step costs 40 levels or more (no plan without one exists)
 */
public record Plan(PlanNode root, List<Step> steps, int totalCost, int finalPwp, boolean tooExpensive) {

    /** The plan with nothing to do. */
    public static Plan empty(int objectPwp) {
        return new Plan(PlanNode.leaf(PlanNode.OBJECT, objectPwp), List.of(), 0, objectPwp, false);
    }

    /** The order in the mod's order-string form, e.g. "((OBJ,a),(b,c))". */
    public String orderString(java.util.function.IntFunction<String> names) {
        return this.root.describe(names);
    }
}
