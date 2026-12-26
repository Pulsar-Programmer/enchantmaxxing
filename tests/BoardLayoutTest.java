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
import net.nosam08.enchantmaxxing.info.EnchantmentSprites;
import net.nosam08.enchantmaxxing.info.IconSet;

/** Where the diamonds go, and which one a click lands on. */
class BoardLayoutTest {

    /** One tier of rivals, then one enchantment on its own. */
    private static UpgradeBoard<String> board(int rivals) {
        var options = new ArrayList<Option<String>>();
        for (int i = 0; i < rivals; i++) options.add(new Option<>("e" + i, 0, 5));
        return new UpgradeBoard<>(List.of(new Tier<>(options), new Tier<>(List.of(new Option<>("alone", 0, 5)))), (a, b) -> true);
    }

    private static final int W = BoardLayout.DIAMOND_W, H = BoardLayout.DIAMOND_H;

    @Test
    void levelsNeverGetDiamondsOfTheirOwn() {
        var layout = BoardLayout.of(board(3), 278);
        assertEquals(List.of(3, 1), layout.rows.stream().map(row -> row.cells().size()).toList());
    }

    @Test
    void fiveRivalsFitTheNarrowestPanel() {
        var rivals = BoardLayout.of(board(5), 278).rows.get(0).cells();
        assertEquals(1, rivals.stream().map(BoardLayout.Cell::y).distinct().count(), "all on one line");
        assertEquals(List.of(false, true, true, true, true), rivals.stream().map(BoardLayout.Cell::linked).toList());
        assertTrue(rivals.get(4).x() + W <= 278);
    }

    @Test
    void longRowsWrapInsteadOfRunningOff() {
        for (int width = 90; width < 500; width += 7) {
            var layout = BoardLayout.of(board(7), width);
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
    void clicksFindTheDiamondUnderThem() {
        var layout = BoardLayout.of(board(3), 300);
        for (var row : layout.rows) {
            for (var cell : row.cells()) {
                assertEquals(cell, layout.at(cell.x() + W / 2.0, cell.y() + H / 2.0));
                assertNull(layout.at(cell.x() + 1, cell.y() + 1), "the cut corner isn't part of the diamond");
                assertNull(layout.at(cell.x() + W / 2.0, cell.y() - 1));
            }
        }
        assertNull(layout.at(1, 1));
    }

    /** Every enchantment the bundled defaults can pick has a glyph of its own. */
    @Test
    void defaultEnchantmentsHaveGlyphs() throws IOException {
        var assets = Path.of(System.getProperty("ftt.projectDir")).resolve("src/main/resources/assets");
        var defaults = JsonParser.parseString(Files.readString(assets.resolve("enchantmaxxing/defaults.json"))).getAsJsonObject();
        var missing = new TreeSet<String>();
        for (var item : defaults.entrySet()) {
            for (var e : item.getValue().getAsJsonObject().getAsJsonArray("enchants")) {
                var id = e.getAsJsonObject().get("id").getAsString();
                for (var set : IconSet.values()) {
                    var sprite = EnchantmentSprites.candidates(id, set).getLast();
                    var path = assets.resolve(sprite.getNamespace()).resolve("textures/gui/sprites/" + sprite.getPath() + ".png");
                    if (!Files.exists(path)) missing.add(set + " " + id);
                }
            }
        }
        assertEquals(new TreeSet<String>(), missing);
    }
}
