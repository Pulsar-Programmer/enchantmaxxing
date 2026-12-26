package net.nosam08.enchantmaxxing.info;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;

/** What the viewer shows about an enchantment, read from its definition so modded ones work too. */
final class EnchantmentFacts {
    private EnchantmentFacts() {}

    static List<Holder<Enchantment>> all() {
        var registry = EnchantmaxBuilder.all_enchantments();
        List<Holder<Enchantment>> all = new ArrayList<>();
        for (var enchantment : registry) all.add(registry.wrapAsHolder(enchantment));
        return all;
    }

    /** Every enchantment by namespace: Minecraft's first, then alphabetically. */
    static Map<String, List<Holder<Enchantment>>> byMod() {
        var groups = new TreeMap<String, List<Holder<Enchantment>>>(
            Comparator.comparing((String mod) -> !mod.equals("minecraft")).thenComparing(Comparator.naturalOrder()));
        for (var enchantment : all()) {
            groups.computeIfAbsent(namespace(enchantment), mod -> new ArrayList<>()).add(enchantment);
        }
        return groups;
    }

    static String namespace(Holder<Enchantment> e) {
        return e.getRegisteredName().split(":")[0];
    }

    /** The mod's display name, or the namespace itself for a data pack. */
    static String modName(String namespace) {
        return FabricLoader.getInstance().getModContainer(namespace)
            .map(mod -> mod.getMetadata().getName())
            .orElse(namespace);
    }

    /** The text under the key the Enchantment Descriptions mod made a convention, if anything provides it. */
    @Nullable
    static Component description(Holder<Enchantment> e) {
        String key = "enchantment." + e.getRegisteredName().replace(':', '.') + ".desc";
        return Language.getInstance().has(key) ? Component.translatable(key) : null;
    }

    /** Levels a max-level book adds at the anvil, before work penalties. */
    static int bookCost(Holder<Enchantment> e) {
        return Math.max(1, e.value().getAnvilCost() / 2) * e.value().getMaxLevel();
    }

    /** The enchantments that can't share an item with this one, respecting compat mods and Force Combinable. */
    static List<Holder<Enchantment>> incompatible(Holder<Enchantment> e) {
        return all().stream()
            .filter(other -> !other.getRegisteredName().equals(e.getRegisteredName()))
            .filter(other -> EnchantmaxBuilder.actually_exclusive(e, other))
            .sorted(Comparator.comparing(other -> other.value().description().getString()))
            .toList();
    }

    /** One of each item the enchantment goes on. */
    static List<ItemStack> items(Holder<Enchantment> e) {
        return e.value().definition().supportedItems().stream().map(item -> new ItemStack(item.value())).toList();
    }
}
