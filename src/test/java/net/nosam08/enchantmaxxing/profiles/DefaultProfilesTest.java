package net.nosam08.enchantmaxxing.profiles;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.testutil.Mc;

/** The bundled best-in-slot defaults: lookup, and a release check of the data file itself. */
class DefaultProfilesTest {

    /** Vanilla max levels for every enchantment the defaults may use. */
    private static final Map<String, Integer> MAX_LEVEL = Map.ofEntries(
        Map.entry("minecraft:protection", 4), Map.entry("minecraft:fire_protection", 4),
        Map.entry("minecraft:feather_falling", 4), Map.entry("minecraft:blast_protection", 4),
        Map.entry("minecraft:projectile_protection", 4), Map.entry("minecraft:respiration", 3),
        Map.entry("minecraft:aqua_affinity", 1), Map.entry("minecraft:thorns", 3),
        Map.entry("minecraft:depth_strider", 3), Map.entry("minecraft:frost_walker", 2),
        Map.entry("minecraft:binding_curse", 1), Map.entry("minecraft:soul_speed", 3),
        Map.entry("minecraft:swift_sneak", 3), Map.entry("minecraft:sharpness", 5),
        Map.entry("minecraft:smite", 5), Map.entry("minecraft:bane_of_arthropods", 5),
        Map.entry("minecraft:knockback", 2), Map.entry("minecraft:fire_aspect", 2),
        Map.entry("minecraft:looting", 3), Map.entry("minecraft:sweeping_edge", 3),
        Map.entry("minecraft:efficiency", 5), Map.entry("minecraft:silk_touch", 1),
        Map.entry("minecraft:unbreaking", 3), Map.entry("minecraft:fortune", 3),
        Map.entry("minecraft:power", 5), Map.entry("minecraft:punch", 2),
        Map.entry("minecraft:flame", 1), Map.entry("minecraft:infinity", 1),
        Map.entry("minecraft:luck_of_the_sea", 3), Map.entry("minecraft:lure", 3),
        Map.entry("minecraft:loyalty", 3), Map.entry("minecraft:impaling", 5),
        Map.entry("minecraft:riptide", 3), Map.entry("minecraft:channeling", 1),
        Map.entry("minecraft:multishot", 1), Map.entry("minecraft:quick_charge", 3),
        Map.entry("minecraft:piercing", 4), Map.entry("minecraft:density", 5),
        Map.entry("minecraft:breach", 4), Map.entry("minecraft:wind_burst", 3),
        Map.entry("minecraft:mending", 1), Map.entry("minecraft:vanishing_curse", 1),
        Map.entry("minecraft:lunge", 3));

    /** Vanilla pairs that can never be on the same item. */
    private static final List<Set<String>> EXCLUSIVE = List.of(
        Set.of("minecraft:protection", "minecraft:fire_protection", "minecraft:blast_protection",
            "minecraft:projectile_protection"),
        Set.of("minecraft:sharpness", "minecraft:smite", "minecraft:bane_of_arthropods"),
        Set.of("minecraft:density", "minecraft:breach", "minecraft:smite", "minecraft:bane_of_arthropods"),
        Set.of("minecraft:silk_touch", "minecraft:fortune"),
        Set.of("minecraft:mending", "minecraft:infinity"),
        Set.of("minecraft:riptide", "minecraft:loyalty"),
        Set.of("minecraft:riptide", "minecraft:channeling"),
        Set.of("minecraft:multishot", "minecraft:piercing"),
        Set.of("minecraft:depth_strider", "minecraft:frost_walker"));

    @BeforeAll
    static void boot() {
        Mc.boot();
    }

    private static JsonObject raw() throws Exception {
        try (var in = DefaultProfiles.class.getResourceAsStream("/assets/enchantmaxxing/defaults.json")) {
            assertNotNull(in, "defaults.json is bundled");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void lookupForItemsWithAndWithoutDefaults() {
        assertNull(DefaultProfiles.for_item(null));
        assertNull(DefaultProfiles.for_item(ItemStack.EMPTY));
        assertNull(DefaultProfiles.for_item(new ItemStack(Items.STICK)));
        assertFalse(DefaultProfiles.has(new ItemStack(Items.STICK)));

        var sword = DefaultProfiles.for_item(new ItemStack(Items.NETHERITE_SWORD));
        assertNotNull(sword);
        assertTrue(DefaultProfiles.has(new ItemStack(Items.NETHERITE_SWORD)));
        assertTrue(sword.contains(new Profiles.Entry("minecraft:sharpness", 5)));
        assertTrue(sword.contains(new Profiles.Entry("minecraft:mending", 1)));
    }

    @Test
    void everyItemIdExists() throws Exception {
        var missing = new ArrayList<String>();
        for (var id : raw().keySet()) {
            var parsed = Identifier.tryParse(id);
            if (parsed == null || !BuiltInRegistries.ITEM.containsKey(parsed)) missing.add(id);
        }
        assertEquals(List.of(), missing, "defaults.json names items that do not exist");
    }

    @Test
    void everyEntryIsAKnownEnchantmentAtAValidLevel() throws Exception {
        var problems = new ArrayList<String>();
        for (var item : raw().entrySet()) {
            var seen = new HashSet<String>();
            for (var element : item.getValue().getAsJsonObject().getAsJsonArray("enchants")) {
                var e = element.getAsJsonObject();
                var id = e.get("id").getAsString();
                var level = e.get("level").getAsInt();
                var max = MAX_LEVEL.get(id);
                if (max == null) problems.add(item.getKey() + ": unknown enchantment " + id);
                else if (level < 1 || level > max) problems.add(item.getKey() + ": " + id + " level " + level + " (max " + max + ")");
                if (!seen.add(id)) problems.add(item.getKey() + ": " + id + " listed twice");
            }
            if (seen.isEmpty()) problems.add(item.getKey() + ": no enchantments");
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void noItemAsksForExclusiveEnchantments() throws Exception {
        var problems = new ArrayList<String>();
        for (var item : raw().entrySet()) {
            var ids = new HashSet<String>();
            for (var element : item.getValue().getAsJsonObject().getAsJsonArray("enchants")) {
                ids.add(element.getAsJsonObject().get("id").getAsString());
            }
            for (var group : EXCLUSIVE) {
                var hit = new HashSet<>(ids);
                hit.retainAll(group);
                if (hit.size() > 1) problems.add(item.getKey() + ": " + hit);
            }
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void lookupMatchesTheFile() throws Exception {
        var file = raw();
        for (var id : List.of("minecraft:bow", "minecraft:trident", "minecraft:elytra", "minecraft:mace")) {
            var item = BuiltInRegistries.ITEM.getValue(Identifier.tryParse(id));
            var entries = DefaultProfiles.for_item(new ItemStack(item));
            assertNotNull(entries, id);
            assertEquals(file.getAsJsonObject(id).getAsJsonArray("enchants").size(), entries.size(), id);
        }
    }
}
