import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;

/** Where the diamonds go, and which one a click lands on. */
class BoardLayoutTest {

    private static UpgradeBoard<String> board(int... maxes) {
        var options = new ArrayList<Option<String>>();
        for (int max : maxes) options.add(new Option<>("e" + options.size(), 0, max));
        return new UpgradeBoard<>(List.of(new Tier<>(options), new Tier<>(List.of(new Option<>("track", 0, 5)))), (a, b) -> true);
    }

    private static final int W = BoardLayout.DIAMOND_W, H = BoardLayout.DIAMOND_H;

    @Test
    void fiveDiamondsFitTheNarrowestPanel() {
        // 278 is the panel width UpgradeMenu asks for on small windows.
        var layout = BoardLayout.of(board(5, 5, 5), 278);
        var track = layout.rows.get(1).cells();
        assertEquals(List.of(1, 2, 3, 4, 5), track.stream().map(BoardLayout.Cell::level).toList());
        assertEquals(1, track.stream().map(BoardLayout.Cell::y).distinct().count(), "all on one line");
        assertTrue(track.get(4).x() + W <= 278);
    }

    @Test
    void longRowsWrapInsteadOfRunningOff() {
        for (int width = 90; width < 500; width += 7) {
            var layout = BoardLayout.of(board(5, 5, 5, 5, 5, 5, 4), width);
            int bottom = 0;
            for (var row : layout.rows) {
                assertTrue(row.y() >= bottom, "rows don't overlap");
                bottom = row.y() + row.height();
                for (var cell : row.cells()) {
                    assertTrue(cell.x() + W <= width, "inside at width " + width);
                    assertTrue(cell.y() + H <= bottom);
                }
            }
            assertTrue(layout.height >= bottom);
        }
    }

    @Test
    void clicksFindDiamondsAndPips() {
        var board = board(5, 5, 1);
        var layout = BoardLayout.of(board, 300);
        for (var row : layout.rows) {
            for (var cell : row.cells()) {
                var hit = layout.at(board, cell.x() + W / 2.0, cell.y() + H / 2.0);
                assertEquals(cell, hit.cell());
                assertEquals(0, hit.pip());
                assertNull(layout.at(board, cell.x() + 1, cell.y() + 1), "the cut corner isn't part of the diamond");
            }
        }

        var first = layout.rows.get(0).cells().get(0);
        var pips = new TreeSet<Integer>();
        for (int x = first.x(); x < first.x() + W; x++) {
            var hit = layout.at(board, x + 0.5, first.y() + H + 5);
            if (hit != null) pips.add(hit.pip());
        }
        assertEquals(new TreeSet<>(List.of(1, 2, 3, 4, 5)), pips);

        var single = layout.rows.get(0).cells().get(2);
        assertNull(layout.at(board, single.x() + W / 2.0, single.y() + H + 5), "one level has no pips");
    }

    /** Every enchantment the bundled defaults can pick has a glyph of its own. */
    @Test
    void defaultEnchantmentsHaveGlyphs() throws IOException {
        var root = Path.of(System.getProperty("ftt.projectDir")).resolve("src/main/resources/assets/enchantmaxxing");
        var defaults = JsonParser.parseString(Files.readString(root.resolve("defaults.json"))).getAsJsonObject();
        var missing = new TreeSet<String>();
        for (var item : defaults.entrySet()) {
            for (var e : item.getValue().getAsJsonObject().getAsJsonArray("enchants")) {
                var id = e.getAsJsonObject().get("id").getAsString();
                if (!Files.exists(root.resolve("textures/gui/sprites/upgrade/glyph/" + id.replace(':', '/') + ".png"))) missing.add(id);
            }
        }
        assertEquals(new TreeSet<String>(), missing);
    }
}
