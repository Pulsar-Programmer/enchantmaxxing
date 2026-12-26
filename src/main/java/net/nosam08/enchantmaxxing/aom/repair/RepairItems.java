package net.nosam08.enchantmaxxing.aom.repair;

import java.util.Optional;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.nosam08.enchantmaxxing.aom.graph.PlanItems;

/**
 * Ties a {@link RepairGuide} to the game: the finished item's max durability, whether it repairs
 * itself with XP, what a second enchanted copy would charge, and its repair material.
 */
final class RepairItems {
    private RepairItems() {}

    /** What repairing the plan's finished item costs, by Mending or by anvil. */
    static RepairGuide guide(PlanItems items) {
        ItemStack done = items.stack(items.plan.root);
        int max = done.isDamageableItem() ? done.getMaxDamage() : 0;
        return RepairGuide.of(items.plan.final_pwp(), max, mends(done), copy_enchant_cost(done), items.plan.rules);
    }

    /**
     * Whether the item repairs itself with XP: Mending, or any modded enchantment that carries
     * vanilla's {@code repair_with_xp} effect.
     */
    private static boolean mends(ItemStack stack) {
        var enchants = stack.getEnchantments();
        for (var holder : enchants.keySet()) {
            if (holder.value().effects().has(EnchantmentEffectComponents.REPAIR_WITH_XP)) return true;
        }
        return false;
    }

    /**
     * What a second copy with the same enchantments would charge as the anvil's right item. Matching
     * levels go up one (capped at the max), and an item, unlike a book, pays the full anvil cost.
     */
    private static int copy_enchant_cost(ItemStack stack) {
        var enchants = stack.getEnchantments();
        int cost = 0;
        for (var holder : enchants.keySet()) {
            Enchantment enchantment = holder.value();
            int level = Math.min(enchants.getLevel(holder) + 1, enchantment.getMaxLevel());
            cost += enchantment.getAnvilCost() * level;
        }
        return cost;
    }

    /** One unit of the item's repair material, such as a diamond for diamond gear, if it has one. */
    static Optional<ItemStack> material(PlanItems items) {
        var repairable = items.stack(items.plan.root).get(DataComponents.REPAIRABLE);
        if (repairable == null) return Optional.empty();
        return repairable.items().stream().findFirst().map(holder -> new ItemStack(holder, 1));
    }
}
