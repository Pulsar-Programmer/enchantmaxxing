import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.trims.TrimFacts;
import net.nosam08.enchantmaxxing.trims.TrimFacts.PatternFacts;
import net.nosam08.enchantmaxxing.trims.TrimFacts.Source;
import net.nosam08.enchantmaxxing.trims.TrimFacts.Structure;

/** Trim Maxxing's where-to-find data (issue #26) and the shipped trim_sources.json. */
class TrimFactsTest {
    private static final String SHIPPED = "src/main/resources/assets/enchantmaxxing/trims/trim_sources.json";
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private static final List<String> VANILLA_ARMOR_PATTERNS = List.of(
        "minecraft:sentry", "minecraft:vex", "minecraft:wild", "minecraft:coast", "minecraft:dune",
        "minecraft:wayfinder", "minecraft:raiser", "minecraft:shaper", "minecraft:host", "minecraft:ward",
        "minecraft:silence", "minecraft:tide", "minecraft:snout", "minecraft:rib", "minecraft:eye",
        "minecraft:spire", "minecraft:flow", "minecraft:bolt");

    private static final List<String> TOOL_PATTERNS = List.of(
        "tooltrims:linear", "tooltrims:tracks", "tooltrims:charge", "tooltrims:frost");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static Path projectDir() {
        var dir = System.getProperty("ftt.projectDir");
        return dir != null ? Path.of(dir) : Path.of("").toAbsolutePath();
    }

