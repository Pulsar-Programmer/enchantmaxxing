import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.ds.*;

/** ArchetypesInsert and ComparePool. */
class SmallStructuresTest extends Buckets {

    @Test
    void prepareRegistersAnEmptySet() {
        var ai = new ArchetypesInsert();
        assertNull(ai.exclusive_set(e("A")));
        ai.prepare(e("A"));
        assertNotNull(ai.exclusive_set(e("A")));
        assertTrue(ai.exclusive_set(e("A")).isEmpty());
    }

    @Test
    void oaInsertPreparesMissingKeys() {
        var ai = new ArchetypesInsert();
        ai.oa_insert(e("A"), e("B"));
        ai.oa_insert(e("A"), e("C"));
        ai.oa_insert(e("A"), e("B"));
        assertEquals("BC", letters(ai.exclusive_set(e("A"))));
        assertNull(ai.exclusive_set(e("B")), "oa_insert is one-directional");
    }

    @Test
    void prepareKeepsAnExistingSet() {
        // build_from_start/global_archetypes call prepare() for every enchantment in turn, so a
        // reverse entry inserted earlier for a later enchantment must survive when that one is reached.
        var ai = new ArchetypesInsert();
        ai.oa_insert(e("A"), e("B"));
        ai.prepare(e("A"));
        assertEquals("B", letters(ai.exclusive_set(e("A"))));
        ai.prepare(e("C"));
        assertTrue(ai.exclusive_set(e("C")).isEmpty());
    }

    @Test
    void tryGetReturnsEmptyOutOfRange() {
        var l = new ArrayList<>(List.of("x", "y"));
        assertEquals("y", ComparePool.try_get(l, 1).orElseThrow());
        assertTrue(ComparePool.try_get(l, 2).isEmpty());
        assertTrue(ComparePool.try_get(l, -1).isEmpty());
    }

    @Test
    void comparePoolFindsTiesForTheSmallestId() {
        var a = e("A");
        var b = e("B");
        var low = ComparePool.id(a) <= ComparePool.id(b) ? a : b;
        var high = low == a ? b : a;

        var pool = new ComparePool();
        assertTrue(pool.is_empty());

        var data = new ArrayList<>(Arrays.asList(
            new ArrayList<>(List.of(high)),
            new ArrayList<>(List.of(low)),
            new ArrayList<>(List.of(low))));
        pool.load(new ArrayList<>(List.of(0, 0, 0)), data);
        assertFalse(pool.is_empty());
        if (ComparePool.id(a) != ComparePool.id(b)) {
            assertEquals(List.of(1, 2), pool.get_smallest());
        }

        // Past the end of every bucket: nothing left to compare.
        pool.load(new ArrayList<>(List.of(1, 1, 1)), data);
        assertTrue(pool.is_empty());
        assertTrue(pool.get_smallest().isEmpty());
    }
}
