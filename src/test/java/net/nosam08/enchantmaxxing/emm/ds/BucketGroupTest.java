package net.nosam08.enchantmaxxing.emm.ds;

import static net.nosam08.enchantmaxxing.testutil.Buckets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

class BucketGroupTest {

    @Test
    void fromInsertMakesPivotBucketAndRestBucket() {
        var g = BucketGroup.from_insert(e("A"), list("BC"));
        assertEquals(2, g.inner.size());
        assertEquals("A", letters(g.inner.get(0).inner));
        assertEquals("BC", letters(g.inner.get(1).inner));
    }

    @Test
    void fromInsertWithNoRestIsOneBucket() {
        var g = BucketGroup.from_insert(e("A"), new ArrayList<>());
        assertEquals(1, g.inner.size());
        assertEquals("A", letters(g.inner.get(0).inner));
    }

    @Test
    void generallyContains() {
        var g = group("A|BCD|G");
        for (var c : "ABCDG".toCharArray()) assertTrue(g.generally_contains(e(Character.toString(c))));
        assertFalse(g.generally_contains(e("Z")));
    }

    @Test
    void minifuseWithAlreadyKnownSecondaryInOtherBucketChangesNothing() {
        var g = group("A|BC");
        g.minifuse(e("B"), e("A"));
        assertEquals(set("A", "BC"), shape(g));
    }

    @Test
    void minifuseWithNewSecondaryDoesOppositeArchetypesAndSubstitution() {
        // B is incompatible with a new enchantment D. D joins every bucket without B (A -> AD),
        // and every bucket with B gets a copy with D in B's place (BC -> BC + CD).
        var g = group("A|BC");
        g.minifuse(e("B"), e("D"));
        assertEquals(set("AD", "BC", "CD"), shape(g));
    }

    @Test
    void minifuseDriveSplitsABucketHoldingBothEnchantments() {
        // After the previous step, B turns out to be incompatible with C, which shares its bucket.
        var g = group("A|BC");
        g.minifuse(e("B"), e("D"));
        g.minifuse(e("B"), e("C"));
        // BC splits into B and C; C alone is dropped because CD already covers it.
        assertEquals(set("AD", "CD", "B"), shape(g));
    }

    @Test
    void checkElimSubsetsRemovesContainedBucketsFromBothLists() {
        var first = new ArrayList<>(Arrays.asList(bucket("ABC"), bucket("BC"), bucket("GH")));
        var second = new ArrayList<>(Arrays.asList(bucket("AB"), bucket("BCDGH"), bucket("EF")));
        BucketGroup.check_elim_subsets(first, second);

        var firstLetters = first.stream().map(b -> letters(b.inner)).toList();
        var secondLetters = second.stream().map(b -> letters(b.inner)).toList();
        assertEquals(java.util.List.of("ABC"), firstLetters);
        assertEquals(java.util.List.of("BCDGH", "EF"), secondLetters);
    }

    @Test
    void checkElimSubsetsDropsDuplicatesFromTheFirstList() {
        var first = new ArrayList<>(Arrays.asList(bucket("AB")));
        var second = new ArrayList<>(Arrays.asList(bucket("AB")));
        BucketGroup.check_elim_subsets(first, second);
        assertTrue(first.isEmpty());
        assertEquals(1, second.size());
    }

    @Test
    void toVecKeepsBucketOrder() {
        var g = group("A|BC|D");
        var v = g.to_vec();
        assertEquals(3, v.size());
        assertEquals("A", letters(v.get(0)));
        assertEquals("BC", letters(v.get(1)));
        assertEquals("D", letters(v.get(2)));
    }

    @Test
    void displaySeparatesBuckets() {
        assertEquals("", new BucketGroup().display());
        var d = group("A|B|C").display();
        assertEquals(2, d.split(" \\| ", -1).length - 1, d);
        assertFalse(d.endsWith(" | "));
    }
}