    private static TrimFacts shipped() throws IOException {
        var file = projectDir().resolve(SHIPPED);
        assertTrue(Files.isRegularFile(file), SHIPPED + " exists");
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            var facts = new TrimFacts();
            facts.merge(JsonParser.parseReader(reader).getAsJsonObject());
            return facts;
        }
    }

    // ---------------------------------------------------------------- merge

    @Test
    void structuresFillInDefaults() {
        var facts = new TrimFacts();
        facts.merge(json("""
            {"structures": {
               "ancient_city": {"name": "Ancient City", "dimension": "overworld", "icon": "minecraft:sculk_shrieker",
                                "biomes": ["minecraft:deep_dark", 7, null]},
               "minecraft:trail_ruins": {},
               "bastion_remnant": {"dimension": "  ", "name": 3},
               "broken": "not an object"
            }}
            """));

        assertEquals(List.of("ancient_city", "minecraft:trail_ruins", "bastion_remnant"),
            List.copyOf(facts.structures().keySet()));

        Structure city = facts.structure("ancient_city");
        assertEquals(new Structure("ancient_city", "Ancient City", "overworld", "minecraft:sculk_shrieker",
            List.of("minecraft:deep_dark")), city);

        Structure ruins = facts.structure("minecraft:trail_ruins");
        assertEquals("Trail Ruins", ruins.name());
        assertEquals("overworld", ruins.dimension());
        assertNull(ruins.icon());
        assertEquals(List.of(), ruins.biomes());

        Structure bastion = facts.structure("bastion_remnant");
        assertEquals("Bastion Remnant", bastion.name());
        assertEquals("overworld", bastion.dimension());

        assertNull(facts.structure("broken"));
    }

    @Test
    void patternsReadSourcesKindAndNotes() {
        var facts = new TrimFacts();
        facts.merge(json("""
            {"structures": {"trail_ruins": {"name": "Trail Ruins", "icon": "minecraft:brush"}},
             "patterns": {
               "minecraft:host": {"found_in": [{"structure": "trail_ruins", "how": "Suspicious gravel", "chance": "8.3%"}],
                                  "duplicate_with": "minecraft:terracotta"},
               "tooltrims:linear": {"kind": "tool", "found_in": [{"structure": "trail_ruins"}]},
               "minecraft:wild": {"kind": "", "found_in": "jungle_temple"},
               "minecraft:bad": "nope"
             }}
            """));

        PatternFacts host = facts.pattern("minecraft:host");
        assertEquals("armor", host.kind());
        assertFalse(host.isTool());
        assertEquals("minecraft:terracotta", host.duplicateWith());
        assertEquals(1, host.sources().size());
        Source s = host.sources().get(0);
        assertSame(facts.structure("trail_ruins"), s.structure());
        assertEquals("Suspicious gravel", s.how());
        assertEquals("8.3%", s.chance());

        PatternFacts linear = facts.pattern("tooltrims:linear");
        assertTrue(linear.isTool());
        assertNull(linear.sources().get(0).how());
        assertNull(linear.sources().get(0).chance());
        assertNull(linear.duplicateWith());

        PatternFacts wild = facts.pattern("minecraft:wild");
        assertEquals("armor", wild.kind()); // blank kind falls back
        assertEquals(List.of(), wild.sources()); // found_in not an array

        assertNull(facts.pattern("minecraft:bad"));
        assertEquals(3, facts.patterns().size());
    }

    @Test
    void unknownStructureGetsAPlaceholderAndBadSourcesAreSkipped() {
        var facts = new TrimFacts();
        facts.merge(json("""
            {"patterns": {"minecraft:snout": {"found_in": [
               {"structure": "minecraft:bastion_remnant", "how": "Chest"},
               {"how": "no structure"},
               {"structure": 4},
               "bastion_remnant"
            ]}}}
            """));

        List<Source> sources = facts.pattern("minecraft:snout").sources();
        assertEquals(1, sources.size());
        Structure placeholder = sources.get(0).structure();
        assertEquals(new Structure("minecraft:bastion_remnant", "Bastion Remnant", "overworld", null, List.of()),
            placeholder);
        assertEquals("Chest", sources.get(0).how());
        assertNull(facts.structure("minecraft:bastion_remnant")); // placeholders are not added to structures()
    }

    @Test
    void laterFilesReplaceEntriesById() {
        var facts = new TrimFacts();
        facts.merge(json("""
            {"structures": {"igloo": {"name": "Igloo"}, "mineshaft": {"name": "Mineshaft"}},
             "patterns": {"tooltrims:frost": {"kind": "tool", "found_in": [{"structure": "igloo"}]},
                          "minecraft:eye": {"found_in": [{"structure": "mineshaft"}]}}}
            """));
        facts.merge(json("""
            {"structures": {"igloo": {"name": "Snow Igloo", "biomes": ["minecraft:snowy_plains"]},
                            "end_city": {"name": "End City", "dimension": "the_end"}},
             "patterns": {"tooltrims:frost": {"kind": "tool", "found_in": [{"structure": "igloo", "how": "Basement"}]},
                          "minecraft:spire": {"found_in": [{"structure": "end_city"}]}}}
            """));

        assertEquals("Snow Igloo", facts.structure("igloo").name());
        assertEquals("Mineshaft", facts.structure("mineshaft").name());
        assertEquals("the_end", facts.structure("end_city").dimension());

        PatternFacts frost = facts.pattern("tooltrims:frost");
        assertEquals(1, frost.sources().size());
        assertEquals("Basement", frost.sources().get(0).how());
        assertEquals("Snow Igloo", frost.sources().get(0).structure().name());
        assertNotNull(facts.pattern("minecraft:eye"));
        assertNotNull(facts.pattern("minecraft:spire"));
        assertEquals(List.of("tooltrims:frost", "minecraft:eye", "minecraft:spire"),
            List.copyOf(facts.patterns().keySet()));
    }

    @Test
    void laterStructureFileUpdatesSourcesOfEarlierPatterns() {
        var facts = new TrimFacts();
        facts.merge(json("""
            {"patterns": {"minecraft:sentry": {"found_in": [{"structure": "pillager_outpost"}]}}}
            """));
        facts.merge(json("""
            {"structures": {"pillager_outpost": {"name": "Pillager Outpost", "icon": "minecraft:crossbow",
                                                 "biomes": ["minecraft:plains"]}}}
            """));
        Structure s = facts.pattern("minecraft:sentry").sources().get(0).structure();
        assertEquals("minecraft:crossbow", s.icon());
        assertEquals(List.of("minecraft:plains"), s.biomes());
    }

    @Test
    void patternsFoundInListsEachPatternOnce() {
        var facts = new TrimFacts();
        facts.merge(json("""
            {"structures": {"stronghold": {}, "trail_ruins": {}},
             "patterns": {
               "minecraft:eye": {"found_in": [{"structure": "stronghold", "how": "Altar chest"},
                                              {"structure": "stronghold", "how": "Library chest"}]},
               "minecraft:host": {"found_in": [{"structure": "trail_ruins"}]},
               "tooltrims:linear": {"kind": "tool", "found_in": [{"structure": "trail_ruins"}, {"structure": "mineshaft"}]}
             }}
            """));
        assertEquals(List.of("minecraft:eye"), facts.patternsFoundIn("stronghold"));
        assertEquals(List.of("minecraft:host", "tooltrims:linear"), facts.patternsFoundIn("trail_ruins"));
        assertEquals(List.of("tooltrims:linear"), facts.patternsFoundIn("mineshaft"));
        assertEquals(List.of(), facts.patternsFoundIn("igloo"));
    }

    @Test
    void mergeIgnoresWrongTopLevelTypesAndClearEmpties() {
        var facts = new TrimFacts();
        facts.merge(json("{\"structures\": [], \"patterns\": \"x\", \"_comment\": \"hi\"}"));
        assertTrue(facts.structures().isEmpty());
        assertTrue(facts.patterns().isEmpty());

        facts.merge(json("{\"structures\": {\"igloo\": {}}, \"patterns\": {\"minecraft:vex\": {}}}"));
        assertThrows(UnsupportedOperationException.class, () -> facts.patterns().clear());
        assertThrows(UnsupportedOperationException.class, () -> facts.structures().clear());
        facts.clear();
        assertTrue(facts.structures().isEmpty());
        assertTrue(facts.patterns().isEmpty());
    }

    @Test
    void prettify() {
        assertEquals("Trail Ruins", TrimFacts.prettify("trail_ruins"));
        assertEquals("Trail Ruins", TrimFacts.prettify("minecraft:trail_ruins"));
        assertEquals("Village Plains House", TrimFacts.prettify("mymod:village/plains_house"));
        assertEquals("Igloo", TrimFacts.prettify("igloo"));
        assertEquals("A B", TrimFacts.prettify("__a__b_"));
        assertEquals("", TrimFacts.prettify(""));
        assertEquals("The Nether", TrimFacts.dimensionName("the_nether"));
        assertEquals("Overworld", TrimFacts.dimensionName("overworld"));
    }

    // ---------------------------------------------------------------- shipped data

    @Test
    void shippedDataHasEveryVanillaArmorPattern() throws IOException {
        var facts = shipped();
        for (String id : VANILLA_ARMOR_PATTERNS) {
            PatternFacts p = facts.pattern(id);
            assertNotNull(p, id + " is in the shipped data");
            assertEquals("armor", p.kind(), id + " is an armor trim");
            assertFalse(p.isTool(), id);
            assertFalse(p.sources().isEmpty(), id + " has at least one source");
        }
    }

    @Test
    void shippedDataMarksToolTrimsAsTools() throws IOException {
        var facts = shipped();
        for (String id : TOOL_PATTERNS) {
            PatternFacts p = facts.pattern(id);
            assertNotNull(p, id + " is in the shipped data");
            assertEquals("tool", p.kind(), id + " is a tool trim");
            assertTrue(p.isTool(), id);
        }
    }

    @Test
    void shippedSourcesOnlyNameDefinedStructures() throws IOException {
        var facts = shipped();
        assertFalse(facts.patterns().isEmpty());
        for (PatternFacts p : facts.patterns().values()) {
            for (Source s : p.sources()) {
                String sid = s.structure().id();
                Structure defined = facts.structure(sid);
                assertNotNull(defined, p.pattern() + " names structure " + sid + ", which is not in \"structures\"");
                assertSame(defined, s.structure(), p.pattern() + " -> " + sid + " is not a placeholder");
                assertNotNull(defined.icon(), sid + " has an icon");
            }
        }
    }

    @Test
    void shippedStructuresHaveNamespacedBiomesAndIcons() throws IOException {
        var facts = shipped();
        assertFalse(facts.structures().isEmpty());
        for (Structure s : facts.structures().values()) {
            assertFalse(s.name().isBlank(), s.id() + " has a name");
            assertNotNull(s.icon(), s.id() + " has an icon");
            assertTrue(ID.matcher(s.icon()).matches(), s.id() + " icon " + s.icon() + " is namespace:path");
            for (String biome : s.biomes()) {
                assertTrue(ID.matcher(biome).matches(), s.id() + " biome " + biome + " is namespace:path");
            }
        }
    }
}
