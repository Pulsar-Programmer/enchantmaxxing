package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything on an {@link UpgradeBoard} sits, in pixels from the board's top left corner. Rows
 * whose diamonds don't fit the width wrap onto another line instead of running off the panel.
 */
public final class BoardLayout {

    /** The diamond sprite, and the gap the connecting bars are drawn in. */
    public static final int DIAMOND_W = 34, DIAMOND_H = 22;
    static final int MIN_GAP = 9, MAX_GAP = 20;
    static final int LINE_H = DIAMOND_H + 4;
    static final int LABEL_H = 11;
    static final int PIP = 5, PIP_STEP = 7, PIP_ROW_H = 8;
    static final int TIER_GAP = 6;
    static final int PAD = 6;
    /** Room on the right for the scrollbar. */
    static final int RIGHT_PAD = 10;
    /** Left edge of the choices: past the white tier diamond and the space after it. */
    static final int CHOICES_X = PAD + DIAMOND_W + 14;
    /** Most pips under one diamond; higher maximums show the level as text. */
    static final int MAX_PIPS = 5;
    /** Most diamonds in one level track. */
    static final int MAX_TRACK = 10;

    /** A diamond. {@code level} is the level it stands for in a track, or 0 for a whole enchantment. */
    public record Cell(int tier, int option, int level, int x, int y, boolean linked) {
        boolean contains(double mx, double my) {
            double dx = Math.abs(mx - (this.x + DIAMOND_W / 2.0));
            double dy = Math.abs(my - (this.y + DIAMOND_H / 2.0));
            // Follow the slanted ends, so the corners between two diamonds belong to neither.
            return dy <= DIAMOND_H / 2.0 && dx <= DIAMOND_W / 2.0 - dy;
        }
    }

    /** One tier's strip: the label line on top, then its diamonds. */
    public record Row(int tier, int y, int height, List<Cell> cells) {}

    /** What the mouse is on: a diamond, and the level under the cursor (0 when it's the diamond itself). */
    public record Hit(Cell cell, int pip) {}

    public final List<Row> rows;
    public final int height;

    private BoardLayout(List<Row> rows, int height) {
        this.rows = rows;
        this.height = height;
    }

    public static BoardLayout of(UpgradeBoard<?> board, int width) {
        int room = width - CHOICES_X - RIGHT_PAD;
        // Wide panels stretch the bars, so five diamonds (most vanilla maximums) reach across.
        int gap = Math.max(MIN_GAP, Math.min(MAX_GAP, (room - 5 * DIAMOND_W) / 4));
        int per_line = Math.max(1, (room + gap) / (DIAMOND_W + gap));
        var rows = new ArrayList<Row>();
        int y = PAD;
        for (int t = 0; t < board.tiers().size(); t++) {
            var tier = board.tiers().get(t);
            var levels = tier.is_track() ? UpgradeBoard.track_levels(tier.options.get(0).max, MAX_TRACK) : null;
            int count = levels != null ? levels.size() : tier.options.size();
            boolean pips = levels == null && tier.options.stream().anyMatch(o -> o.max > 1);
            int line_h = LINE_H + (pips ? PIP_ROW_H : 0);

            var cells = new ArrayList<Cell>();
            for (int i = 0; i < count; i++) {
                int column = i % per_line, line = i / per_line;
                cells.add(new Cell(t, levels != null ? 0 : i, levels != null ? levels.get(i) : 0,
                    CHOICES_X + column * (DIAMOND_W + gap), y + LABEL_H + line * line_h, column > 0));
            }
            int lines = Math.max(1, (count + per_line - 1) / per_line);
            int row_h = LABEL_H + lines * line_h;
            rows.add(new Row(t, y, row_h, List.copyOf(cells)));
            y += row_h + TIER_GAP;
        }
        return new BoardLayout(List.copyOf(rows), Math.max(0, y - TIER_GAP + PAD));
    }

    /** Left edge of the first pip under a diamond, so {@code count} pips end up centred. */
    static int pips_x(Cell cell, int count) {
        return cell.x + (DIAMOND_W - (count * PIP_STEP - (PIP_STEP - PIP))) / 2;
    }

    static int pips_y(Cell cell) {
        return cell.y + DIAMOND_H + 3;
    }

    /** The diamond or level pip at a point, or null. */
    public Hit at(UpgradeBoard<?> board, double mx, double my) {
        for (Row row : this.rows) {
            if (my < row.y || my >= row.y + row.height) continue;
            for (Cell cell : row.cells) {
                if (cell.contains(mx, my)) return new Hit(cell, 0);
                int max = board.tiers().get(cell.tier).options.get(cell.option).max;
                if (cell.level != 0 || max < 2 || max > MAX_PIPS) continue;
                // Each pip owns its whole step, a pixel taller than it looks: they are small targets.
                double px = mx - (pips_x(cell, max) - 1), py = my - (pips_y(cell) - 1);
                if (px >= 0 && py >= 0 && px < max * PIP_STEP && py < PIP + 2) return new Hit(cell, (int) (px / PIP_STEP) + 1);
            }
        }
        return null;
    }
}
