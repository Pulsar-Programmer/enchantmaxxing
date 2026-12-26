import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;
import net.nosam08.enchantmaxxing.aom.actors.*;

/** The solved-order cache: its key, seeding/peeking, and the background solver. */
class AnvilOrderingCacheTest {
    static Mc.Enchants reg;
    static Holder.Reference<Enchantment> sharpness, unbreaking, mending;

    @BeforeAll
    static void setUp() {
        Mc.boot();
        reg = new Mc.Enchants();
        sharpness = reg.add("sharpness", 2, 5);
        unbreaking = reg.add("unbreaking", 2, 3);
        mending = reg.add("mending", 4, 1);
    }

    private static EnchantmaxProfile profile(EnchantmentInstance... entries) {
        var p = new EnchantmaxProfile();
        for (var e : entries) p.profile.add(e);
        return p;
    }

    private static ItemStackKey sword(int repairCost) {
        var stack = new ItemStack(Items.DIAMOND_SWORD);
        if (repairCost > 0) stack.set(DataComponents.REPAIR_COST, repairCost);
        return new ItemStackKey(stack);
    }

    @Test
    void serializeEnchantmentIsIdAndLevel() {
        assertEquals("minecraft:sharpness;5", AnvilOrdering.serialize_enchantment(new EnchantmentInstance(sharpness, 5)));
    }

    @Test
    void signatureIgnoresProfileOrder() {
        var a = profile(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(unbreaking, 3));
        var b = profile(new EnchantmentInstance(unbreaking, 3), new EnchantmentInstance(sharpness, 5));
        assertEquals(AnvilOrdering.signature(sword(0), a), AnvilOrdering.signature(sword(0), b));
    }

    @Test
    void signatureContainsItemPenaltyAndEntries() {
        var p = profile(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));
        assertEquals("minecraft:diamond_sword|3|minecraft:mending;1,minecraft:sharpness;5",
            AnvilOrdering.signature(sword(3), p));
    }

    @Test
    void signatureChangesWithLevelItemOrPenalty() {
        var p5 = profile(new EnchantmentInstance(sharpness, 5));
        var p4 = profile(new EnchantmentInstance(sharpness, 4));
        assertNotEquals(AnvilOrdering.signature(sword(0), p5), AnvilOrdering.signature(sword(0), p4));
        assertNotEquals(AnvilOrdering.signature(sword(0), p5), AnvilOrdering.signature(sword(1), p5));
        assertNotEquals(AnvilOrdering.signature(sword(0), p5),
            AnvilOrdering.signature(new ItemStackKey(new ItemStack(Items.IRON_SWORD)), p5));
    }

    @Test
    void seedThenPeekAndCached() {
        var key = sword(7);
        var p = profile(new EnchantmentInstance(unbreaking, 2));
        assertNull(AnvilOrdering.peek(key, p));
        assertNull(AnvilOrdering.cached(key, p));

        AnvilOrdering.seed(key, p, "(OBJ,minecraft:unbreaking;2)", 9);

        var peeked = AnvilOrdering.peek(key, p);
        assertEquals("(OBJ,minecraft:unbreaking;2)", peeked.getA());
        assertEquals(9, peeked.getB());

        var cached = AnvilOrdering.cached(key, p);
        assertEquals("(OBJ,minecraft:unbreaking;2)", cached.ordering);
        assertEquals(9, cached.cost);
        assertSame(Items.DIAMOND_SWORD, cached.object.getItem());

        // request() answers from the cache without starting a solve.
        var requested = AnvilOrdering.request(key, p);
        assertNotNull(requested);
        assertEquals(9, requested.cost);
        assertFalse(AnvilOrdering.is_loading(key, p));
    }

    @Test
    void requestSolvesInTheBackground() throws InterruptedException {
        var key = sword(1);
        var p = profile(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(unbreaking, 3),
            new EnchantmentInstance(mending, 1));
        assertNull(AnvilOrdering.peek(key, p));

        var first = AnvilOrdering.request(key, p);
        long deadline = System.currentTimeMillis() + 30_000;
        while (AnvilOrdering.peek(key, p) == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        var solved = AnvilOrdering.peek(key, p);
        assertNotNull(solved, "background solve never finished");
        if (first != null) {
            // Only possible if the solve finished before request() returned; still must agree.
            assertEquals(solved.getB(), first.cost);
        }

        // Same answer as solving directly on this thread.
        var e = new java.util.ArrayList<net.nosam08.enchantmaxxing.aom.ds.SimEnchantment>();
        for (var x : p.profile) e.add(net.nosam08.enchantmaxxing.aom.ds.SimEnchantment.from_enchantment(x));
        var direct = AnvilOrdering.solve(new net.nosam08.enchantmaxxing.aom.ds.SimItem(1, "OBJ"), e);
        assertEquals(direct.getB(), solved.getB());
        assertEquals(direct.getA(), solved.getA());

        // Wait for the pending flag to clear too (it is removed right after the result is stored).
        while (AnvilOrdering.is_loading(key, p) && System.currentTimeMillis() < deadline) Thread.sleep(10);
        assertFalse(AnvilOrdering.is_loading(key, p));
        assertNotNull(AnvilOrdering.request(key, p));
    }

    @Test
    void cancelStopsTheSolveAndFreesTheThread() throws InterruptedException {
        // 18 enchantments take far longer than the deadline below allows for the small one behind them.
        var big = new EnchantmaxProfile();
        for (int i = 0; i < 18; i++) big.profile.add(new EnchantmentInstance(reg.add("cancel_" + i, 1 + i % 4, 5), 5));
        var small = profile(new EnchantmentInstance(sharpness, 3), new EnchantmentInstance(mending, 1));
        var key = sword(15);

        assertNull(AnvilOrdering.request(key, big));
        Thread.sleep(200); // let it get going
        assertTrue(AnvilOrdering.is_loading(key, big));
        AnvilOrdering.request(key, small);
        AnvilOrdering.cancel(key, big);
        assertFalse(AnvilOrdering.is_loading(key, big));

        long deadline = System.currentTimeMillis() + 2_000;
        while (AnvilOrdering.peek(key, small) == null && System.currentTimeMillis() < deadline) Thread.sleep(10);
        assertNotNull(AnvilOrdering.peek(key, small), "the cancelled solve still holds the thread");
        assertNull(AnvilOrdering.peek(key, big));
    }
}
