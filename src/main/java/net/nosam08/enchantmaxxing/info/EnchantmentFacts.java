package net.nosam08.enchantmaxxing.info;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.locale.Language;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;

/**
 * Plain helpers that turn an enchantment into the facts the {@link EnchantmentInfoMenu} shows.
 * Nothing here builds UI; everything is read from the enchantment's data-driven definition and the
 * client's enchantment registry, so modded and data-pack enchantments work the same as vanilla ones.
 */
public final class EnchantmentFacts {
    private EnchantmentFacts() {}

    /** Most item icons listed under "Applies to"; tag-wide enchantments (e.g. Unbreaking) can match hundreds. */
    public static final int MAX_ITEMS = 64;

    /** A short colored tag such as "Curse" or "Treasure". {@code key} is a lang key. */
    public record Flag(String key, int color) {
        public Component label() {
            return Component.translatable(this.key);
        }
    }

    /** The lowest and highest enchanting-table level cost for one enchantment level. */
    public record CostRange(int level, int min, int max) {}

    // ---------------------------------------------------------------- identity

    /** The full id, e.g. {@code minecraft:sharpness}. */
    public static String id(Holder<Enchantment> e) {
        return e.getRegisteredName();
    }

    /** The id's namespace, e.g. {@code minecraft}. */
    public static String namespace(Holder<Enchantment> e) {
        String id = id(e);
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft" : id.substring(0, colon);
    }

    /** The id's path, e.g. {@code sharpness}. */
    public static String path(Holder<Enchantment> e) {
        String id = id(e);
        int colon = id.indexOf(':');
        return colon < 0 ? id : id.substring(colon + 1);
    }

    /**
     * The name of whatever adds this enchantment: "Minecraft" for vanilla, the mod's display name when
     * a loaded mod has the namespace as its id, otherwise the namespace marked as coming from a data pack.
     */
    public static String modName(Holder<Enchantment> e) {
        String ns = namespace(e);
        if (ns.equals("minecraft")) {
            return "Minecraft";
        }
        return FabricLoader.getInstance().getModContainer(ns)
            .map(container -> container.getMetadata().getName())
            .orElseGet(() -> ns + " (" + Component.translatable("enchantify.info.data_pack").getString() + ")");
    }

    /**
     * The enchantment's description, or {@code null} if no loaded language file has one. First tries
     * {@code enchantment.<ns>.<path>.desc} (the key used by the Enchantment Descriptions mod and many
     * mods that support it), then the mod's own {@code enchantify.description.<ns>.<path>}.
     */
    @Nullable
    public static Component description(Holder<Enchantment> e) {
        String ns = namespace(e);
        String path = path(e);
        String community = "enchantment." + ns + "." + path + ".desc";
        if (Language.getInstance().has(community)) {
            return Component.translatable(community);
        }
        String own = "enchantify.description." + ns + "." + path;
        if (Language.getInstance().has(own)) {
            return Component.translatable(own);
        }
        return null;
    }

    // ---------------------------------------------------------------- numbers

    public static int maxLevel(Holder<Enchantment> e) {
        return e.value().getMaxLevel();
    }

    /** Rarity weight: how likely the enchanting table and loot are to pick it (vanilla: 10, 5, 2 or 1). */
    public static int weight(Holder<Enchantment> e) {
        return e.value().definition().weight();
    }

    /** Lang key for the vanilla rarity name that matches a weight. */
    public static String rarityKey(int weight) {
        if (weight >= 10) return "enchantify.info.rarity.common";
        if (weight >= 5) return "enchantify.info.rarity.uncommon";
        if (weight >= 2) return "enchantify.info.rarity.rare";
        return "enchantify.info.rarity.very_rare";
    }

    /** The raw anvil cost from the enchantment's definition. */
    public static int anvilCost(Holder<Enchantment> e) {
        return e.value().getAnvilCost();
    }

    /** Anvil level cost per enchantment level when it comes from a book (half the item cost, at least 1). */
    public static int bookMultiplier(Holder<Enchantment> e) {
        return Math.max(1, anvilCost(e) / 2);
    }

    /** Anvil level cost per enchantment level when it comes from another item. */
    public static int itemMultiplier(Holder<Enchantment> e) {
        return anvilCost(e);
    }

