package net.nosam08.enchantmaxxing.workspace.plan;

/**
 * A node of an anvil plan: either a starting item (a {@link Piece}, or the object being enchanted)
 * or the result of putting {@code sacrifice} onto {@code target} in an anvil.
 */
public final class PlanNode {

    /** Leaf index used for the object being enchanted. */
    public static final int OBJECT = -1;

    /** For a leaf, the index of its piece in the planner's input, or {@link #OBJECT}. -2 for a merge. */
    public final int piece;
    public final PlanNode target;
    public final PlanNode sacrifice;
    /** Work penalty this node carries. */
    public final int pwp;
    /** Levels charged for the merge that made this node (0 for a leaf). */
    public final int stepCost;

    private PlanNode(int piece, PlanNode target, PlanNode sacrifice, int pwp, int stepCost) {
        this.piece = piece;
        this.target = target;
        this.sacrifice = sacrifice;
        this.pwp = pwp;
        this.stepCost = stepCost;
    }

    public static PlanNode leaf(int piece, int pwp) {
        return new PlanNode(piece, null, null, pwp, 0);
    }

    public static PlanNode merge(PlanNode target, PlanNode sacrifice, int pwp, int stepCost) {
        return new PlanNode(-2, target, sacrifice, pwp, stepCost);
    }

    public boolean isLeaf() {
        return this.target == null;
    }

    /** True if this node is, or was built on, the object being enchanted. */
    public boolean holdsObject() {
        return this.isLeaf() ? this.piece == OBJECT : this.target.holdsObject() || this.sacrifice.holdsObject();
    }

    /** Writes the node like the mod's order strings: "(target,sacrifice)", with leaves named by {@code names}. */
    public String describe(java.util.function.IntFunction<String> names) {
        if (this.isLeaf()) return this.piece == OBJECT ? "OBJ" : names.apply(this.piece);
        return "(" + this.target.describe(names) + "," + this.sacrifice.describe(names) + ")";
    }
}
