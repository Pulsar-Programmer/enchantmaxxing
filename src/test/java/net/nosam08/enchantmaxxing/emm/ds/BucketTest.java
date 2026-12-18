package net.nosam08.enchantmaxxing.emm.ds;

import static net.nosam08.enchantmaxxing.testutil.Buckets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.config.CurseOrderOptions;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.testutil.Mc;

class BucketTest {

    @Test
    void constructors() {
        assertTrue(new Bucket().inner.isEmpty());
        assertEquals("ABC", letters(new Bucket(list("ABC")).inner));
        assertEquals("AB", letters(new Bucket(new HashSet<>(list("ABA"))).inner));
    }

    @Test
    void cloneIsIndependent() {
        var b = bucket("AB");
        var c = b.clone();
        c.inner.add(e("C"));
        assertEquals("AB", letters(b.inner));
        assertEquals("ABC", letters(c.inner));
    }

    @Test
    void replaceSwapsOneEnchantment() {
        var b = bucket("AB");
        b.replace(e("A"), e("Z"));
        assertEquals("BZ", letters(b.inner));
    }

    @Test
    void replaceOfMissingEnchantmentStillAdds() {
        var b = bucket("AB");
        b.replace(e("Q"), e("Z"));
        assertEquals("ABZ", letters(b.inner));
    }

    @Test
    void supersetChecks() {
        var abc = bucket("ABC");
        assertTrue(abc.is_superset_of(bucket("AB")));
        assertTrue(abc.is_superset_of(bucket("ABC")));
        assertTrue(abc.is_superset_of(new Bucket()));
        assertFalse(abc.is_superset_of(bucket("AD")));
        assertFalse(bucket("AB").is_superset_of(abc));
    }

    @Test
    void displayAndName() {
        assertEquals("", new Bucket().display());
        assertEquals("", new Bucket().name());

        var b = bucket("AB");
        var display = b.display();
        assertEquals(1, display.split(", ", -1).length - 1, "one separator between two entries: " + display);
        assertFalse(display.endsWith(", "));

        var name = b.name();
        assertTrue(name.endsWith(";"));
        assertEquals(2, name.chars().filter(c -> c == ';').count());
    }

    @Test
    void toVecCursesWithoutOrderingReturnsEverything() {
        Mc.boot();
        var previous = EnchantifyClient.CONFIG.curse_order;
        try {
            EnchantifyClient.CONFIG.curse_order = CurseOrderOptions.RANDOM;
            var out = bucket("ABC").to_vec_curses(null);
            assertEquals("ABC", letters(out));
        } finally {
            EnchantifyClient.CONFIG.curse_order = previous;
        }
    }
}
