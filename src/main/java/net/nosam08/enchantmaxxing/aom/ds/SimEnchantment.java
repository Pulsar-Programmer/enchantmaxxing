package net.nosam08.enchantmaxxing.aom.ds;

import net.minecraft.world.item.enchantment.EnchantmentInstance;

/** Represents the data structure of an enchantment that tracks its cost throughout. */
public class SimEnchantment {
    public Integer
    pwp,
    cost;
    public String identifier;

    public SimEnchantment(Integer pwp, Integer cost, String identifier){
        this.pwp = pwp;
        this.cost = cost;
        this.identifier = identifier;
    }

    /** Creates a new SimEnchantment from the Enchantment and a level. */
    public static SimEnchantment from_enchantment(EnchantmentInstance enchantment){   
        var cost = Math.max(1, enchantment.enchantment().value().getAnvilCost() / 2) * enchantment.level();
        return new SimEnchantment(0, cost, enchantment.enchantment().getRegisteredName() + ";" + enchantment.level());
    }
}
