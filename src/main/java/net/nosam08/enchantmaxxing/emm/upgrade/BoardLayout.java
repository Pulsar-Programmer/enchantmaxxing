package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * Where everything on an {@link UpgradeBoard} sits, in pixels from the board's top left corner. Rows
 * whose diamonds don't fit the width wrap onto another line instead of running off the panel.
 */
public final class BoardLayout {

    /** The diamond sprite, and the gap the connecting lines are drawn in. */
    public static final int DIAMOND_W = 34, DIAMOND_H = 22;
    static final int MIN_GAP = 9, MAX_GAP = 20;
    static final int LINE_H = DIAMOND_H + 4;
    static final int LABEL_H = 11;
    static final int TIER_GAP = 6;
    static final int PAD = 6;
    /** Room on the right for the scrollbar. */
    static final int RIGHT_PAD = 10;
    /** Left edge of the choices: past the white tier diamond and the space after it. */
    static final int CHOICES_X = PAD + DIAMOND_W + 14;
    /** The diamond of one enchantment. {@code linked} when another one sits just before it on the same line. */
    public record Cell(int tier, int option, int x, int y, boolean linked) {
        boolean contains(double mx, double my) {
            double dx = Math.abs(mx - (this.x + DIAMOND_W / 2.0));
            double dy = Math.abs(my - (this.y + DIAMOND_H / 2.0));
            return dy <= DIAMOND_H / 2.0 && dx <= DIAMOND_W / 2.0 - dy;
        }
    }

    /** One tier's strip: the label line on top, then its diamonds. A lone diamond has its label beside it instead. */
    public record Row(int tier, int y, int height, List<Cell> cells) {
        boolean lone() {
            return this.cells.size() == 1;
        }

        /** Top of the first line of diamonds. */
        int cells_y() {
            return this.cells.get(0).y;
        }
    }

    public final List<Row> rows;
    public final int height;

    private BoardLayout(List<Row> rows, int height) {
        this.rows = rows;
        this.height = height;
    }

    public static BoardLayout of(UpgradeBoard<?> board, int width) {
        int room = width - CHOICES_X - RIGHT_PAD;
        int gap = Math.max(MIN_GAP, Math.min(MAX_GAP, (room - 5 * DIAMOND_W) / 4));
        int per_line = Math.max(1, (room + gap) / (DIAMOND_W + gap));
        var rows = new ArrayList<Row>();
        int y = PAD;
        for (int t = 0; t < board.tiers().size(); t++) {
            var tier = board.tiers().get(t);
            int count = tier.options.size();
            int cells_y = y + (count > 1 ? LABEL_H : 2);

            var cells = new ArrayList<Cell>();
            for (int i = 0; i < count; i++) {
                int column = i % per_line, line = i / per_line;
                cells.add(new Cell(t, i, CHOICES_X + column * (DIAMOND_W + gap), cells_y + line * LINE_H, column > 0));
            }
            int lines = Math.max(1, (count + per_line - 1) / per_line);
            int row_h = cells_y - y + lines * LINE_H;
            rows.add(new Row(t, y, row_h, List.copyOf(cells)));
            y += row_h + TIER_GAP;
        }
        return new BoardLayout(List.copyOf(rows), Math.max(0, y - TIER_GAP + PAD));
    }

    /** The diamond at a point, or null. */
    @Nullable
    public Cell at(double mx, double my) {
        for (Row row : this.rows) {
            for (Cell cell : row.cells) {
                if (cell.contains(mx, my)) return cell;
            }
        }
        return null;
    }
}
