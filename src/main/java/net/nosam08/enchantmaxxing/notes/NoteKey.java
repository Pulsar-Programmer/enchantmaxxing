package net.nosam08.enchantmaxxing.notes;

import java.util.Objects;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * Identifies which item a note belongs to: the item type plus its enchantments, stored enchantments
 * (books), custom name and work penalty. Everything else, durability included, is left out, so a note
 * survives wear and repairs. Two items that match on all of these share a note.
 */
public final class NoteKey {

    private static final DataComponentType<?>[] KEPT = {
        DataComponents.ENCHANTMENTS,
        DataComponents.STORED_ENCHANTMENTS,
        DataComponents.CUSTOM_NAME,
        DataComponents.REPAIR_COST,
    };

    private final ItemStack stack;

    public NoteKey(ItemStack stack) {
        this.stack = identity(stack);
    }

    /** The stack this key stands for: a fresh single item carrying only the components that identify it. */
    public ItemStack stack() {
        return stack;
    }

    /** A copy of {@code source} with only the identifying components. */
    public static ItemStack identity(ItemStack source) {
        ItemStack out = new ItemStack(source.getItem(), 1);
        for (DataComponentType<?> type : KEPT) copy(source, out, type);
        return out;
    }

    private static <T> void copy(ItemStack from, ItemStack to, DataComponentType<T> type) {
        if (from.has(type)) {
            to.set(type, from.get(type));
        } else {
            to.remove(type);
        }
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof NoteKey other && ItemStack.isSameItemSameComponents(stack, other.stack);
    }

    @Override
    public int hashCode() {
        return Objects.hash(stack.getItem(), stack.getComponents());
    }
}
