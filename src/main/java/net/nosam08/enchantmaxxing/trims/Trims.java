package net.nosam08.enchantmaxxing.trims;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Pick;

/** What the world knows about armor trims: patterns, materials, templates and trimmed armor. */
final class Trims {

    /** How template ids end: {@code minecraft:sentry} comes from {@code minecraft:sentry_armor_trim_smithing_template}. */
    private static final String TEMPLATE = "_armor_trim_smithing_template";

    private Trims() {}

    /** Every pattern that shows on armor, by name. Mods can add ones for tools, which have no armor texture. */
    static List<Holder.Reference<TrimPattern>> patterns() {
        var resources = Minecraft.getInstance().getResourceManager();
        return Minecraft.getInstance().getConnection().registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).listElements()
            .filter(pattern -> resources.getResource(pattern.value().assetId()
                .withPath(path -> "textures/trims/entity/humanoid/" + path + ".png")).isPresent())
            .sorted(Comparator.comparing(pattern -> pattern.value().description().getString()))
            .toList();
    }

    /** Every material, with the item that applies it. */
    static Map<String, Item> materials() {
        var materials = new LinkedHashMap<String, Item>();
        for (var item : BuiltInRegistries.ITEM) {
            var material = new ItemStack(item).get(DataComponents.PROVIDES_TRIM_MATERIAL);
            if (material != null) materials.putIfAbsent(material.getRegisteredName(), item);
        }
        return materials;
    }

    static ItemStack template(String pattern) {
        var id = Identifier.tryParse(pattern + TEMPLATE);
        return new ItemStack(id != null && BuiltInRegistries.ITEM.containsKey(id)
            ? BuiltInRegistries.ITEM.getValue(id) : Items.NETHERITE_CHESTPLATE);
    }

    /** The pattern an item is the template for, or null. */
    @Nullable
    static String patternOf(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item).toString();
        return id.endsWith(TEMPLATE) ? id.substring(0, id.length() - TEMPLATE.length()) : null;
    }

    @Nullable
    static ArmorTrim trim(@Nullable Pick pick) {
        if (pick == null) return null;
        var pattern = holder(Registries.TRIM_PATTERN, pick.pattern());
        var material = holder(Registries.TRIM_MATERIAL, pick.material());
        return pattern == null || material == null ? null : new ArmorTrim(material, pattern);
    }

    @Nullable
    private static <T> Holder<T> holder(ResourceKey<? extends Registry<T>> registry, String name) {
        var id = Identifier.tryParse(name);
        return id == null ? null : Minecraft.getInstance().getConnection().registryAccess().lookupOrThrow(registry)
            .get(ResourceKey.create(registry, id)).orElse(null);
    }

    /** The armor you are wearing there, or netherite, with the planned trim on it. */
    static ItemStack armor(EquipmentSlot piece, @Nullable Pick pick) {
        var worn = Minecraft.getInstance().player.getItemBySlot(piece);
        var armor = worn.is(ItemTags.TRIMMABLE_ARMOR) ? worn.copy() : new ItemStack(switch (piece) {
            case HEAD -> Items.NETHERITE_HELMET;
            case CHEST -> Items.NETHERITE_CHESTPLATE;
            case LEGS -> Items.NETHERITE_LEGGINGS;
            default -> Items.NETHERITE_BOOTS;
        });
        armor.remove(DataComponents.ENCHANTMENTS); // The glint would hide the trim.
        var trim = trim(pick);
        if (trim != null) armor.set(DataComponents.TRIM, trim);
        return armor;
    }

    /** Whether you are wearing the planned trim there. */
    static boolean isDone(EquipmentSlot piece, @Nullable Pick pick) {
        var trim = Minecraft.getInstance().player.getItemBySlot(piece).get(DataComponents.TRIM);
        return pick != null && trim != null && pick.equals(
            new Pick(trim.pattern().getRegisteredName(), trim.material().getRegisteredName()));
    }

    /** Where a template is found, from the lang key {@code trim_pattern.<namespace>.<path>.source}. Empty if nobody says. */
    static List<Component> sources(String pattern) {
        var key = "trim_pattern." + pattern.replace(':', '.') + ".source";
        var language = Language.getInstance();
        if (!language.has(key)) return List.of();
        return language.getOrDefault(key).lines()
            .<Component>map(line -> Component.literal(line).withStyle(ChatFormatting.GRAY)).toList();
    }
}
