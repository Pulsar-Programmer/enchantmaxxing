package net.nosam08.enchantmaxxing.trims;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonParser;

import net.fabricmc.loader.api.FabricLoader;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Pick;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Slot;

/**
 * What the game knows about trims, by the ids {@link TrimPlan} saves. Patterns and materials come from
 * the world, so ones from data packs and mods show up like vanilla's.
 */
final class TrimCatalog {

    /** Mod id of Tool Trims, which puts vanilla's trim component on tools. */
    private static final String TOOL_TRIMS = "tooltrims";
    /** How template ids end, after the pattern's own id. */
    private static final List<String> TEMPLATES = List.of(
        "_armor_trim_smithing_template", "_tool_trim_smithing_template", "_trim_smithing_template", "_smithing_template");
    private static final String FACTS_PATH = "trims/trim_sources.json";

    @Nullable private static TrimFacts facts;
    @Nullable private static Map<String, Item> materials;

    private TrimCatalog() {}

    /** Forgets what depends on the world and the resource packs. */
    static void clearCache() {
        facts = null;
        materials = null;
    }

    static boolean toolTrimsLoaded() {
        return FabricLoader.getInstance().isModLoaded(TOOL_TRIMS);
    }

    // ---------------------------------------------------------------- patterns and materials

    /** Every pattern, armor ones first, by name. */
    static List<String> patterns() {
        return Minecraft.getInstance().getConnection().registryAccess().lookupOrThrow(Registries.TRIM_PATTERN)
            .listElements().map(Holder::getRegisteredName)
            .sorted(Comparator.comparing(TrimCatalog::isTool).thenComparing(id -> patternName(id).getString()))
            .toList();
    }

    /** Patterns that go on a tool, or on armor. */
    static List<String> patterns(boolean tool) {
        return patterns().stream().filter(id -> isTool(id) == tool).toList();
    }

    /** Every material, with the item that applies it. */
    static Map<String, Item> materials() {
        if (materials == null) {
            materials = new LinkedHashMap<>();
            for (var item : BuiltInRegistries.ITEM) {
                var material = new ItemStack(item).get(DataComponents.PROVIDES_TRIM_MATERIAL);
                if (material != null) materials.putIfAbsent(material.getRegisteredName(), item);
            }
        }
        return materials;
    }

    static ItemStack materialItem(String material) {
        return new ItemStack(materials().getOrDefault(material, Items.BARRIER));
    }

    static Component patternName(String id) {
        var holder = holder(Registries.TRIM_PATTERN, id);
        return holder == null ? Component.literal(TrimFacts.prettify(id)) : holder.value().description();
    }

    static boolean isTool(String pattern) {
        var known = facts().pattern(pattern);
        return known != null ? known.isTool() : pattern.startsWith(TOOL_TRIMS + ":")
            || BuiltInRegistries.ITEM.getKey(template(pattern).getItem()).getPath().contains("tool_trim");
    }

    @Nullable
    private static <T> Holder<T> holder(ResourceKey<? extends Registry<T>> registry, String name) {
        var id = Identifier.tryParse(name);
        return id == null ? null : Minecraft.getInstance().getConnection().registryAccess().lookupOrThrow(registry)
            .get(ResourceKey.create(registry, id)).orElse(null);
    }

    // ---------------------------------------------------------------- items

    static ItemStack template(String pattern) {
        for (var ending : TEMPLATES) {
            var template = item(pattern + ending);
            if (!template.isEmpty()) return template;
        }
        return new ItemStack(Items.ARMOR_STAND);
    }

    /** The pattern an item is the template for, or null. */
    @Nullable
    static String templatePattern(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        for (var ending : TEMPLATES) {
            if (!id.endsWith(ending)) continue;
            var pattern = id.substring(0, id.length() - ending.length());
            return holder(Registries.TRIM_PATTERN, pattern) == null ? null : pattern;
        }
        return null;
    }

    @Nullable
    static String trimPattern(ItemStack stack) {
        var trim = stack.get(DataComponents.TRIM);
        return trim == null ? null : trim.pattern().getRegisteredName();
    }

