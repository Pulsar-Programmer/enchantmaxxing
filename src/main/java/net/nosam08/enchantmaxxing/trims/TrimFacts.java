package net.nosam08.enchantmaxxing.trims;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Where each smithing template is found and how to duplicate it, read from
 * {@code assets/<namespace>/trims/trim_sources.json} (see the shipped file for the layout).
 * Plain data with no Minecraft classes, so it can be tested on its own; {@link TrimCatalog}
 * loads the files from the resource manager.
 */
public final class TrimFacts {

    /** A structure that holds templates, with the dimension and biomes it generates in. */
    public record Structure(String id, String name, String dimension, @Nullable String icon,
                            List<String> biomes) {}

    /** One place a template can come from: the structure, how (chest, mob drop…) and the odds. */
    public record Source(Structure structure, @Nullable String how, @Nullable String chance) {}

    /** What is known about one trim pattern. {@code kind} is "armor" or "tool". */
    public record PatternFacts(String pattern, String kind, List<Source> sources,
                               @Nullable String duplicateWith) {
        public boolean isTool() {
            return "tool".equals(this.kind);
        }
    }

    /** A source as written in a file: the structure is only an id until every file is merged. */
    private record RawSource(String structure, @Nullable String how, @Nullable String chance) {}

    private record RawPattern(String kind, List<RawSource> sources, @Nullable String duplicateWith) {}

    private final Map<String, Structure> structures = new LinkedHashMap<>();
    private final Map<String, RawPattern> rawPatterns = new LinkedHashMap<>();
    /** Patterns with their structures looked up; rebuilt after every {@link #merge}, so files can come in any order. */
    @Nullable private Map<String, PatternFacts> patterns;

    public Map<String, Structure> structures() {
        return Collections.unmodifiableMap(this.structures);
    }

    public Map<String, PatternFacts> patterns() {
        return Collections.unmodifiableMap(resolved());
    }

    @Nullable
    public PatternFacts pattern(String id) {
        return resolved().get(id);
    }

    /** Links every pattern's sources to the structures as they stand now; an unknown id gets a placeholder named after it. */
    private Map<String, PatternFacts> resolved() {
        if (this.patterns != null) return this.patterns;
        Map<String, PatternFacts> out = new LinkedHashMap<>();
        for (Map.Entry<String, RawPattern> e : this.rawPatterns.entrySet()) {
            RawPattern raw = e.getValue();
            List<Source> sources = new ArrayList<>();
            for (RawSource src : raw.sources()) {
                Structure structure = this.structures.get(src.structure());
                if (structure == null) {
                    structure = new Structure(src.structure(), prettify(src.structure()), "overworld", null, List.of());
                }
                sources.add(new Source(structure, src.how(), src.chance()));
            }
            out.put(e.getKey(), new PatternFacts(e.getKey(), raw.kind(), List.copyOf(sources), raw.duplicateWith()));
        }
        this.patterns = out;
        return out;
    }

    @Nullable
    public Structure structure(String id) {
        return this.structures.get(id);
    }

    /** Patterns found in a structure, for "also found here" lines. */
    public List<String> patternsFoundIn(String structureId) {
        List<String> out = new ArrayList<>();
        for (PatternFacts p : resolved().values()) {
            for (Source s : p.sources()) {
                if (s.structure().id().equals(structureId)) {
                    out.add(p.pattern());
                    break;
                }
            }
        }
        return out;
    }

    public void clear() {
        this.structures.clear();
        this.rawPatterns.clear();
        this.patterns = null;
    }

    /**
     * Adds one file's structures and patterns. Entries with an id already loaded replace the earlier
     * ones, so a resource pack can correct or extend the shipped data. Sources are linked to structures
     * when read, so a structure may be defined in a file merged before or after the patterns that use
     * it; a source naming a structure no file defines gets a placeholder named after the id.
     */
    public void merge(JsonObject root) {
        if (root.get("structures") instanceof JsonObject structuresJson) {
            for (Map.Entry<String, JsonElement> e : structuresJson.entrySet()) {
                if (!(e.getValue() instanceof JsonObject sj)) continue;
                String id = e.getKey();
                String name = string(sj.get("name"));
                List<String> biomes = new ArrayList<>();
                if (sj.get("biomes") instanceof JsonArray arr) {
                    for (JsonElement b : arr) {
                        String biome = string(b);
                        if (biome != null) biomes.add(biome);
                    }
                }
                this.structures.put(id, new Structure(
                    id,
                    name != null ? name : prettify(id),
                    orDefault(string(sj.get("dimension")), "overworld"),
                    string(sj.get("icon")),
                    List.copyOf(biomes)));
            }
        }

        if (root.get("patterns") instanceof JsonObject patternsJson) {
            for (Map.Entry<String, JsonElement> e : patternsJson.entrySet()) {
                if (!(e.getValue() instanceof JsonObject pj)) continue;
                List<RawSource> sources = new ArrayList<>();
                if (pj.get("found_in") instanceof JsonArray arr) {
                    for (JsonElement el : arr) {
                        if (!(el instanceof JsonObject src)) continue;
                        String sid = string(src.get("structure"));
                        if (sid == null) continue;
                        sources.add(new RawSource(sid, string(src.get("how")), string(src.get("chance"))));
                    }
                }
                this.rawPatterns.put(e.getKey(), new RawPattern(
                    orDefault(string(pj.get("kind")), "armor"),
                    List.copyOf(sources),
                    string(pj.get("duplicate_with"))));
            }
        }
        this.patterns = null;
    }

    /** "trail_ruins" or "minecraft:trail_ruins" to "Trail Ruins". */
    public static String prettify(String id) {
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        StringBuilder sb = new StringBuilder();
        for (String word : path.split("[_/]")) {
            if (word.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }

    /** "the_nether" to "The Nether", "overworld" to "Overworld". */
    public static String dimensionName(String dimension) {
        return prettify(dimension);
    }

    private static String orDefault(@Nullable String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    @Nullable
    private static String string(@Nullable JsonElement el) {
        if (el == null || !el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) return null;
        return el.getAsString();
    }
}
