package net.nosam08.enchantmaxxing.workspace.plan;

/**
 * One anvil use in a {@link Plan}, in the order you do them.
 *
 * @param number       1-based position in the plan
 * @param round        which book this step belongs to: steps that build a book and then put it on the
 *                     object share a round, starting at 1
 * @param target       what goes in the anvil's left slot
 * @param sacrifice    what goes in the right slot
 * @param cost         levels this anvil use costs
 * @param resultPwp    work penalty of what comes out
 * @param ontoObject   true when the right slot's book is applied to the object itself
 * @param tooExpensive true when vanilla survival would refuse it ("Too Expensive!", 40 levels or more)
 */
public record Step(int number, int round, PlanNode target, PlanNode sacrifice, int cost,
                   int resultPwp, boolean ontoObject, boolean tooExpensive) {
}
