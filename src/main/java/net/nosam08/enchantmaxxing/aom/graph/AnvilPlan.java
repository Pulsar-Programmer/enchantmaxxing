package net.nosam08.enchantmaxxing.aom.graph;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.function.ToIntFunction;

import net.nosam08.enchantmaxxing.aom.rules.AnvilRules;

/**
 * A step-by-step anvil plan, worked out from an order string the way the Minecraft Wiki's anvil
 * guides lay one out: every combine is a step with its enchantment cost, the prior work penalty of
 * the left (target) and right (sacrifice) item, the level cost those add up to, and the work
 * penalty the result carries afterwards.
 *
 * <p>Costs follow vanilla's Java rules, which the wiki describes (or other {@link AnvilRules} if given):
 * <ul>
 * <li>A step costs the sacrifice's enchantment value plus both items' prior work penalties.</li>
 * <li>The result's work penalty is {@code 2 * max(left, right) + 1}, so it goes 0, 1, 3, 7, 15, 31, 63.</li>
 * <li>Survival anvils refuse any step that costs 40 levels or more ("Too Expensive!").</li>
 * </ul>
 *
 * <p>Steps are grouped into rounds like the wiki's examples: a round is every combine whose inputs
 * are ready, so books in the same round can be fused in any order. This class only knows the order
 * string and a value per leaf, so it has no Minecraft dependencies and can be tested on its own.
 */
public final class AnvilPlan {

    /** The leaf token for the item being enchanted. */
    public static final String OBJECT = "OBJ";

    /** Survival anvils show "Too Expensive!" at this many levels or more. */
    public static final int TOO_EXPENSIVE = 40;

    /** One item, book or combine in the plan. */
    public static final class Node {
        /** Leaf only: the order-string token ({@code OBJ}, an item id, or {@code enchantment;level}). */
        public final String token;
        /** Combine only: the left (target) and right (sacrifice) inputs. */
        public final Node target, sacrifice;

        /** Total enchantment value this item or book carries (the sum of its leaves' values). */
        public int value;
        /** Prior work penalty of this item or book once it exists. */
        public int pwp;
        /** Whether this is (or was built on) the item being enchanted, rather than a book. */
        public boolean holds_object;

        /** Combine only: 1-based step number in the order the plan is followed. */
        public int step;
        /** 0 for leaves, otherwise 1 + the later of the two inputs' rounds. */
        public int round;
        /** Combine only: the sacrifice's enchantment value, which is what the step charges for it. */
        public int enchant_cost;
        /** Combine only: the inputs' prior work penalties going into this step. */
        public int target_pwp, sacrifice_pwp;
        /** Combine only: the level cost of this step. */
        public int cost;
        private boolean too_expensive;

        /** Layout: leaves get their left-to-right index; combines sit midway between their inputs. */
        public int leaf_index = -1;
        public double row;
        /** Layout: column 0 holds every ingredient; a combine sits in the column of its round. */
        public int column;

        private Node(String token) {
            this.token = token;
            this.target = null;
            this.sacrifice = null;
        }

        private Node(Node target, Node sacrifice) {
            this.token = null;
            this.target = target;
            this.sacrifice = sacrifice;
        }

        public boolean is_leaf() {
            return this.target == null;
        }

        /** The ingredients that go into this node, or just itself for a leaf. */
        public List<Node> leaves() {
            if (this.is_leaf()) return List.of(this);
            var out = new ArrayList<>(this.target.leaves());
            out.addAll(this.sacrifice.leaves());
            return out;
        }

        public boolean too_expensive() {
            return this.too_expensive;
        }
    }

    public final Node root;
    /** Combines in the order to do them (by round, then top to bottom). */
    public final List<Node> steps;
    /** Ingredients from top to bottom. */
    public final List<Node> leaves;
    /** The item's work penalty before the plan starts. */
    public final int start_pwp;
    /** The anvil rules the plan is priced under. */
    public final AnvilRules rules;

    private AnvilPlan(Node root, List<Node> steps, List<Node> leaves, int start_pwp, AnvilRules rules) {
        this.root = root;
        this.steps = Collections.unmodifiableList(steps);
        this.leaves = Collections.unmodifiableList(leaves);
        this.start_pwp = start_pwp;
        this.rules = rules;
    }

    /** Levels for the whole plan. */
    public int total() {
        int total = 0;
        for (Node step : this.steps) total += step.cost;
        return total;
    }

    /** The most expensive single step, or 0 if there are no steps. */
    public int max_step() {
        int max = 0;
        for (Node step : this.steps) max = Math.max(max, step.cost);
        return max;
    }

    /** Steps survival anvils would refuse. */
    public List<Node> too_expensive_steps() {
        var out = new ArrayList<Node>();
        for (Node step : this.steps) if (step.too_expensive()) out.add(step);
        return out;
    }

    /** The work penalty the finished item carries. */
    public int final_pwp() {
        return this.root.pwp;
    }

    public int rounds() {
        return this.root.round;
    }

