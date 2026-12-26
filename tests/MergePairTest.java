import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.aom.MergePair;
import net.nosam08.enchantmaxxing.ui.*;

/** Merge steps and spacing of the nested boxes in the anvil order menu. */
class MergePairTest {
    private static UIComponent item() {
        return UIContainers.horizontalFlow(Sizing.fixed(16), Sizing.fixed(16));
    }

    @Test
    void plainItemsAreTheFirstStep() {
        assertEquals(1, new MergePair(item(), item()).step());
    }

    @Test
    void outerPairComesAfterEverythingInsideIt() {
        var tool = new MergePair(new MergePair(item(), item()), item());
        var books = new MergePair(item(), item());
        assertEquals(2, tool.step());
        assertEquals(1, books.step());
        assertEquals(3, new MergePair(tool, books).step());
    }

    @Test
    void deepNestingStillBuilds() {
        var pair = new MergePair(item(), item());
        for (int i = 0; i < 8; i++) pair = new MergePair(pair, item());
        assertEquals(9, pair.step());
    }

    @Test
    void nestedBoxesDoNotTouch() {
        var left = new MergePair(item(), item());
        var right = new MergePair(item(), item());
        var outer = new MergePair(left, right);
        outer.inflate(Size.of(500, 500));
        assertTrue(left.x() > outer.x() + 1);
        assertTrue(left.y() > outer.y() + 1);
        assertTrue(right.x() > left.x() + left.width());
        assertTrue(right.x() + right.width() < outer.x() + outer.width() - 1);
    }
}
