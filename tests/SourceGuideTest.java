import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.sources.SourceGuide;
import net.nosam08.enchantmaxxing.sources.SourceHint;
import net.nosam08.enchantmaxxing.sources.SourceKind;

/**
 * Tests the pure-Java part of the "how to obtain" guide: parsing, the exclusive flag, merging
 * files and the bundled vanilla data.
 */
public class SourceGuideTest {
    private static final String BUNDLED =
            "src/main/resources/assets/enchantmaxxing/ftt_sources/minecraft.json";

    private static SourceGuide guide(String json) {
        return SourceGuide.parse(new StringReader(json));
    }

    private static List<SourceKind> kinds(List<SourceHint> hints) {
        return hints.stream().map(SourceHint::kind).toList();
    }

    private static Path bundledPath() {
        String dir = System.getProperty("ftt.projectDir");
        return (dir == null ? Path.of("") : Path.of(dir)).resolve(BUNDLED);
    }

    @Test
    void parsesCuratedHints() {
        SourceGuide g = guide("""
                { "enchantments": { "minecraft:soul_speed": { "exclusive": true, "sources": [
                    { "kind": "loot", "where": "Bastion Remnant chests", "note": "" },
                    { "kind": "bartering", "where": "Piglins" } ] } } }
                """);
        assertTrue(g.has("minecraft:soul_speed"));
        assertFalse(g.has("minecraft:mending"));
        List<SourceHint> hints = g.hints("minecraft:soul_speed", Set.of());
        assertEquals(List.of(
                new SourceHint(SourceKind.CHEST_LOOT, "Bastion Remnant chests", ""),
                new SourceHint(SourceKind.BARTERING, "Piglins", "")), hints);
    }

    @Test
    void exclusiveIgnoresTags() {
        SourceGuide g = guide("""
                { "enchantments": { "x:a": { "exclusive": true, "sources": [
                    { "kind": "vault", "where": "Ominous Vaults" } ] } } }
                """);
        List<SourceHint> hints = g.hints("x:a", EnumSet.of(SourceKind.ENCHANTING_TABLE, SourceKind.FISHING));
        assertEquals(List.of(SourceKind.TRIAL_VAULT), kinds(hints));
    }

    @Test
    void nonExclusiveAddsMissingTagKinds() {
        SourceGuide g = guide("""
                { "enchantments": { "x:a": { "sources": [
                    { "kind": "villager", "where": "Cartographers", "note": "tip" } ] } } }
                """);
        List<SourceHint> hints = g.hints("x:a",
                EnumSet.of(SourceKind.VILLAGER, SourceKind.CHEST_LOOT, SourceKind.ENCHANTING_TABLE));
        assertEquals(List.of(SourceKind.ENCHANTING_TABLE, SourceKind.VILLAGER, SourceKind.CHEST_LOOT), kinds(hints));
        // The curated villager hint wins over the generic one.
        assertEquals("Cartographers", hints.get(1).where());
        assertEquals("tip", hints.get(1).note());
        assertEquals("Any enchanting table", hints.get(0).where());
        assertEquals("Chests in many structures", hints.get(2).where());
    }

    @Test
    void unknownIdFallsBackToTagsAndNeverNull() {
        SourceGuide g = SourceGuide.empty();
        assertEquals(List.of(), g.hints("x:none", null));
        assertEquals(List.of(), g.hints(null, Set.of()));
        List<SourceHint> hints = g.hints("x:none", EnumSet.of(SourceKind.FISHING, SourceKind.VILLAGER));
        assertEquals(List.of(SourceKind.VILLAGER, SourceKind.FISHING), kinds(hints));
        assertEquals("Librarian villagers", hints.get(0).where());
        assertEquals("Fishing treasure", hints.get(1).where());
    }

    @Test
    void sortsByKindKeepingFileOrderWithinAKind() {
        SourceGuide g = guide("""
                { "enchantments": { "x:a": { "exclusive": true, "sources": [
                    { "kind": "bartering", "where": "B" },
                    { "kind": "loot", "where": "L1" },
                    { "kind": "table", "where": "T" },
                    { "kind": "loot", "where": "L2" } ] } } }
                """);
        List<SourceHint> hints = g.hints("x:a", Set.of());
        assertEquals(List.of("T", "L1", "L2", "B"), hints.stream().map(SourceHint::where).toList());
    }

    @Test
    void skipsUnknownKindsAndMalformedEntries() {
        SourceGuide g = guide("""
                { "enchantments": {
                    "x:a": { "sources": [
                        { "kind": "dragon_egg", "where": "Somewhere" },
                        { "kind": "loot" },
                        { "where": "No kind" },
                        "not an object",
                        { "kind": 5, "where": "Numeric kind" },
                        { "kind": "FISHING", "where": "  Upper-case kind  " } ] },
                    "x:b": "not an object",
                    "x:c": { "exclusive": "yes", "sources": "nope" } } }
                """);
        assertEquals(List.of(new SourceHint(SourceKind.FISHING, "Upper-case kind", "")), g.hints("x:a", Set.of()));
        assertFalse(g.has("x:b"));
        // A string "yes" is not a boolean, so x:c is not exclusive and tags still apply.
        assertTrue(g.has("x:c"));
        assertEquals(List.of(SourceKind.MOB_GEAR), kinds(g.hints("x:c", EnumSet.of(SourceKind.MOB_GEAR))));
    }