    static ItemStack item(@Nullable String name) {
        var id = name == null ? null : Identifier.tryParse(name);
        return id == null || !BuiltInRegistries.ITEM.containsKey(id)
            ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(id));
    }

    /** The gear a slot shows on {@code base}, with its trim. A pick without a material shows in quartz. */
    static ItemStack preview(Slot slot, String base, Pick pick) {
        var stack = base.equals(TrimPlan.WORN) ? gear(slot, pick).copy() : ItemStack.EMPTY;
        if (stack.isEmpty()) {
            var material = switch (base) {
                case TrimPlan.WORN -> "netherite";
                case "chainmail" -> slot.tool ? "iron" : base;
                case "leather" -> slot.tool ? "wooden" : base;
                default -> base;
            };
            stack = item("minecraft:" + material + "_" + slot.itemSuffix);
        }
        stack.remove(DataComponents.ENCHANTMENTS); // The glint would hide the trim.
        if (pick.isEmpty()) return stack;
        var pattern = holder(Registries.TRIM_PATTERN, pick.pattern());
        var material = holder(Registries.TRIM_MATERIAL, pick.material() == null ? "minecraft:quartz" : pick.material());
        if (pattern != null && material != null) stack.set(DataComponents.TRIM, new ArmorTrim(material, pattern));
        return stack;
    }

    // ---------------------------------------------------------------- your gear

    /** What you are wearing in an armor slot, or the best match for a tool slot in your inventory. */
    private static ItemStack gear(Slot slot, Pick wanted) {
        var player = Minecraft.getInstance().player;
        if (!slot.tool) {
            var worn = player.getItemBySlot(equipment(slot));
            return isGear(worn, slot) ? worn : ItemStack.EMPTY;
        }
        var first = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var stack = player.getInventory().getItem(i);
            if (!isGear(stack, slot)) continue;
            if (matches(stack, wanted)) return stack;
            if (first.isEmpty()) first = stack;
        }
        return first;
    }

    static EquipmentSlot equipment(Slot slot) {
        return switch (slot) {
            case HEAD -> EquipmentSlot.HEAD;
            case CHEST -> EquipmentSlot.CHEST;
            case LEGS -> EquipmentSlot.LEGS;
            case FEET -> EquipmentSlot.FEET;
            default -> EquipmentSlot.MAINHAND;
        };
    }

    private static boolean isGear(ItemStack stack, Slot slot) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("_" + slot.itemSuffix);
    }

    private static boolean matches(ItemStack stack, Pick pick) {
        var trim = stack.get(DataComponents.TRIM);
        return trim != null && trim.pattern().getRegisteredName().equals(pick.pattern())
            && (pick.material() == null || trim.material().getRegisteredName().equals(pick.material()));
    }

    /** Whether your own gear already has this trim. */
    static boolean isDone(Slot slot, Pick pick) {
        return !pick.isEmpty() && matches(gear(slot, pick), pick);
    }

    static boolean carries(String material, int count) {
        var item = materials().get(material);
        int carried = 0;
        var inventory = Minecraft.getInstance().player.getInventory();
        for (int i = 0; item != null && i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) carried += inventory.getItem(i).getCount();
        }
        return item != null && carried >= count;
    }

    // ---------------------------------------------------------------- where to find

    /** Every {@code trims/trim_sources.json} in the resource packs, higher packs replacing lower ones' entries. */
    static TrimFacts facts() {
        if (facts != null) return facts;
        facts = new TrimFacts();
        var resources = Minecraft.getInstance().getResourceManager();
        for (var namespace : resources.getNamespaces()) {
            var id = Identifier.fromNamespaceAndPath(namespace, FACTS_PATH);
            for (var resource : resources.getResourceStack(id)) {
                try (Reader reader = resource.openAsReader()) {
                    facts.merge(JsonParser.parseReader(reader).getAsJsonObject());
                } catch (Exception e) {
                    EnchantifyClient.LOGGER.warn("Skipping malformed trim data {}", id, e);
                }
            }
        }
        return facts;
    }

    static List<TrimFacts.Source> sources(String pattern) {
        var known = facts().pattern(pattern);
        return known == null ? List.of() : known.sources();
    }

    /** "Chest, 25%", or as much of it as is known. */
    static String odds(TrimFacts.Source source) {
        var parts = new ArrayList<String>();
        if (source.how() != null) parts.add(source.how());
        if (source.chance() != null) parts.add(source.chance());
        return String.join(", ", parts);
    }

    /** A structure's name and dimension, the odds there if given, and its biomes. */
    static List<Component> structureTooltip(TrimFacts.Source source) {
        var structure = source.structure();
        var lines = new ArrayList<Component>();
        lines.add(Component.literal(structure.name()).withColor(dimensionColor(structure) & 0xFFFFFF));
        var odds = odds(source);
        if (!odds.isEmpty()) lines.add(Component.literal(odds));
        for (var biome : structure.biomes()) {
            lines.add(Component.literal(biomeName(biome)).withColor(TrimWidgets.MUTED & 0xFFFFFF));
        }
        return lines;
    }

    private static String biomeName(String biome) {
        return Language.getInstance().getOrDefault("biome." + biome.replace(':', '.'), TrimFacts.prettify(biome));
    }

    static ItemStack structureIcon(TrimFacts.Structure structure) {
        var icon = item(structure.icon());
        return icon.isEmpty() ? new ItemStack(Items.MAP) : icon;
    }

    /** Green for the Overworld, red for the Nether, pale yellow for the End. */
    static int dimensionColor(TrimFacts.Structure structure) {
        return switch (structure.dimension().substring(structure.dimension().indexOf(':') + 1)) {
            case "the_nether" -> 0xFFFF6B5B;
            case "the_end" -> 0xFFE8E0A0;
            default -> 0xFF7FD46A;
        };
    }
}
