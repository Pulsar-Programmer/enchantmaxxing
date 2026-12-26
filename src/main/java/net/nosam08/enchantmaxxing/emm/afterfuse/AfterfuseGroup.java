package net.nosam08.enchantmaxxing.emm.afterfuse;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * One block of the Afterfuse menu: a set of enchantments linked by incompatibilities, laid out as a grid.
 *
 * <p>Each column is a set of cells that all go on the item together, taking one enchantment from each cell.
 * A cell spans the columns holding it, so its enchantments are shown, and picked, once.
 */
public final class AfterfuseGroup<T> {

    private final List<T> items;
    private final List<List<T>> columns;
    private final List<AfterfuseCell<T>> cells;
    private final int rows;
    private final boolean partial;

    AfterfuseGroup(List<T> items, List<List<T>> columns, List<AfterfuseCell<T>> cells, int rows, boolean partial) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        List<List<T>> cols = new ArrayList<>();
        for (List<T> column : columns) cols.add(Collections.unmodifiableList(new ArrayList<>(column)));
        this.columns = Collections.unmodifiableList(cols);
        this.cells = Collections.unmodifiableList(new ArrayList<>(cells));
        this.rows = rows;
        this.partial = partial;
    }

    /** Every enchantment in the group, in display order. */
    public List<T> items() {
        return items;
    }

    /** For each column, left to right, every enchantment its cells offer, top to bottom. */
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

    /** Total number of cells. */
    public int segments() {
        return cells.size();
    }

    /** True when no cell had to be split. */
    public boolean contiguous() {
        return cells.stream().noneMatch(AfterfuseCell::split);
    }

    /**
     * True when the group has too many buckets to show them all. Two enchantments still share a column
     * exactly when they are compatible, but three or more picks may not all be in one column.
     */
    public boolean partial() {
        return partial;
    }

    /** Whether a single enchantment with no conflicts makes up the whole group. */
    public boolean single() {
        return items.size() == 1;
    }

    /**
     * For each column, whether it holds every one of {@code selected} that belongs to this group. These are
     * the buckets the current picks still fit in. Because picks are always kept compatible, at least one
     * column is lit whenever the group has a pick, unless the columns are {@link #partial()}.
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
                    slots[c] = c == cell.start() ? String.join("/", cell.items().stream().map(String::valueOf).toList()) : "~";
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
