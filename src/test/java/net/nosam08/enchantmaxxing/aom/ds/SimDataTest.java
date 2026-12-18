package net.nosam08.enchantmaxxing.aom.ds;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.testutil.Mc;

class SimDataTest {

    @Test
    void mergedEnchantmentAdvancesTheHigherPenaltyAndSumsCosts() {
        var x = new SimEnchantment(1, 4, "a");
        var y = new SimEnchantment(3, 2, "b");
        var m = SimEnchantment.merged(x, y);
        assertEquals(7, m.pwp); // adv(max(1, 3)) = 3 * 2 + 1
        assertEquals(6, m.cost);
        assertEquals("(a,b)", m.identifier);
    }

    @Test
    void simEnchantmentCloneIsIndependent() {
        var x = new SimEnchantment(1, 4, "a");
        var c = x.clone();
        c.pwp = 9;
        c.cost = 9;
        c.identifier = "z";
        assertEquals(1, x.pwp);
        assertEquals(4, x.cost);
        assertEquals("a", x.identifier);
    }

    @Test
    void simItemCloneIsIndependent() {
        var o = new SimItem(3, "OBJ");
        var c = o.clone();
        c.pwp = 7;
        c.identifier = "X";
        assertEquals(3, o.pwp);
        assertEquals("OBJ", o.identifier);
    }

    @Test
    void combineReportsThePriceAndAdvancesTheItem() {
        var o = new SimItem(1, "OBJ");
        var x = new SimEnchantment(3, 5, "sharpness;5");
        var report = SimReport.combine(o, x);

        assertEquals(1, report.pwp1);
        assertEquals(3, report.pwp2);
        assertEquals(5, report.sacrifice);
        assertEquals("(OBJ,sharpness;5)", report.operation);

        assertEquals(3, o.pwp); // adv(1)
        assertEquals("(OBJ,sharpness;5)", o.identifier);
        // The sacrifice itself is left alone.
        assertEquals(3, x.pwp);
        assertEquals(5, x.cost);
    }

    @Test
    void fromEnchantmentUsesHalfTheAnvilCostPerLevel() {
        var reg = new Mc.Enchants();
        var sharp = reg.add("sharpness", 2, 5);   // book cost 1 per level
        var heavy = reg.add("heavy", 8, 4);       // book cost 4 per level
        var cheap = reg.add("cheap", 1, 1);       // 1 / 2 rounds to 0, floored at 1

        var s = SimEnchantment.from_enchantment(new EnchantmentInstance(sharp, 5));
        assertEquals(0, s.pwp);
        assertEquals(5, s.cost);
        assertEquals("minecraft:sharpness;5", s.identifier);

        assertEquals(12, SimEnchantment.from_enchantment(new EnchantmentInstance(heavy, 3)).cost);
        assertEquals(1, SimEnchantment.from_enchantment(new EnchantmentInstance(cheap, 1)).cost);
    }
}
