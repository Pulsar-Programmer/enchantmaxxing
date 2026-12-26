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
import net.minecraft.tags.EnchantmentTags;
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
        return bookCostPerLevel(e) * e.value().getMaxLevel();
    }

    /** Anvil levels per enchantment level from a book: half of what it costs from an item. */
    static int bookCostPerLevel(Holder<Enchantment> e) {
        return Math.max(1, e.value().getAnvilCost() / 2);
    }

    /** The name for a rarity weight, which is how often tables and loot pick the enchantment. */
    static String rarityKey(int weight) {
        if (weight >= 10) return "enchantify.info.rarity.common";
        if (weight >= 5) return "enchantify.info.rarity.uncommon";
        if (weight >= 2) return "enchantify.info.rarity.rare";
        return "enchantify.info.rarity.very_rare";
    }

    /** The equipment slots it works in, e.g. {@code mainhand}. */
    static List<String> slots(Holder<Enchantment> e) {
        return e.value().definition().slots().stream().map(slot -> slot.getSerializedName()).toList();
    }

    /** A colored tag; {@code key} is its translation key. */
    record Flag(String key, int color) {}

    static List<Flag> flags(Holder<Enchantment> e) {
        List<Flag> flags = new ArrayList<>();
        if (e.is(EnchantmentTags.CURSE)) flags.add(new Flag("enchantify.info.flag.curse", 0xFFFA655D));
        if (e.is(EnchantmentTags.TREASURE)) flags.add(new Flag("enchantify.info.flag.treasure", 0xFFFFC94A));
        if (e.is(EnchantmentTags.IN_ENCHANTING_TABLE)) flags.add(new Flag("enchantify.info.flag.table", 0xFFB58CFF));
        if (e.is(EnchantmentTags.TRADEABLE)) flags.add(new Flag("enchantify.info.flag.tradeable", 0xFF6BDB6B));
        if (e.is(EnchantmentTags.ON_RANDOM_LOOT)) flags.add(new Flag("enchantify.info.flag.loot", 0xFF5FC8E8));
        return flags;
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
