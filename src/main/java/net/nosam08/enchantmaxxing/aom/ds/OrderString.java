package net.nosam08.enchantmaxxing.aom.ds;

import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public class OrderString {
    // /** Object is an ItemStackKey because we only care about certain properties on it, and it makes more sense for the use case. */
    public ItemStack object;
    public String ordering;
    public Integer cost;

    public OrderString(ItemStack object, String ordering, Integer cost) {
        this.object = object;
        this.ordering = ordering;
        this.cost = cost;
    }

    /** The work penalty (the item's anvil repair cost) the finished item will carry once this order
     * has been fully applied, starting from the object's current work penalty. */
    public int final_pwp(){
        Integer base = object != null ? object.get(DataComponents.REPAIR_COST) : null;
        return final_pwp(ordering, base != null ? base : 0);
    }

    /**
     * Replays an order string (e.g. {@code (OBJ,(sharpness;5,unbreaking;3))}) and returns the work
     * penalty of the final result. {@code OBJ} starts at {@code base_pwp}; every book starts at 0;
     * each combine takes the larger of its two inputs and advances it ({@code x * 2 + 1}), exactly
     * as the vanilla anvil does. Walks the string the same way {@code AnvilMenu.order} does.
     */
    public static int final_pwp(String ordering, int base_pwp){
        if(ordering == null || ordering.isEmpty()) return base_pwp;

        Deque<Integer> stack = new ArrayDeque<>();
        StringBuilder buffer = new StringBuilder();

        for (int i = 0; i < ordering.length(); i++) {
            char c = ordering.charAt(i);
            if (c == '(') {
                // opening — the matching ')' builds the pair
            } else if (c == ')') {
                int left = stack.pop();
                int right;
                if (buffer.length() > 0) {
                    right = leaf_pwp(buffer.toString(), base_pwp);
                    buffer.setLength(0);
                } else {
                    right = left;
                    left = stack.pop();
                }
                stack.push(Math.max(left, right) * 2 + 1);
            } else if (c == ',') {
                if (buffer.length() > 0) {
                    stack.push(leaf_pwp(buffer.toString(), base_pwp));
                    buffer.setLength(0);
                }
            } else {
                buffer.append(c);
            }
        }

        if (stack.isEmpty()) return leaf_pwp(buffer.toString(), base_pwp);
        return stack.pop();
    }

    private static int leaf_pwp(String name, int base_pwp){
        return name.equals("OBJ") ? base_pwp : 0;
    }
}
