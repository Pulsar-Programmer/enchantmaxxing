package net.nosam08.enchantmaxxing.sources;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The "how to obtain" data for enchantments: curated hints from JSON files, topped up with
 * generic hints worked out from the enchantment's tags.
 *
 * This class deliberately uses no Minecraft classes, so the parsing and merging rules can be unit
 * tested without a game. {@link EnchantmentSources} is the thin adapter that feeds it tags.
 *
 * File shape:
 * <pre>
 * { "enchantments": {
 *     "minecraft:soul_speed": { "exclusive": true, "sources": [
 *         { "kind": "loot", "where": "Bastion Remnant chests", "note": "" },
 *         { "kind": "bartering", "where": "Piglins (books and iron boots)" } ] } } }
 * </pre>
 * {@code exclusive: true} means the listed sources are the complete set, so tag-based hints are
 * ignored. That matters for treasure enchantments, whose tags would otherwise suggest places that
 * never give them. Unknown kinds and malformed entries are skipped so one typo in a modpack's file
 * doesn't throw away everything else in it.
 */
public final class SourceGuide {
    /** Curated data for one enchantment. */
    private record Entry(boolean exclusive, List<SourceHint> sources) {}

    private static final SourceGuide EMPTY = new SourceGuide(Map.of());

    /** Generic place text used when a hint comes from a tag rather than from a curated file. */
    private static final Map<SourceKind, String> GENERIC_WHERE = new EnumMap<>(SourceKind.class);
    static {
        GENERIC_WHERE.put(SourceKind.ENCHANTING_TABLE, "Any enchanting table");
        GENERIC_WHERE.put(SourceKind.VILLAGER, "Librarian villagers");
        GENERIC_WHERE.put(SourceKind.CHEST_LOOT, "Chests in many structures");
        GENERIC_WHERE.put(SourceKind.FISHING, "Fishing treasure");
        GENERIC_WHERE.put(SourceKind.TRIAL_VAULT, "Trial Chamber vaults");
        GENERIC_WHERE.put(SourceKind.BARTERING, "Piglin bartering");
        GENERIC_WHERE.put(SourceKind.MOB_GEAR, "Gear dropped by mobs");
        GENERIC_WHERE.put(SourceKind.ANVIL, "Combine books at an anvil");
        GENERIC_WHERE.put(SourceKind.UNKNOWN, "Unknown source");
    }

    /** Keyed by enchantment id such as {@code minecraft:mending}. Never modified after creation. */
    private final Map<String, Entry> entries;

    private SourceGuide(Map<String, Entry> entries) {
        this.entries = entries;
    }

    /** A guide with no curated data; every lookup falls back to the tags alone. */
    public static SourceGuide empty() {
        return EMPTY;
    }

    /**
     * Reads one sources file. Entries that are not objects, sources without a known kind or a
     * place, and anything else malformed are skipped rather than failing the whole file.
     *
     * @throws com.google.gson.JsonParseException if the text is not JSON at all; callers that load
     *         user files should catch it and carry on with the other files
     */
    public static SourceGuide parse(Reader json) {
        JsonElement root = JsonParser.parseReader(json);
        if (!root.isJsonObject()) return EMPTY;
        JsonElement enchantments = root.getAsJsonObject().get("enchantments");
        if (enchantments == null || !enchantments.isJsonObject()) return EMPTY;

        Map<String, Entry> parsed = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : enchantments.getAsJsonObject().entrySet()) {
            String id = e.getKey().trim();
            if (id.isEmpty() || !e.getValue().isJsonObject()) continue;
            JsonObject body = e.getValue().getAsJsonObject();

            boolean exclusive = readBoolean(body.get("exclusive"));
            List<SourceHint> hints = new ArrayList<>();
            JsonElement sources = body.get("sources");
            if (sources != null && sources.isJsonArray()) {
                for (JsonElement s : sources.getAsJsonArray()) {
                    SourceHint hint = readHint(s);
                    if (hint != null) hints.add(hint);
                }
            }
            parsed.put(id, new Entry(exclusive, List.copyOf(hints)));
        }
        return new SourceGuide(Collections.unmodifiableMap(parsed));
    }

    /**
     * Returns a guide holding both files' data. When both have the same enchantment id the entry
     * from {@code later} wins outright, so a config file can replace a bundled entry, including
     * turning {@code exclusive} on or off.
     */
    public SourceGuide merge(SourceGuide later) {
        if (later == null || later.entries.isEmpty()) return this;
        if (this.entries.isEmpty()) return later;
        Map<String, Entry> merged = new LinkedHashMap<>(this.entries);
        merged.putAll(later.entries);
        return new SourceGuide(Collections.unmodifiableMap(merged));
    }

    /** True when some file has a curated entry for this enchantment id. */
    public boolean has(String enchantmentId) {
        return enchantmentId != null && entries.containsKey(enchantmentId);
    }

    /**
     * Every known way to get the enchantment, sorted by kind so chips always appear in the same
     * order. Curated hints come first within a kind. Unless the curated entry is exclusive, each
     * kind in {@code fromTags} that the curated list lacks gets a generic hint. Never null.
     *
     * @param enchantmentId id such as {@code minecraft:mending}
     * @param fromTags      kinds implied by the enchantment's tags; may be null or empty
     */
    public List<SourceHint> hints(String enchantmentId, Set<SourceKind> fromTags) {
        Entry entry = enchantmentId == null ? null : entries.get(enchantmentId);
        List<SourceHint> out = new ArrayList<>();
        EnumSet<SourceKind> covered = EnumSet.noneOf(SourceKind.class);
        if (entry != null) {
            out.addAll(entry.sources());
            for (SourceHint h : entry.sources()) covered.add(h.kind());
        }
        if ((entry == null || !entry.exclusive()) && fromTags != null) {
            for (SourceKind kind : fromTags) {
                if (kind != null && covered.add(kind)) {
                    out.add(new SourceHint(kind, GENERIC_WHERE.getOrDefault(kind, kind.label), ""));
                }
            }
        }
        // List.sort is stable, so curated hints keep their file order within a kind.
        out.sort(Comparator.comparingInt(h -> h.kind().ordinal()));
        return out;
    }

    /** One source object, or null when it is malformed or names a kind we don't know. */
    private static SourceHint readHint(JsonElement element) {
        if (element == null || !element.isJsonObject()) return null;
        JsonObject o = element.getAsJsonObject();
        String kindId = readString(o.get("kind"));
        String where = readString(o.get("where"));
        if (kindId == null || where == null || where.isBlank()) return null;
        SourceKind kind = SourceKind.byId(kindId.trim());
        if (kind == null) return null;
        String note = readString(o.get("note"));
        return new SourceHint(kind, where.trim(), note == null ? "" : note.trim());
    }

    private static String readString(JsonElement e) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return null;
        return e.getAsString();
    }

    private static boolean readBoolean(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }
}
