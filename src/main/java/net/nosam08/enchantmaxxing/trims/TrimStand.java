package net.nosam08.enchantmaxxing.trims;

import java.util.List;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;

/** Which tasks' pieces your armor stand has: one for each place on its body, and a tool in each hand. */
final class TrimStand {

    private static final int HANDS = 2;

    private TrimStand() {}

    /** The tasks whose pieces are on the stand in the same kind of place. */
    private static List<Task> on(TrimPlan plan, EquipmentSlot place) {
        return plan.tasks().stream().filter(task -> task.onStand() && place(task) == place).toList();
    }

    private static EquipmentSlot place(Task task) {
        return TrimPiece.of(task.gear()).place;
    }

    private static boolean full(TrimPlan plan, EquipmentSlot place) {
        return on(plan, place).size() >= (place == EquipmentSlot.MAINHAND ? HANDS : 1);
    }

    /** Puts a piece on, in place of the last one there if there is no room, or takes it off. */
    static void toggle(TrimPlan plan, Task task) {
        if (!task.onStand() && full(plan, place(task))) on(plan, place(task)).getLast().onStand(false);
        task.onStand(!task.onStand());
    }

    /** Puts a new task's piece on if there is room. */
    static void add(TrimPlan plan, Task task) {
        if (!full(plan, place(task))) task.onStand(true);
    }

    static ItemStack shown(TrimPlan plan, EquipmentSlot place) {
        boolean left = place == EquipmentSlot.OFFHAND;
        var there = on(plan, left ? EquipmentSlot.MAINHAND : place);
        int index = left ? 1 : 0;
        return index < there.size() ? TrimCatalog.trimmed(there.get(index)) : ItemStack.EMPTY;
    }
}