    /** Right-most layout column (the finished item). */
    public int columns() {
        return this.root.column;
    }

    // ------------------------------------------------------------------ work penalty helpers

    /** Vanilla's work penalty after combining two items with these penalties. */
    public static int next_pwp(int a, int b) {
        return Math.max(a, b) * 2 + 1;
    }

    /** How many anvil uses a work penalty stands for: 0 for 0, 1 for 1, 2 for 3, 3 for 7 and so on. */
    public static int uses(int pwp) {
        int uses = 0;
        while (pwp > 0) {
            pwp >>= 1;
            uses++;
        }
        return uses;
    }

    /** The work penalty after this many anvil uses: 2^uses - 1. */
    public static int penalty_after(int uses) {
        return uses >= 31 ? Integer.MAX_VALUE : (1 << uses) - 1;
    }

    // ------------------------------------------------------------------ parsing

    /**
     * Builds the plan for an order string such as {@code (OBJ,(minecraft:sharpness;5,minecraft:unbreaking;3))}.
     * Each pair is {@code (left, right)}: the left input is the target that stays in the anvil's
     * first slot, the right input is the sacrifice. This walks the string the same way
     * {@code AnvilMenu.order} and {@link OrderNode#parse} do.
     *
     * @param start_pwp the item's work penalty before the plan (its repair cost)
     * @param value     the enchantment value of a leaf token; {@code OBJ} is never charged as a sacrifice
     */
    public static AnvilPlan parse(String ordering, int start_pwp, ToIntFunction<String> value) {
        return parse(ordering, start_pwp, value, AnvilRules.VANILLA);
    }

    /** The same plan priced under other anvil rules. */
    public static AnvilPlan parse(String ordering, int start_pwp, ToIntFunction<String> value, AnvilRules rules) {
        Node root = parse_tree(ordering == null ? OBJECT : ordering);

        var leaves = new ArrayList<Node>();
        var steps = new ArrayList<Node>();
        evaluate(root, start_pwp, value, rules, leaves, steps);
        lay_out(root);

        // Follow the plan round by round; within a round, top to bottom.
        steps.sort(Comparator.<Node>comparingInt(n -> n.round).thenComparingDouble(n -> n.row));
        for (int i = 0; i < steps.size(); i++) steps.get(i).step = i + 1;

        return new AnvilPlan(root, steps, leaves, start_pwp, rules);
    }

    private static Node parse_tree(String order) {
        Deque<Node> stack = new ArrayDeque<>();
        StringBuilder buffer = new StringBuilder();

        for (int i = 0; i < order.length(); i++) {
            char c = order.charAt(i);
            if (c == '(') {
                // the matching ')' builds the pair
            } else if (c == ')') {
                Node left = stack.pop();
                Node right;
                if (buffer.length() > 0) {
                    right = new Node(buffer.toString());
                    buffer.setLength(0);
                } else {
                    right = left;
                    left = stack.pop();
                }
                stack.push(new Node(left, right));
            } else if (c == ',') {
                if (buffer.length() > 0) {
                    stack.push(new Node(buffer.toString()));
                    buffer.setLength(0);
                }
            } else if (!Character.isWhitespace(c)) {
                buffer.append(c);
            }
        }

        if (stack.isEmpty()) return new Node(buffer.length() > 0 ? buffer.toString() : OBJECT);
        return stack.pop();
    }

    /** Fills in values, penalties, rounds and costs bottom-up, and collects leaves (in order) and combines. */
    private static void evaluate(Node node, int start_pwp, ToIntFunction<String> value, AnvilRules rules, List<Node> leaves, List<Node> steps) {
        if (node.is_leaf()) {
            node.holds_object = OBJECT.equals(node.token);
            node.value = node.holds_object ? 0 : Math.max(0, value.applyAsInt(node.token));
            node.pwp = node.holds_object ? start_pwp : 0;
            node.round = 0;
            node.leaf_index = leaves.size();
            leaves.add(node);
            return;
        }

        evaluate(node.target, start_pwp, value, rules, leaves, steps);
        evaluate(node.sacrifice, start_pwp, value, rules, leaves, steps);

        Node t = node.target, s = node.sacrifice;
        node.holds_object = t.holds_object || s.holds_object;
        node.value = t.value + s.value;
        node.target_pwp = t.pwp;
        node.sacrifice_pwp = s.pwp;
        node.enchant_cost = s.value;
        node.cost = s.value + t.pwp + s.pwp;
        node.too_expensive = rules.too_expensive(node.cost);
        node.pwp = rules.next(t.pwp, s.pwp);
        node.round = 1 + Math.max(t.round, s.round);
        steps.add(node);
    }

    /** Ingredients in column 0, one row each; a combine sits in its round's column, midway between its inputs. */
    private static void lay_out(Node node) {
        if (node.is_leaf()) {
            node.row = node.leaf_index;
            node.column = 0;
            return;
        }
        lay_out(node.target);
        lay_out(node.sacrifice);
        node.row = (node.target.row + node.sacrifice.row) / 2.0;
        node.column = node.round;
    }
}
