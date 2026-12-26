package net.nosam08.enchantmaxxing.emm;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;

/** A menu for choosing an item's enchantments, whichever style it is drawn in. */
public interface EnchantmentChooser {

    /** The enchantment under the mouse, or {@code null}. */
    @Nullable
    Holder<Enchantment> hovered_enchantment();
}
