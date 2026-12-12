package net.nosam08.enchantmaxxing.aom.graph;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.testutil.Mc;

/**
 * Parsing and layout of the combine-order tree. Leaves here use item ids and OBJ, which resolve
 * without a world; enchantment leaves ("id;level") need a live connection and are not covered.
 */
class OrderNodeTest {
    static ItemStack obj;

    @BeforeAll
    static void setUp() {
        Mc.boot();
        obj = new ItemStack(Items.DIAMOND_SWORD);
    }

    private static OrderNode parse(String order) {
        return OrderNode.parse(new OrderString(obj, order, 0));
    }

    @Test
    void bareObjIsASingleLeaf() {
        var n = parse("OBJ");
        assertTrue(n.leaf);
        assertSame(obj, n.stack);
    }

    @Test
    void simplePair() {
        var n = parse("(OBJ,minecraft:book)");
        assertFalse(n.leaf);
        assertTrue(n.left.leaf);
        assertSame(obj, n.left.stack);
        assertTrue(n.right.leaf);
        assertSame(Items.BOOK, n.right.stack.getItem());
    }

    @Test
    void nestedLeftAndRight() {
        // ((OBJ, book), (stick, diamond))
        var n = parse("((OBJ,minecraft:book),(minecraft:stick,minecraft:diamond))");
        assertFalse(n.leaf);
        assertFalse(n.left.leaf);
        assertFalse(n.right.leaf);
        assertSame(obj, n.left.left.stack);
        assertSame(Items.BOOK, n.left.right.stack.getItem());
        assertSame(Items.STICK, n.right.left.stack.getItem());
        assertSame(Items.DIAMOND, n.right.right.stack.getItem());
    }

    @Test
    void layoutAssignsDepthsAndCentersParents() {
        var n = parse("((OBJ,minecraft:book),minecraft:stick)");
        OrderNode.layout(n);

        assertEquals(0, n.depth);
        assertEquals(1, n.left.depth);
        assertEquals(1, n.right.depth);
        assertEquals(2, n.left.left.depth);
        assertEquals(2, n.left.right.depth);

        // Leaves get consecutive columns left to right; parents sit between their children.
        assertEquals(0.0, n.left.left.col);
        assertEquals(1.0, n.left.right.col);
        assertEquals(2.0, n.right.col);
        assertEquals(0.5, n.left.col);
        assertEquals(1.25, n.col);

        assertEquals(2.0, OrderNode.max_column(n));
        assertEquals(2, OrderNode.max_depth(n));
    }

    @Test
    void collectIsPreOrder() {
        var n = parse("((OBJ,minecraft:book),minecraft:stick)");
        var out = new ArrayList<OrderNode>();
        OrderNode.collect(n, out);
        assertEquals(5, out.size());
        assertSame(n, out.get(0));
        assertSame(n.left, out.get(1));
        assertSame(n.left.left, out.get(2));
        assertSame(n.left.right, out.get(3));
        assertSame(n.right, out.get(4));
    }
}