    /** What a max-level book of this enchantment adds to an anvil combine (before prior-work penalties). */
    public static int maxBookCost(Holder<Enchantment> e) {
        return bookMultiplier(e) * maxLevel(e);
    }

    /** Enchanting-table level cost range for each level from 1 to max. */
    public static List<CostRange> tableCosts(Holder<Enchantment> e) {
        List<CostRange> list = new ArrayList<>();
        Enchantment value = e.value();
        for (int level = 1; level <= value.getMaxLevel(); level++) {
            list.add(new CostRange(level, value.getMinCost(level), value.getMaxCost(level)));
        }
        return list;
    }

    /** The equipment slots the enchantment works in, e.g. {@code mainhand}, {@code armor}. */
    public static List<String> slots(Holder<Enchantment> e) {
        List<String> list = new ArrayList<>();
        for (var slot : e.value().definition().slots()) {
            list.add(slot.getSerializedName());
        }
        return list;
    }

    // ---------------------------------------------------------------- flags

    /** Short tags for the enchantment's notable tags: curse, treasure, enchanting table, tradeable, loot. */
    public static List<Flag> flags(Holder<Enchantment> e) {
        List<Flag> list = new ArrayList<>();
        if (e.is(EnchantmentTags.CURSE)) list.add(new Flag("enchantify.info.flag.curse", 0xFFFA655D));
        if (e.is(EnchantmentTags.TREASURE)) list.add(new Flag("enchantify.info.flag.treasure", 0xFFFFC94A));
        if (e.is(EnchantmentTags.IN_ENCHANTING_TABLE)) list.add(new Flag("enchantify.info.flag.table", 0xFFB58CFF));
        if (e.is(EnchantmentTags.TRADEABLE)) list.add(new Flag("enchantify.info.flag.tradeable", 0xFF6BDB6B));
        if (e.is(EnchantmentTags.ON_RANDOM_LOOT)) list.add(new Flag("enchantify.info.flag.loot", 0xFF5FC8E8));
        return list;
    }

    // ---------------------------------------------------------------- relations

    /**
     * Every other enchantment this one can't be combined with right now. Uses
     * {@link EnchantmaxBuilder#actually_exclusive}, so compat mods and the force-combinable option are
     * respected. Sorted by name.
     */
    public static List<Holder<Enchantment>> incompatible(Holder<Enchantment> e) {
        List<Holder<Enchantment>> list = new ArrayList<>();
        Registry<Enchantment> registry;
        try {
            registry = EnchantmaxBuilder.all_enchantments();
        } catch (RuntimeException ex) {
            return list;
        }
        String self = id(e);
        for (Enchantment value : registry) {
            Holder<Enchantment> other = registry.wrapAsHolder(value);
            if (self.equals(other.getRegisteredName())) continue;
            if (EnchantmaxBuilder.actually_exclusive(e, other)) {
                list.add(other);
            }
        }
        list.sort(Comparator.comparing((Holder<Enchantment> h) -> h.value().description().getString()));
        return list;
    }

    /** One stack of each item the enchantment can go on, up to {@link #MAX_ITEMS}. */
    public static List<ItemStack> applicableItems(Holder<Enchantment> e) {
        List<ItemStack> list = new ArrayList<>();
        try {
            for (var item : e.value().definition().supportedItems()) {
                if (list.size() >= MAX_ITEMS) break;
                list.add(new ItemStack(item.value()));
            }
        } catch (RuntimeException ex) {
            // An unbound item tag (e.g. before tags sync) has nothing to list.
        }
        return list;
    }

    /** How many items the enchantment can go on in total (may be more than {@link #applicableItems} lists). */
    public static int applicableItemCount(Holder<Enchantment> e) {
        try {
            return e.value().definition().supportedItems().size();
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /**
     * How many items the enchanting table offers it on (its "primary items"), or -1 when the
     * enchantment has no separate primary list (then it's every supported item).
     */
    public static int primaryItemCount(Holder<Enchantment> e) {
        try {
            var primary = e.value().definition().primaryItems();
            return primary.isPresent() ? primary.get().size() : -1;
        } catch (RuntimeException ex) {
            return -1;
        }
    }
}