    @Test
    void oddRootsGiveAnEmptyGuide() {
        assertFalse(guide("[]").has("x:a"));
        assertFalse(guide("{}").has("x:a"));
        assertFalse(guide("{ \"enchantments\": [] }").has("x:a"));
    }

    @Test
    void laterFileReplacesWholeEntry() {
        SourceGuide first = guide("""
                { "enchantments": {
                    "x:a": { "exclusive": true, "sources": [ { "kind": "loot", "where": "Old" } ] },
                    "x:b": { "sources": [ { "kind": "fishing", "where": "Kept" } ] } } }
                """);
        SourceGuide second = guide("""
                { "enchantments": {
                    "x:a": { "exclusive": false, "sources": [ { "kind": "villager", "where": "New" } ] },
                    "x:c": { "sources": [ { "kind": "anvil", "where": "Added" } ] } } }
                """);
        SourceGuide merged = first.merge(second);
        List<SourceHint> a = merged.hints("x:a", EnumSet.of(SourceKind.ENCHANTING_TABLE));
        assertEquals(List.of(SourceKind.ENCHANTING_TABLE, SourceKind.VILLAGER), kinds(a));
        assertEquals("New", a.get(1).where());
        assertEquals("Kept", merged.hints("x:b", Set.of()).get(0).where());
        assertEquals("Added", merged.hints("x:c", Set.of()).get(0).where());
        // Merging must not change either input.
        assertEquals("Old", first.hints("x:a", Set.of()).get(0).where());
        assertFalse(first.has("x:c"));
        // Merging with empty is a no-op either way.
        assertEquals(kinds(first.hints("x:a", Set.of())), kinds(SourceGuide.empty().merge(first).hints("x:a", Set.of())));
        assertEquals(kinds(first.hints("x:a", Set.of())), kinds(first.merge(SourceGuide.empty()).hints("x:a", Set.of())));
    }

    @Test
    void bundledFileParsesAndUsesOnlyKnownKinds() throws Exception {
        Path path = bundledPath();
        assertTrue(Files.isRegularFile(path), "bundled guide not found at " + path.toAbsolutePath());

        JsonObject root;
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(r).getAsJsonObject();
        }
        assertTrue(root.has("_comment"));
        JsonObject enchantments = root.getAsJsonObject("enchantments");
        assertFalse(enchantments.isEmpty());

        SourceGuide g;
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            g = SourceGuide.parse(r);
        }
        for (Map.Entry<String, JsonElement> e : enchantments.entrySet()) {
            String id = e.getKey();
            assertTrue(id.startsWith("minecraft:"), id);
            assertTrue(g.has(id), id);
            JsonObject body = e.getValue().getAsJsonObject();
            assertTrue(body.get("exclusive").isJsonPrimitive(), id + " needs an explicit exclusive flag");
            int listed = 0;
            for (JsonElement s : body.getAsJsonArray("sources")) {
                String kind = s.getAsJsonObject().get("kind").getAsString();
                assertNotNull(SourceKind.byId(kind), id + " uses unknown kind " + kind);
                assertFalse(s.getAsJsonObject().get("where").getAsString().isBlank(), id);
                listed++;
            }
            // Nothing in the bundled file should be silently dropped by the parser.
            assertEquals(listed, g.hints(id, Set.of()).size(), id);
        }
    }

    @Test
    void bundledTreasureEntriesAreRight() throws Exception {
        SourceGuide g;
        try (Reader r = Files.newBufferedReader(bundledPath(), StandardCharsets.UTF_8)) {
            g = SourceGuide.parse(r);
        }
        Set<SourceKind> everything = EnumSet.of(SourceKind.ENCHANTING_TABLE, SourceKind.VILLAGER,
                SourceKind.CHEST_LOOT, SourceKind.FISHING, SourceKind.MOB_GEAR);
        assertEquals(List.of(SourceKind.TRIAL_VAULT), kinds(g.hints("minecraft:wind_burst", everything)));
        assertEquals(List.of(SourceKind.CHEST_LOOT), kinds(g.hints("minecraft:swift_sneak", everything)));
        assertEquals(List.of(SourceKind.CHEST_LOOT, SourceKind.BARTERING),
                kinds(g.hints("minecraft:soul_speed", everything)));
        // Mending's real tags: tradeable and random loot, never the table.
        assertFalse(kinds(g.hints("minecraft:mending",
                EnumSet.of(SourceKind.VILLAGER, SourceKind.CHEST_LOOT, SourceKind.FISHING)))
                .contains(SourceKind.ENCHANTING_TABLE));
    }
}
