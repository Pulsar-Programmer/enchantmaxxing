import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.workspace.plan.Coverage;
import net.nosam08.enchantmaxxing.workspace.plan.Coverage.Need;
import net.nosam08.enchantmaxxing.workspace.plan.Coverage.Owned;

/** Picking which owned books and gear to use, and what's still to get. */
class CoverageTest {

    private static final List<Need> SWORD = List.of(
        new Need("minecraft:sharpness", 5, 5),
        new Need("minecraft:unbreaking", 3, 3),
        new Need("minecraft:mending", 1, 2),
        new Need("minecraft:looting", 3, 6));

    private static Owned book(String key, Map<String, Integer> enchants, int pwp, int cost) {
        return new Owned(key, enchants, pwp, cost, true);
    }

    @Test
    void withNothingOwnedEveryNeedIsAFreshBook() {
        Coverage.Result r = Coverage.choose(0, SWORD, List.of());
        assertEquals(4, r.missing().size());
        assertTrue(r.used().isEmpty());
        assertEquals(4, r.pieces().size());
        assertTrue(r.pieces().stream().allMatch(p -> p.pwp() == 0));
        assertNotNull(r.plan());
    }

    @Test
    void usesOwnedBooksAndTheirWorkPenalty() {
        Owned combined = book("slot0", Map.of("minecraft:sharpness", 5, "minecraft:unbreaking", 3), 3, 8);
        Coverage.Result r = Coverage.choose(0, SWORD, List.of(combined));
        assertEquals(List.of(0), r.used());
        assertEquals(List.of("minecraft:mending", "minecraft:looting"), r.missing().stream().map(Need::id).toList());
        assertEquals(3, r.pieces().get(0).pwp());
        assertTrue(r.sources().get(0).owned());
    }

    @Test
    void neverUsesTwoPiecesForTheSameEnchantment() {
        Owned a = book("slot0", Map.of("minecraft:sharpness", 5), 0, 5);
        Owned b = book("slot1", Map.of("minecraft:sharpness", 5, "minecraft:mending", 1), 1, 7);
        Coverage.Result r = Coverage.choose(0, SWORD, List.of(a, b));
        // b covers more, so it wins; a would double up on sharpness.
        assertEquals(List.of(1), r.used());
        assertEquals(2, r.missing().size());
    }

    @Test
    void prefersTheCheaperOfTwoEqualChoices() {
        Owned heavy = book("slot0", Map.of("minecraft:sharpness", 5), 7, 5);
        Owned light = book("slot1", Map.of("minecraft:sharpness", 5), 0, 5);
        Coverage.Result r = Coverage.choose(0, SWORD, List.of(heavy, light));
        assertEquals(List.of(1), r.used());
    }

    @Test
    void lowLevelBooksDontCountButGetANote() {
        Owned low = book("slot0", Map.of("minecraft:sharpness", 4), 0, 4);
        Coverage.Result r = Coverage.choose(0, SWORD, List.of(low));
        assertTrue(r.used().isEmpty());
        assertEquals(1, r.partials().size());
        assertEquals("minecraft:sharpness", r.partials().get(0).id());
        assertEquals(4, r.partials().get(0).has());
        assertEquals(5, r.partials().get(0).needs());
    }

    @Test
    void unusablePiecesAreSkipped() {
        Owned clash = new Owned("slot0", Map.of("minecraft:sharpness", 5, "minecraft:smite", 5), 0, 10, false);
        Coverage.Result r = Coverage.choose(0, SWORD, List.of(clash));
        assertTrue(r.used().isEmpty());
        assertEquals(4, r.missing().size());
    }

    @Test
    void piecesThatHelpWithNothingAreIgnored() {
        Owned other = book("slot0", Map.of("minecraft:efficiency", 5), 0, 5);
        Coverage.Result r = Coverage.choose(0, SWORD, List.of(other));
        assertTrue(r.used().isEmpty());
        assertEquals(4, r.pieces().size());
    }

    @Test
    void theObjectsWorkPenaltyIsCounted() {
        Coverage.Result blank = Coverage.choose(0, List.of(new Need("minecraft:mending", 1, 2)), List.of());
        Coverage.Result used = Coverage.choose(7, List.of(new Need("minecraft:mending", 1, 2)), List.of());
        assertEquals(2, blank.plan().totalCost());
        assertEquals(9, used.plan().totalCost());
        assertEquals(15, used.plan().finalPwp());
    }

    @Test
    void nothingNeededMeansAnEmptyPlan() {
        Coverage.Result r = Coverage.choose(1, List.of(), List.of(book("slot0", Map.of("minecraft:sharpness", 5), 0, 5)));
        assertTrue(r.missing().isEmpty());
        assertTrue(r.used().isEmpty());
        assertEquals(0, r.plan().totalCost());
    }
}
