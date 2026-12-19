import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import net.nosam08.enchantmaxxing.*;

class TupleTest {
    @Test
    void holdsBothValues() {
        var t = new Tuple<>("order", 42);
        assertEquals("order", t.getA());
        assertEquals(42, t.getB());
    }

    @Test
    void settersReplaceValues() {
        var t = new Tuple<>("a", 1);
        t.setA("b");
        t.setB(2);
        assertEquals("b", t.getA());
        assertEquals(2, t.getB());
    }

    @Test
    void allowsNulls() {
        var t = new Tuple<String, Integer>(null, null);
        assertNull(t.getA());
        assertNull(t.getB());
    }
}
