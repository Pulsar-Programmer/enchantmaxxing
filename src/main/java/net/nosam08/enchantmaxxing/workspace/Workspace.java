package net.nosam08.enchantmaxxing.workspace;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.sources.SourceKind;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/**
 * The anvil workspace: a virtual 9 by 4 grid of items you've told the mod about, such as books
 * from a chest, a sword from the enchanting table or a trade you plan to buy. Nothing here touches
 * your real inventory; the items are copies, so the planner can count each one's enchantments and
 * work penalty, and you can drag them around to match how you'll lay them out for real.
 *
 * <p>Each item also remembers where you got it ({@link SourceKind}), which colors its slot.
 * The grid is saved per world by {@link WorkspaceStore}.
 */
public final class Workspace {

    public static final int COLUMNS = 9;
    public static final int ROWS = 4;
    public static final int SIZE = COLUMNS * ROWS;

    /** An item in the workspace and where it came from. */
    public static final class Entry {
        public final ItemStack stack;
        public SourceKind origin;

        public Entry(ItemStack stack, SourceKind origin) {
            this.stack = stack;
            this.origin = origin == null ? SourceKind.UNKNOWN : origin;
        }
    }

    private static final Entry[] GRID = new Entry[SIZE];

    /** The task the workspace plans for, or null for the first active task. */
    @Nullable public static ItemStackKey focus;
    /** The slot holding the item to build on, or -1 to build on the task's own item. */
    public static int baseSlot = -1;

    private Workspace() {}

    /** The entry in a slot, or null. */
    @Nullable
    public static Entry at(int slot) {
        return slot >= 0 && slot < SIZE ? GRID[slot] : null;
    }

    /** Puts a copy of one of {@code stack} in the first free slot. Returns the slot, or -1 when full or empty. */
    public static int add(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return -1;
        for (int i = 0; i < SIZE; i++) {
            if (GRID[i] == null) {
                GRID[i] = new Entry(stack.copyWithCount(1), guessOrigin(stack));
                changed();
                return i;
            }
        }
        return -1;
    }

    /** Places an entry in a given slot (used when loading). */
    public static void put(int slot, Entry entry) {
        if (slot >= 0 && slot < SIZE) GRID[slot] = entry;
    }

    /** Swaps two slots, so dropping onto a full slot trades places. */
    public static void move(int from, int to) {
        if (from == to || from < 0 || to < 0 || from >= SIZE || to >= SIZE) return;
        Entry a = GRID[from];
        GRID[from] = GRID[to];
        GRID[to] = a;
        if (baseSlot == from) baseSlot = to;
        else if (baseSlot == to) baseSlot = from;
        changed();
    }

    public static void remove(int slot) {
        if (at(slot) == null) return;
        GRID[slot] = null;
        if (baseSlot == slot) baseSlot = -1;
        changed();
    }

    public static void clear() {
        java.util.Arrays.fill(GRID, null);
        baseSlot = -1;
        changed();
    }

    /** Empties the grid without saving (used on disconnect and before loading). */
    public static void reset() {
        java.util.Arrays.fill(GRID, null);
        baseSlot = -1;
        focus = null;
    }

    /** Sets the slot to build on (-1 for the task's own item) and saves. */
    public static void setBase(int slot) {
        baseSlot = at(slot) != null ? slot : -1;
        changed();
    }

    /** Sets the task the workspace plans for and saves. Picking another task starts it on its own item. */
    public static void setFocus(@Nullable ItemStackKey task) {
        if (task != null && !task.equals(focus)) baseSlot = -1;
        focus = task;
        changed();
    }

    /** Moves on to the next origin for a slot's item. */
    public static void cycleOrigin(int slot, boolean backwards) {
        Entry e = at(slot);
        if (e == null) return;
        if (backwards) {
            SourceKind[] all = SourceKind.values();
            e.origin = all[(e.origin.ordinal() + all.length - 1) % all.length];
        } else {
            e.origin = e.origin.next();
        }
        changed();
    }

    /** Filled slots, in slot order. */
    public static List<Integer> filled() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) if (GRID[i] != null) out.add(i);
        return out;
    }

    public static int count() {
        return filled().size();
    }

    public static boolean isFull() {
        return count() >= SIZE;
    }

    /**
     * Reorders the grid so the slots in {@code order} come first, in that order, and everything
     * else keeps its relative order after them. Used by "Lay out by plan".
     */
    public static void arrange(List<Integer> order) {
        Entry[] next = new Entry[SIZE];
        int[] where = new int[SIZE];
        java.util.Arrays.fill(where, -1);
        int at = 0;
        for (int slot : order) {
            if (at(slot) == null || where[slot] >= 0) continue;
            where[slot] = at;
            next[at++] = GRID[slot];
        }
        for (int slot = 0; slot < SIZE; slot++) {
            if (GRID[slot] == null || where[slot] >= 0) continue;
            where[slot] = at;
            next[at++] = GRID[slot];
        }
        if (baseSlot >= 0) baseSlot = where[baseSlot];
        System.arraycopy(next, 0, GRID, 0, SIZE);
        changed();
    }

    /** A first guess at where an item came from: anything with work penalty went through an anvil. */
    public static SourceKind guessOrigin(ItemStack stack) {
        Integer pwp = stack.get(DataComponents.REPAIR_COST);
        return pwp != null && pwp > 0 ? SourceKind.ANVIL : SourceKind.UNKNOWN;
    }

    /** The work penalty an item carries. */
    public static int pwp(ItemStack stack) {
        Integer pwp = stack.get(DataComponents.REPAIR_COST);
        return pwp == null ? 0 : pwp;
    }

    private static void changed() {
        WorkspaceStore.save();
    }
}
