package net.nosam08.enchantmaxxing.emm.afterfuse;

/**
 * One button in the Afterfuse grid: {@code item} drawn on {@code row}, covering the columns
 * {@code start} to {@code start + span - 1}.
 *
 * <p>An item normally has exactly one cell, which spans every bucket (column) that holds it. Only when
 * no column order can keep all of an item's buckets side by side (see {@link Afterfuse}) does the item
 * get more than one cell; {@code part} and {@code parts} then say which piece this is. Every piece is
 * the same logical button, so picking one picks them all.
 */
public record AfterfuseCell<T>(T item, int row, int start, int span, int part, int parts) {

    /** The last column this cell covers. */
    public int end() {
        return start + span - 1;
    }

    /** Whether this item had to be drawn in more than one place. */
    public boolean split() {
        return parts > 1;
    }

    /** Whether this is the piece that owns the item's real button (the others mirror it). */
    public boolean primary() {
        return part == 0;
    }
}
