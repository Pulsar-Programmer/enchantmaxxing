package net.nosam08.enchantmaxxing.emm.afterfuse;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * One block of the Afterfuse menu: a set of enchantments linked by incompatibilities, laid out as a grid.
 *
 * <p>Each column is a bucket, a largest set of these enchantments that can all go on the item together.
 * Each enchantment is one cell that spans the columns holding it, so it is shown, and picked, once.
 */
public final class AfterfuseGroup<T> {

    private final List<T> items;
    private final List<List<T>> columns;
    private final List<AfterfuseCell<T>> cells;
    private final int rows;
    private final boolean overflow;

    AfterfuseGroup(List<T> items, List<List<T>> columns, List<AfterfuseCell<T>> cells, int rows, boolean overflow) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        List<List<T>> cols = new ArrayList<>();
        for (List<T> column : columns) cols.add(Collections.unmodifiableList(new ArrayList<>(column)));
        this.columns = Collections.unmodifiableList(cols);
        this.cells = Collections.unmodifiableList(new ArrayList<>(cells));
        this.rows = rows;
        this.overflow = overflow;
    }

    /** Every enchantment in the group, in display order. */
    public List<T> items() {
        return items;
    }

    /** The buckets, left to right. Each lists its enchantments top to bottom. */
    public List<List<T>> columns() {
        return columns;
    }

    /** The buttons to draw. */
    public List<AfterfuseCell<T>> cells() {
        return cells;
    }

    public int rowCount() {
        return rows;
    }

    public int columnCount() {
        return columns.size();
    }

    /** Total number of cells. Equals {@link #items()}'s size exactly when nothing had to be split. */
    public int segments() {
        return cells.size();
    }

    /** True when every enchantment spans its buckets in one piece. */
    public boolean contiguous() {
        return cells.size() == items.size();
    }

    /**
     * True when the group had too many buckets to draw as columns ({@link Afterfuse#MAX_BUCKETS}). It is
     * then drawn as one plain column, and the menu still keeps every pick compatible.
     */
    public boolean overflow() {
        return overflow;
    }

    /** Whether a single enchantment with no conflicts makes up the whole group. */
    public boolean single() {
        return items.size() == 1;
    }

    /**
     * For each column, whether it holds every one of {@code selected} that belongs to this group. These are
     * the buckets the current picks still fit in. Because picks are always kept compatible, at least one
     * column is lit whenever the group has a pick.
     */
    public boolean[] activeColumns(Collection<? extends T> selected) {
        boolean[] active = new boolean[columns.size()];
        for (int c = 0; c < columns.size(); c++) {
            List<T> column = columns.get(c);
            boolean ok = true;
            for (T s : selected) {
                if (items.contains(s) && !column.contains(s)) {
                    ok = false;
                    break;
                }
            }
            active[c] = ok;
        }
        return active;
    }

    /** Debug view, one row per line, with {@code |} between columns. */
    public String display() {
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < rows; r++) {
            String[] slots = new String[columns.size()];
            for (AfterfuseCell<T> cell : cells) {
                if (cell.row() != r) continue;
                for (int c = cell.start(); c <= cell.end(); c++) {
                    slots[c] = c == cell.start() ? String.valueOf(cell.item()) : "~";
                }
            }
            for (int c = 0; c < slots.length; c++) {
                if (c > 0) out.append(" | ");
                out.append(slots[c] == null ? "." : slots[c]);
            }
            out.append('\n');
        }
        return out.toString();
    }
}
