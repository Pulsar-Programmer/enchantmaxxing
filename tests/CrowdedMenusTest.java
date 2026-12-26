import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.slots.ShortNames;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;

/** How the DRG board and the names in both menus hold up when mods add a lot of enchantments. */
class CrowdedMenusTest {

    private static UpgradeBoard<String> board(int... sizes) {
        var tiers = new ArrayList<Tier<String>>();
        for (int size : sizes) {
            int t = tiers.size();
            tiers.add(new Tier<>(IntStream.range(0, size).mapToObj(i -> new Option<>(t + "-" + i, 0, 5)).toList()));
        }
        return new UpgradeBoard<>(tiers, (a, b) -> a.split("-")[0].equals(b.split("-")[0]));
    }

    @Test
    void tilesHoldTheirDiamondsAndNeverOverlap() {
        var board = board(12, 5, 3, 2, 2, 9, 13, 3, 1, 1, 1);
        for (int width = 90; width < 500; width += 7) {
            var layout = BoardLayout.of(board, width, true);
            assertEquals(board.tiers().size(), layout.rows.stream().map(BoardLayout.Row::tier).distinct().count());
            for (var row : layout.rows) {
                assertEquals(board.tiers().get(row.tier()).options.size(), row.cells().size());
                assertTrue(row.x() >= 0 && row.x() + row.width() <= width, "inside at width " + width);
                assertTrue(row.y() + row.height() <= layout.height);
                for (var cell : row.cells()) {
                    assertTrue(cell.x() >= row.x() && cell.x() + BoardLayout.DIAMOND_W <= row.x() + row.width(), "in its tile at width " + width);
                    assertTrue(cell.y() >= row.y() - 2 && cell.y() + BoardLayout.DIAMOND_H <= row.y() + row.height());
                    assertEquals(cell, layout.at(cell.x() + 17, cell.y() + 11));
                }
                for (var other : layout.rows) {
                    if (other == row) continue;
                    assertTrue(row.x() + row.width() <= other.x() || other.x() + other.width() <= row.x()
                        || row.y() + row.height() <= other.y() - 2 || other.y() + other.height() <= row.y() - 2, "at width " + width);
                }
            }
        }
    }

    @Test
    void everyLineOfTilesReachesBothEdges() {
        var layout = BoardLayout.of(board(12, 5, 3, 2, 2, 9, 1, 1, 1), 278, true);
        for (var row : layout.rows) {
            var line = layout.rows.stream().filter(other -> other.y() == row.y()).toList();
            assertEquals(2, line.stream().mapToInt(BoardLayout.Row::x).min().orElseThrow());
            assertEquals(271, line.stream().mapToInt(r -> r.x() + r.width()).max().orElseThrow());
        }
        // The choice of five shares its line with one of two, and twelve take two even lines.
        assertEquals(layout.rows.get(1).y(), layout.rows.get(2).y());
        assertEquals(List.of(6L, 6L), layout.rows.getFirst().cells().stream().map(BoardLayout.Cell::y).distinct()
            .map(y -> layout.rows.getFirst().cells().stream().filter(cell -> cell.y() == y).count()).toList());
    }

    @Test
    void withoutAfterfuseTheRowsStayAsTheyAre() {
        var layout = BoardLayout.of(board(12, 5, 3, 1, 1), 278, false);
        for (var row : layout.rows) {
            assertEquals(6, row.cells().getFirst().x());
            assertEquals(1, layout.rows.stream().filter(other -> other.y() == row.y()).count(), "a line to itself");
        }
    }

    @Test
    void vanillaBoardsKeepTheirRows() {
        var layout = BoardLayout.of(board(6, 3, 1), 278, true);
        assertEquals(List.of(0, 1, 2), layout.rows.stream().map(BoardLayout.Row::tier).toList());
        for (var row : layout.rows) assertEquals(6, row.cells().getFirst().x());
        assertEquals(6 + 34 + 20, layout.rows.getFirst().cells().get(1).x());
    }

    @Test
    void codesTellNamesApart() {
        var names = List.of("Bane of Aquatic Mobs", "Bane of Bosses", "Bane of Raiders", "Vein Miner", "Telekinesis", "Echo Shot", "Ender Shot", "Tears of Asflors");
        var codes = ShortNames.codes(names);
        assertEquals("Bo", codes.get("Bane of Bosses"));
        assertEquals("Ra", codes.get("Bane of Raiders"));
        assertEquals("VM", codes.get("Vein Miner"));
        assertEquals("Te", codes.get("Telekinesis"));
        assertEquals("En", codes.get("Ender Shot"));
        assertEquals("TA", codes.get("Tears of Asflors"));

        var alike = new ArrayList<String>();
        for (int i = 0; i < 40; i++) alike.add("Same " + "x".repeat(i + 1));
        alike.addAll(List.of("", "A", "Same", "same", "\uD83D\uDDE1 \uD83D\uDDE1"));
        var all = ShortNames.codes(alike);
        assertEquals(alike.size(), all.size());
        assertEquals(alike.size(), new HashSet<>(all.values()).size());
    }

    @Test
    void trimmedNamesLoseOnlyWhatTheyShare() {
        var trimmed = ShortNames.trimmed(List.of("Bane of Bosses", "Bane of Raiders", "Wither Aspect", "Dark Aspect", "Eternal Frost", "Bane"));
        assertEquals("Bosses", trimmed.get("Bane of Bosses"));
        assertEquals("Wither", trimmed.get("Wither Aspect"));
        assertEquals("Eternal Frost", trimmed.get("Eternal Frost"));
        assertEquals("Bane", trimmed.get("Bane"));
    }
}
