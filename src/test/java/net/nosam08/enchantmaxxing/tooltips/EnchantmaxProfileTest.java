package net.nosam08.enchantmaxxing.tooltips;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;

import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;
import net.nosam08.enchantmaxxing.testutil.Mc;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;

class EnchantmaxProfileTest {

    @Test
    void emptyByDefault() {
        assertTrue(new EnchantmaxProfile().profile.isEmpty());
    }

    @Test
    void flattensTheMenuSelection() {
        var reg = new Mc.Enchants();
        var sharp = reg.add("sharpness", 2, 5);
        var unb = reg.add("unbreaking", 2, 3);
        var mend = reg.add("mending", 4, 1);

        // group index -> (selected bucket, enchantment -> (level, button))
        var selection = new HashMap<Integer, Tuple<Integer, HashMap<Holder<Enchantment>, Tuple<Integer, EnchantmentButton>>>>();
        var g0 = new HashMap<Holder<Enchantment>, Tuple<Integer, EnchantmentButton>>();
        g0.put(sharp, new Tuple<>(5, null));
        var g1 = new HashMap<Holder<Enchantment>, Tuple<Integer, EnchantmentButton>>();
        g1.put(unb, new Tuple<>(3, null));
        g1.put(mend, new Tuple<>(1, null));
        selection.put(0, new Tuple<>(0, g0));
        selection.put(1, new Tuple<>(1, g1));

        var profile = new EnchantmaxProfile(selection);
        assertEquals(3, profile.profile.size());
        assertEquals(
            new HashSet<>(java.util.List.of(new EnchantmentInstance(sharp, 5), new EnchantmentInstance(unb, 3),
                new EnchantmentInstance(mend, 1))),
            new HashSet<>(profile.profile));
    }
}
