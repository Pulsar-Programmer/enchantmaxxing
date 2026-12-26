package net.nosam08.enchantmaxxing.emm.afterfuse;

import java.util.List;

/**
 * One place in the Afterfuse grid, on {@code row}, covering the columns {@code start} to
 * {@code start + span - 1}.
 *
 * <p>{@code items} is usually a single enchantment. When it holds more, they are a choice: they clash with
 * each other and with exactly the same other enchantments, so any one of them fits wherever the others do.
 *
 * <p>A cell normally covers every bucket (column) it belongs to. Only when no column order can keep those
 * buckets side by side (see {@link Afterfuse}) are the same items drawn in more than one cell; {@code part}
 * and {@code parts} then say which piece this is. Every piece stands for the same buttons, so picking in one
 * picks in them all.
 */
public record AfterfuseCell<T>(List<T> items, int row, int start, int span, int part, int parts) {

    /** The last column this cell covers. */
    public int end() {
        return start + span - 1;
    }

    /** Whether these items had to be drawn in more than one place. */
    public boolean split() {
        return parts > 1;
    }

    /** Whether this cell offers several enchantments, of which one can be picked. */
    public boolean choice() {
        return items.size() > 1;
    }
}
