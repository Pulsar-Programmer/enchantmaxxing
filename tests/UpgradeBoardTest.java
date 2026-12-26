import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;

/** Picking, swapping and stepping levels on the diamond upgrade screen. */
class UpgradeBoardTest {

    /** Given one way round only: the board has to ask in both directions. */
    private static final Set<String> CLASHES = Set.of("sharp smite", "sharp bane", "smite bane", "riptide loyalty", "riptide channeling");
    private static final BiPredicate<String, String> CONFLICTS = (a, b) -> CLASHES.contains(a + " " + b);

    private final Option<String> sharp = new Option<>("sharp", 0, 5);
    private final Option<String> smite = new Option<>("smite", 0, 5);
    private final Option<String> bane = new Option<>("bane", 0, 5);
    private final Option<String> loyalty = new Option<>("loyalty", 0, 3);
    private final Option<String> channeling = new Option<>("channeling", 0, 1);
    private final Option<String> riptide = new Option<>("riptide", 0, 3);
    private final Option<String> unbreaking = new Option<>("unbreaking", 1, 3);
    private final Option<String> mending = new Option<>("mending", 1, 1);

    private final UpgradeBoard<String> board = new UpgradeBoard<>(List.of(
        new Tier<>(List.of(sharp, smite, bane)),
        new Tier<>(List.of(loyalty, channeling, riptide)),
        new Tier<>(List.of(unbreaking)),
        new Tier<>(List.of(mending))
    ), CONFLICTS);

    private String picks() {
        return String.join(" ", board.picked().stream().map(o -> o.key + o.level()).toList());
    }

    @Test
    void nothingIsPickedAtFirstEvenWithLevelsOnTheItem() {
        assertEquals("", picks());
        assertEquals(1, unbreaking.level());
        assertFalse(unbreaking.picked());
    }

    @Test
    void pickingSwapsOutRivals() {
        board.pick(sharp, 5);
        assertTrue(board.blocked(smite));
        assertFalse(board.blocked(sharp));
        assertFalse(board.blocked(loyalty));
        board.pick(bane, 4);
        assertEquals("bane4", picks());
        assertEquals(List.of(smite, bane), board.rivals(sharp));
    }

    @Test
    void enchantmentsThatGoTogetherStayTogether() {
        board.pick(loyalty, 3);
        board.pick(channeling, 1);
        assertEquals("loyalty3 channeling1", picks());
        board.pick(riptide, 2);
        assertEquals("riptide2", picks());
    }

    @Test
    void rivalsAreFoundAcrossTiersToo() {
        var a = new Option<>("riptide", 0, 3);
        var b = new Option<>("loyalty", 0, 3);
        var split = new UpgradeBoard<>(List.of(new Tier<>(List.of(a)), new Tier<>(List.of(b))), CONFLICTS);
        split.pick(a, 1);
        split.pick(b, 1);
        assertEquals(List.of(b), split.picked());
    }

    @Test
    void levelsStayBetweenTheItemAndTheMax() {
        board.pick(unbreaking, 1);
        assertEquals(2, unbreaking.level(), "a pick is always an upgrade");
        board.pick(unbreaking, 99);
        assertEquals(3, unbreaking.level());
        assertFalse(board.pick(mending, 1), "already finished on the item");
        assertEquals("unbreaking3", picks());
    }

    @Test
    void toggleTurnsTheSameLevelOffAndMovesToAnother() {
        assertTrue(board.toggle(sharp, 5));
        assertTrue(board.toggle(sharp, 3));
        assertEquals("sharp3", picks());
        assertFalse(board.toggle(sharp, 3));
        assertEquals("", picks());
    }

    @Test
    void lowerStepsDownToWhatTheItemHas() {
        board.pick(unbreaking, 3);
        board.lower(unbreaking);
        assertEquals("unbreaking2", picks());
        board.lower(unbreaking);
        board.lower(unbreaking);
        assertEquals("", picks());
        assertEquals(1, unbreaking.level());
    }

    @Test
    void clearAllGoesBackToTheItem() {
        board.pick(sharp, 5);
        board.pick(unbreaking, 3);
        board.clear_all();
        assertEquals("", picks());
    }

    @Test
    void loneEnchantmentsWithLevelsAreTracks() {
        assertEquals(List.of(false, false, true, false), board.tiers().stream().map(Tier::is_track).toList());
    }

    @Test
    void chainKeepsPartnersSideBySide() {
        assertEquals(List.of("loyalty", "channeling", "riptide"), UpgradeBoard.chain(List.of("loyalty", "riptide", "channeling"), CONFLICTS));
        assertEquals(List.of("loyalty", "channeling", "riptide"), UpgradeBoard.chain(List.of("riptide", "loyalty", "channeling"), CONFLICTS));
        assertEquals(List.of("sharp", "smite", "bane"), UpgradeBoard.chain(List.of("sharp", "smite", "bane"), CONFLICTS));
        assertEquals(List.of("smite", "sharp"), UpgradeBoard.chain(Arrays.asList("smite", "sharp"), CONFLICTS));
    }

    @Test
    void trackLevelsAlwaysEndOnTheMax() {
        assertEquals(List.of(1, 2, 3, 4, 5), UpgradeBoard.track_levels(5, 10));
        assertEquals(List.of(10, 20, 30, 40, 50, 60, 70, 80, 90, 100), UpgradeBoard.track_levels(100, 10));
        for (int max = 1; max <= 255; max++) {
            var levels = UpgradeBoard.track_levels(max, 10);
            assertEquals(max, levels.get(levels.size() - 1));
            assertEquals(levels.size(), Set.copyOf(levels).size(), "no repeats at max " + max);
        }
    }
}
