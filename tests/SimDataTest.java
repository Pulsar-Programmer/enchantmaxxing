import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.aom.ds.*;

/** The solver's input values: what an enchantment costs on a book. */
class SimDataTest {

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

    @Test
    void simItemKeepsItsStartingPenalty() {
        assertEquals(3, new SimItem(3, "OBJ").pwp);
    }
}
