import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.config.CurseOrderOptions;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.ds.*;

class BucketTest extends Buckets {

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
