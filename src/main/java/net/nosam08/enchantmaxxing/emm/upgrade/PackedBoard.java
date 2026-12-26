package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.List;

import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Cell;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Row;

/**
 * The layout of a board that mods have filled up. Each choice is a tile with its diamonds close
 * together in the middle, and tiles share a line where they fit, so the board has straight edges and
 * no empty corners. Only enchantments on their own have their name written next to them.
 */
final class PackedBoard {
    private PackedBoard() {}

    /** The largest choice in the game itself has six. */
    private static final int BIG_CHOICE = 6;
    /** Between two diamonds, beside and below each other. */
    private static final int GAP = 3, LINE_GAP = 2;
    /** Between two that go together, with room to see the line that says so. */
    private static final int LINKED_GAP = 7;
    private static final int TILE_PAD = 3, TILE_GAP = 4;
    /** The least width an enchantment on its own needs for its name. */
    private static final int NAMED_W = 124;

    /** Whether the board needs this: a choice no vanilla item has, or a group Afterfuse took apart. */
    static boolean crowded(UpgradeBoard<?> board) {
        return board.tiers().stream().anyMatch(tier -> tier.joined || tier.options.size() > BIG_CHOICE);
    }

    static BoardLayout of(UpgradeBoard<?> board, int width) {
        return new Packer<>(board, width).pack();
    }

    private static final class Packer<K> {
        final UpgradeBoard<K> board;
        final int room;
        final List<Row> rows = new ArrayList<>();
        int y = TILE_GAP;

        Packer(UpgradeBoard<K> board, int width) {
            this.board = board;
            this.room = BoardLayout.strip_width(width);
        }

        BoardLayout pack() {
            int count = this.board.tiers().size();
            for (int from = 0, to; from < count; from = to) {
                boolean alone = this.size(from) == 1;
                var run = new ArrayList<Integer>();
                for (to = from; to < count && this.size(to) == 1 == alone; to++) run.add(to);
                while (!run.isEmpty()) this.shelf(alone ? this.named(run) : this.choices(run));
            }
            return new BoardLayout(List.copyOf(this.rows), this.y, true);
        }

        int size(int tier) {
            return this.board.tiers().get(tier).options.size();
        }

        int lines(int tier) {
            int lines = 1;
            while (lines < this.size(tier) && this.tile_width(tier, lines) > this.room) lines++;
            return lines;
        }

        int tile_width(int tier) {
            return this.tile_width(tier, this.lines(tier));
        }

        int tile_width(int tier, int lines) {
            int widest = 0;
            for (int line = 0, from = 0; line < lines; line++) {
                int to = from + on_line(this.size(tier), lines, line);
                widest = Math.max(widest, this.line_width(tier, from, to));
                from = to;
            }
            return widest + TILE_PAD * 2;
        }

        /** How many diamonds a line gets when they are shared out evenly. */
        static int on_line(int count, int lines, int line) {
            return count / lines + (line < count % lines ? 1 : 0);
        }

        int line_width(int tier, int from, int to) {
            int width = BoardLayout.DIAMOND_W;
            for (int i = from + 1; i < to; i++) width += this.gap(tier, i) + BoardLayout.DIAMOND_W;
            return width;
        }

        /** The space between a diamond and the one before it. */
        int gap(int tier, int option) {
            var options = this.board.tiers().get(tier).options;
            return this.board.conflict(options.get(option - 1), options.get(option)) ? GAP : LINKED_GAP;
        }

        /** Takes the next enchantments on their own that fit one line. */
        List<Integer> named(List<Integer> run) {
            int columns = Math.max(1, (this.room + TILE_GAP) / (NAMED_W + TILE_GAP));
            var next = run.subList(0, Math.min(columns, run.size()));
            var shelf = List.copyOf(next);
            next.clear();
            return shelf;
        }

        /** Takes the next choice, and whichever later ones still fit beside it. */
        List<Integer> choices(List<Integer> run) {
            var shelf = new ArrayList<Integer>();
            int used = 0;
            for (var left = run.iterator(); left.hasNext();) {
                int tier = left.next();
                int more = this.tile_width(tier) + (shelf.isEmpty() ? 0 : TILE_GAP);
                if (!shelf.isEmpty() && (used + more > this.room || this.lines(tier) > this.lines(shelf.getFirst()))) continue;
                shelf.add(tier);
                used += more;
                left.remove();
            }
            return shelf;
        }

        /** Lays out one line of tiles, which share the space left over. */
        void shelf(List<Integer> shelf) {
            boolean named = this.size(shelf.getFirst()) == 1;
            int used = TILE_GAP * (shelf.size() - 1), lines = 1;
            for (int tier : shelf) {
                used += named ? 0 : this.tile_width(tier);
                lines = Math.max(lines, this.lines(tier));
            }
            int spare = Math.max(0, this.room - used);
            int height = lines * (BoardLayout.DIAMOND_H + LINE_GAP) - LINE_GAP + TILE_PAD * 2;
            int x = BoardLayout.STRIP_X;
            for (int i = 0; i < shelf.size(); i++) {
                int tier = shelf.get(i);
                int width = (named ? 0 : this.tile_width(tier)) + spare * (i + 1) / shelf.size() - spare * i / shelf.size();
                // A row's strip begins two pixels above it.
                this.rows.add(new Row(tier, x, this.y + 2, width, height - 2, this.cells(tier, x, width, height)));
                x += width + TILE_GAP;
            }
            this.y += height + TILE_GAP;
        }

        /** The diamonds of one tile, on lines of about the same length. */
        List<Cell> cells(int tier, int x, int width, int height) {
            int count = this.size(tier), lines = this.lines(tier);
            int down = BoardLayout.DIAMOND_H + LINE_GAP;
            int top = this.y + (height - lines * down + LINE_GAP) / 2;
            var cells = new ArrayList<Cell>();
            for (int line = 0; line < lines; line++) {
                int from = cells.size(), to = from + on_line(count, lines, line);
                int left = count == 1 ? x + TILE_PAD : x + (width - this.line_width(tier, from, to)) / 2;
                for (int i = from; i < to; i++) {
                    if (i > from) left += this.gap(tier, i);
                    cells.add(new Cell(tier, i, left, top + line * down, i > from));
                    left += BoardLayout.DIAMOND_W;
                }
            }
            return List.copyOf(cells);
        }
    }
}
