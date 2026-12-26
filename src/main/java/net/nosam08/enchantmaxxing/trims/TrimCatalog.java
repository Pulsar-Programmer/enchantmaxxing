package net.nosam08.enchantmaxxing.trims;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonParser;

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
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;

/**
 * What the game knows about trims, by the ids {@link TrimPlan} saves. Patterns and materials come from
 * the world, so ones from data packs and mods show up like vanilla's.
 */
final class TrimCatalog {

    /** What takes trims: armor, and tools with the Tool Trims mod. */
    private static final List<TagKey<Item>> TRIMMABLE = List.of(ItemTags.TRIMMABLE_ARMOR,
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("tooltrims", "trimmable_tools")));
    /** How template ids end, after the pattern's own id. */
    private static final List<String> TEMPLATES = List.of(
        "_armor_trim_smithing_template", "_tool_trim_smithing_template", "_trim_smithing_template", "_smithing_template", "_template");
    private static final String FACTS_PATH = "trims/trim_sources.json";

    @Nullable private static TrimFacts facts;
    @Nullable private static Map<String, Item> materials;
    @Nullable private static Map<TrimPiece, List<String>> gear;

    private TrimCatalog() {}

    /** Forgets what depends on the world and the resource packs. */
    static void clearCache() {
        facts = null;
        materials = null;
        gear = null;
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
        return known != null ? known.isTool() : pattern.startsWith("tooltrims:")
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
            if (holder(Registries.TRIM_PATTERN, pattern) != null) return pattern;
        }
        return null;
    }

    static ItemStack item(@Nullable String name) {
        var id = name == null ? null : Identifier.tryParse(name);
        return id == null || !BuiltInRegistries.ITEM.containsKey(id)
            ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(id));
    }

    // ---------------------------------------------------------------- gear

    /** Every piece of gear that takes trims, by kind. */
    private static Map<TrimPiece, List<String>> gear() {
        if (gear == null) {
            gear = new EnumMap<>(TrimPiece.class);
            for (var item : BuiltInRegistries.ITEM) {
                var id = BuiltInRegistries.ITEM.getKey(item).toString();
                var piece = TrimPiece.of(id);
                if (piece != null && takesTrims(new ItemStack(item))) gear.computeIfAbsent(piece, p -> new ArrayList<>()).add(id);
            }
        }
        return gear;
    }

    static List<TrimPiece> pieces() {
        return List.copyOf(gear().keySet());
    }

    static List<String> gear(TrimPiece piece) {
        return gear().getOrDefault(piece, List.of());
    }

    private static boolean takesTrims(ItemStack stack) {
        return TRIMMABLE.stream().anyMatch(stack::is);
    }

    /** The id of an item that can be the gear of a task, or null. */
    @Nullable
    static String gearId(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return takesTrims(stack) && TrimPiece.of(id) != null ? id : null;
    }

    /** A piece of gear with a trim on. */
    static ItemStack trimmed(String gear, String pattern, String material) {
        var stack = item(gear);
        var trim = holder(Registries.TRIM_PATTERN, pattern);
        var color = holder(Registries.TRIM_MATERIAL, material);
        if (trim != null && color != null) stack.set(DataComponents.TRIM, new ArmorTrim(color, trim));
        return stack;
    }

    /** What an armor stand wears to show one trimmed piece with the rest of your armor. */
    static ItemStack worn(EquipmentSlot place, String gear, @Nullable String pattern, String material) {
        if (TrimPiece.of(gear).place == place) return pattern == null ? item(gear) : trimmed(gear, pattern, material);
        return !place.isArmor() ? ItemStack.EMPTY : Minecraft.getInstance().player.getItemBySlot(place);
    }

    static ItemStack trimmed(Task task) {
        return trimmed(task.gear(), task.pattern(), task.material());
    }

    /** The piece, its trim and its material. */
    static List<Component> trimmedTooltip(Task task) {
        return List.of(item(task.gear()).getHoverName(), patternName(task.pattern()), materialItem(task.material()).getHoverName());
    }

    // ---------------------------------------------------------------- your inventory

    /** Your inventory, armor included. */
    private static Stream<ItemStack> inventory() {
        var inventory = Minecraft.getInstance().player.getInventory();
        return IntStream.range(0, inventory.getContainerSize()).mapToObj(inventory::getItem);
    }

    private static int count(Item item) {
        return inventory().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    static boolean carries(String gear) {
        return count(item(gear).getItem()) > 0;
    }

    /** Whether you carry a task's gear with its trim on. */
    static boolean carriesTrimmed(Task task) {
        var gear = item(task.gear()).getItem();
        return inventory().anyMatch(stack -> {
            var trim = stack.get(DataComponents.TRIM);
            return trim != null && stack.is(gear) && trim.pattern().getRegisteredName().equals(task.pattern())
                && trim.material().getRegisteredName().equals(task.material());
        });
    }

    /** Whether your inventory has what a step asks for. Tasks that need the same thing are supplied in order. */
    static boolean carries(TrimPlan plan, Task task, Step step) {
        return switch (step) {
            case GEAR -> carriesAtLeast(item(task.gear()), plan.turn(task, Task::gear));
            case MATERIAL -> carriesAtLeast(materialItem(task.material()), plan.turn(task, Task::material));
        };
    }

    private static boolean carriesAtLeast(ItemStack stack, int count) {
        return !stack.isEmpty() && count(stack.getItem()) >= count;
    }

    static boolean has(TrimPlan plan, Task task, Step step) {
        return task.has(step, carries(plan, task, step));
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

    /** The trim and everywhere it is found. */
    static List<Component> patternTooltip(String pattern) {
        var lines = new ArrayList<Component>();
        lines.add(patternName(pattern));
        for (var source : sources(pattern)) {
            var odds = odds(source);
            lines.add(Component.literal(source.structure().name() + (odds.isEmpty() ? "" : ", " + odds))
                .withColor(dimensionColor(source.structure()) & 0xFFFFFF));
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
