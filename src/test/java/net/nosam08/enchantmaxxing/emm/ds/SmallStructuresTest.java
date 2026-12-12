package net.nosam08.enchantmaxxing.emm.ds;

import static net.nosam08.enchantmaxxing.testutil.Buckets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.Tuple;

/** ArchetypesInsert, ComparePool and MenuInstructions. */
class SmallStructuresTest {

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
    void prepareResetsAnExistingSet() {
        // build_from_start/global_archetypes call prepare() for every enchantment in turn, so a
        // reverse entry inserted earlier for a later enchantment is wiped when that one is reached.
        var ai = new ArchetypesInsert();
        ai.oa_insert(e("A"), e("B"));
        ai.prepare(e("A"));
        assertTrue(ai.exclusive_set(e("A")).isEmpty());
    }

    @Test
    void archetypesDisplayHasOneLinePerKey() {
        var ai = new ArchetypesInsert();
        ai.oa_insert(e("A"), e("B"));
        ai.prepare(e("C"));
        assertEquals(2, ai.display().split("\n").length);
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

    @Test
    void comparePoolIdIsTheHashCode() {
        assertEquals(e("A").hashCode(), ComparePool.id(e("A")));
    }

    @Test
    void menuInstructionsSampleDisplay() {
        var mi = new MenuInstructions();
        assertEquals("", mi.sample_display());

        var bucket = new ArrayList<Tuple<net.minecraft.world.item.enchantment.Enchantment, Integer>>();
        bucket.add(new Tuple<>(e("A"), 2));
        var group = new ArrayList<ArrayList<Tuple<net.minecraft.world.item.enchantment.Enchantment, Integer>>>();
        group.add(bucket);
        mi.rows.add(group);

        var out = mi.sample_display();
        assertTrue(out.contains(";2 "), out);
        assertTrue(out.contains("***"), out);
        assertTrue(out.contains("-----------------"), out);
    }
}
