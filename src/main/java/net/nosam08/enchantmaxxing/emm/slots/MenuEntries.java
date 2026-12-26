package net.nosam08.enchantmaxxing.emm.slots;

import java.util.Comparator;
import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;

/**
 * The enchantments the DRG and Star Chart menus offer. They skip {@link EnchantmaxBuilder#build_direct},
 * which works out combinations they have no use for: over a second's work with a lot of enchantment mods.
 */
public final class MenuEntries {
    private MenuEntries() {}

    /** In registry order, so everything is in the same place each time. Empty outside a world. */
    public static List<Holder<Enchantment>> of(ItemStack item) {
        Registry<Enchantment> registry;
        try {
            registry = EnchantmaxBuilder.all_enchantments();
        } catch (Exception e) {
            return List.of();
        }
        return EnchantmaxBuilder.menu_entries(item, registry).stream()
            .sorted(Comparator.comparingInt(holder -> registry.getId(holder.value()))).toList();
    }
}
