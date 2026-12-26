package net.nosam08.enchantmaxxing.trims;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Everything Trim Maxxing (issue #26) remembers for one world, as plain ids, with no Minecraft
 * classes so it can be tested on its own:
 *
 * <ul>
 *   <li>the trim to-do list: patterns you added by hand, plus every pattern a loadout uses;</li>
 *   <li>which smithing templates you have found (seen in your inventory or a container, or ticked by hand);</li>
 *   <li>your trim loadouts: a pattern and material for each armor slot, and each tool slot when the
 *       Tool Trims mod is installed.</li>
 * </ul>
 *
 * Pattern and material ids are registry ids such as {@code minecraft:sentry} and {@code minecraft:gold}.
 */
public final class TrimPlan {

    // ---------------------------------------------------------------- slots and loadouts

    /** A piece of gear a loadout can trim. Tool slots only show when the Tool Trims mod is loaded. */
    public enum Slot {
        HEAD("head", false, "helmet"),
        CHEST("chest", false, "chestplate"),
        LEGS("legs", false, "leggings"),
        FEET("feet", false, "boots"),
        SWORD("sword", true, "sword"),
        PICKAXE("pickaxe", true, "pickaxe"),
        AXE("axe", true, "axe"),
        SHOVEL("shovel", true, "shovel"),
        HOE("hoe", true, "hoe");

        /** Key used in the saved JSON. */
        public final String key;
        /** Whether this is a tool slot (Tool Trims) rather than armor. */
        public final boolean tool;
        /** Item id suffix, e.g. {@code netherite_} + {@code helmet}. */
        public final String itemSuffix;

        Slot(String key, boolean tool, String itemSuffix) {
            this.key = key;
            this.tool = tool;
            this.itemSuffix = itemSuffix;
        }

        @Nullable
        public static Slot byKey(String key) {
            for (Slot s : values()) if (s.key.equals(key)) return s;
            return null;
        }

        /** The armor slots, in head-to-feet order. */
        public static List<Slot> armor() {
            return List.of(HEAD, CHEST, LEGS, FEET);
        }

        /** The tool slots. */
        public static List<Slot> tools() {
            return List.of(SWORD, PICKAXE, AXE, SHOVEL, HOE);
        }

        /** The slots to show: armor always, tools only when {@code toolTrims} is true. */
        public static List<Slot> shown(boolean toolTrims) {
            List<Slot> out = new ArrayList<>(armor());
            if (toolTrims) out.addAll(tools());
            return out;
        }
    }

    /** One slot of a loadout. Either id may be null: no pattern chosen, or no material chosen yet. */
    public record Pick(@Nullable String pattern, @Nullable String material) {
        public static final Pick EMPTY = new Pick(null, null);

        public boolean isEmpty() {
            return this.pattern == null;
        }

        public Pick withPattern(@Nullable String pattern) {
            return new Pick(pattern, this.material);
        }

        public Pick withMaterial(@Nullable String material) {
            return new Pick(this.pattern, material);
        }
    }

    /** The base that stands for whatever you are wearing. */
    public static final String WORN = "worn";

    /** What a loadout can preview on. {@code chainmail} has no tools; tools fall back to iron. */
    public static final List<String> BASES = List.of(
        WORN, "netherite", "diamond", "iron", "golden", "chainmail", "copper", "leather"
    );

    /** A named trim plan for a full set of gear. */
    public static final class Loadout {
        private String name;
        private String base = WORN;
        private final EnumMap<Slot, Pick> picks = new EnumMap<>(Slot.class);

        public Loadout(String name) {
            this.name = name;
        }

        public String name() {
            return this.name;
        }

        public String base() {
            return this.base;
        }

        public void base(String base) {
            this.base = BASES.contains(base) ? base : WORN;
        }

        public Pick pick(Slot slot) {
            return this.picks.getOrDefault(slot, Pick.EMPTY);
        }

        public void pick(Slot slot, Pick pick) {
            if (pick == null || (pick.pattern() == null && pick.material() == null)) {
                this.picks.remove(slot);
            } else {
                this.picks.put(slot, pick);
            }
        }

        /** Puts a pattern on the slots, or takes it off if they all have it. Slots with a material keep it. */
        public void togglePattern(List<Slot> slots, String pattern, @Nullable String material) {
            boolean on = slots.stream().allMatch(slot -> pattern.equals(pick(slot).pattern()));
            for (Slot slot : slots) {
                Pick old = pick(slot);
                pick(slot, on ? Pick.EMPTY : new Pick(pattern, old.isEmpty() ? material : old.material()));
            }
        }

        /** Sets the material (null for any) on those of the slots that have a pattern. */
        public void setMaterial(List<Slot> slots, @Nullable String material) {
            for (Slot slot : slots) if (!pick(slot).isEmpty()) pick(slot, pick(slot).withMaterial(material));
        }

        /** Slots with a pattern chosen, in slot order. */
        public List<Slot> trimmedSlots() {
            List<Slot> out = new ArrayList<>();
            for (Slot s : Slot.values()) if (!pick(s).isEmpty()) out.add(s);
            return out;
        }

        /** Distinct patterns this loadout uses, in slot order. */
        public List<String> patterns() {
            LinkedHashSet<String> out = new LinkedHashSet<>();
            for (Slot s : Slot.values()) {
                String p = pick(s).pattern();
                if (p != null) out.add(p);
            }
            return new ArrayList<>(out);
        }

        /** How many of each material the loadout needs (one per trimmed slot with a material), in slot order. */
        public Map<String, Integer> materials() {
            Map<String, Integer> out = new LinkedHashMap<>();
            for (Slot s : Slot.values()) {
                Pick p = pick(s);
                if (p.pattern() != null && p.material() != null) out.merge(p.material(), 1, Integer::sum);
            }
            return out;
        }
    }

    /** How far one loadout slot is from done. */
    public enum SlotStatus {
        /** No pattern chosen for this slot. */
        EMPTY,
        /** The gear you are wearing or holding already has this trim. */
        DONE,
        /** You have found the template; it just needs applying at a smithing table. */
        READY,
        /** You still need to find the template. */
        MISSING
    }

    // ---------------------------------------------------------------- state

    /** Patterns added to the to-do list by hand, in the order they were added. */
    private final LinkedHashSet<String> wanted = new LinkedHashSet<>();
    /** Templates seen in the inventory or a container. Remembered, since applying a trim uses the template up. */
    private final LinkedHashSet<String> seen = new LinkedHashSet<>();
    /** Hand overrides of "found": true = ticked, false = unticked even though it was seen. */
    private final Map<String, Boolean> manual = new HashMap<>();
    /** Hand overrides of having a trim's material, by {@link #materialKey}. Without one, your inventory decides. */
    private final Map<String, Boolean> manualMaterials = new HashMap<>();
    private final List<Loadout> loadouts = new ArrayList<>();
    /** Whether the to-do list hides patterns you already have. */
    public boolean hideFound = false;

    public void clear() {
        this.wanted.clear();
        this.seen.clear();
        this.manual.clear();
        this.manualMaterials.clear();
        this.loadouts.clear();
        this.hideFound = false;
    }

    // ---------------------------------------------------------------- found

    /** Whether the template for {@code pattern} counts as found. A hand tick or untick wins over sightings. */
    public boolean isFound(String pattern) {
        Boolean m = this.manual.get(pattern);
        if (m != null) return m;
        return this.seen.contains(pattern);
    }

    /** Records that the template was seen. Returns true when this changed what {@link #isFound} says. */
    public boolean markSeen(String pattern) {
        boolean before = isFound(pattern);
        this.seen.add(pattern);
        return before != isFound(pattern);
    }

    /** Ticks or unticks a pattern by hand. */
    public void setFound(String pattern, boolean found) {
        // Clear the override when it would agree with the sightings anyway, so a later sighting still counts.
        if (found == this.seen.contains(pattern)) {
            this.manual.remove(pattern);
        } else {
            this.manual.put(pattern, found);
        }
    }

    public void toggleFound(String pattern) {
        setFound(pattern, !isFound(pattern));
    }

    /** How many of {@code patterns} are found. */
    public int foundCount(Iterable<String> patterns) {
        int n = 0;
        for (String p : patterns) if (isFound(p)) n++;
        return n;
    }

    // ---------------------------------------------------------------- materials

    private static String materialKey(String pattern, String material) {
        return pattern + " " + material;
    }

    /** How many of each material the loadouts need to apply {@code pattern}. */
    public Map<String, Integer> materialsFor(String pattern) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Loadout l : this.loadouts) {
            for (Slot s : Slot.values()) {
                Pick p = l.pick(s);
                if (pattern.equals(p.pattern()) && p.material() != null) out.merge(p.material(), 1, Integer::sum);
            }
        }
        return out;
    }

    /** Whether you have the material for {@code pattern}: what you ticked by hand, else {@code inInventory}. */
    public boolean hasMaterial(String pattern, String material, boolean inInventory) {
        return this.manualMaterials.getOrDefault(materialKey(pattern, material), inInventory);
    }

    /** Ticks or unticks a material by hand. Agreeing with the inventory hands the tick back to it. */
    public void setMaterial(String pattern, String material, boolean has, boolean inInventory) {
        if (has == inInventory) this.manualMaterials.remove(materialKey(pattern, material));
        else this.manualMaterials.put(materialKey(pattern, material), has);
    }

    // ---------------------------------------------------------------- to-do

    public boolean isWanted(String pattern) {
        return this.wanted.contains(pattern);
    }

    public void setWanted(String pattern, boolean wanted) {
        if (wanted) this.wanted.add(pattern);
        else this.wanted.remove(pattern);
    }

    public void toggleWanted(String pattern) {
        setWanted(pattern, !isWanted(pattern));
    }

    /** Whether the pattern is on the to-do list, by hand or because a loadout uses it. */
    public boolean onTodo(String pattern) {
        return isWanted(pattern) || !loadoutsUsing(pattern).isEmpty();
    }

    /** Names of the loadouts that use {@code pattern}. */
    public List<String> loadoutsUsing(String pattern) {
        List<String> out = new ArrayList<>();
        for (Loadout l : this.loadouts) if (l.patterns().contains(pattern)) out.add(l.name());
        return out;
    }

    /** One line of the to-do list. */
    public record TodoRow(String pattern, boolean found, boolean byHand, List<String> loadouts) {}

    /**
     * The to-do list: hand-added patterns, then patterns that only loadouts bring in, each in the
     * order first added. Patterns still missing come first, found ones after; found ones are left out
     * when {@link #hideFound} is on.
     */
    public List<TodoRow> todo() {
        LinkedHashSet<String> order = new LinkedHashSet<>(this.wanted);
        for (Loadout l : this.loadouts) order.addAll(l.patterns());

        List<TodoRow> missing = new ArrayList<>();
        List<TodoRow> found = new ArrayList<>();
        for (String p : order) {
            TodoRow row = new TodoRow(p, isFound(p), isWanted(p), loadoutsUsing(p));
            (row.found() ? found : missing).add(row);
        }
        if (!this.hideFound) missing.addAll(found);
        return missing;
    }

    /** Every pattern on the to-do list (found or not), ignoring {@link #hideFound}. */
    public List<String> todoPatterns() {
        LinkedHashSet<String> order = new LinkedHashSet<>(this.wanted);
        for (Loadout l : this.loadouts) order.addAll(l.patterns());
        return new ArrayList<>(order);
    }

    // ---------------------------------------------------------------- loadouts

    public List<Loadout> loadouts() {
        return Collections.unmodifiableList(this.loadouts);
    }

    @Nullable
    public Loadout loadout(String name) {
        for (Loadout l : this.loadouts) if (l.name().equals(name)) return l;
        return null;
    }

    /** Adds an empty loadout with a free name like "Loadout 2". */
    public Loadout newLoadout() {
        Loadout l = new Loadout(freeName("Loadout"));
        this.loadouts.add(l);
        return l;
    }

    /** Copies a loadout under a free name such as "Netherite set (copy)". */
    public Loadout duplicate(Loadout source) {
        Loadout copy = new Loadout(freeName(source.name() + " (copy)"));
        copy.base(source.base());
        for (Slot s : Slot.values()) copy.pick(s, source.pick(s));
        this.loadouts.add(this.loadouts.indexOf(source) + 1, copy);
        return copy;
    }

    public void remove(Loadout loadout) {
        this.loadouts.remove(loadout);
    }

    /** Renames a loadout. Blank names are refused; a name already taken gets a number. Returns the name used. */
    public String rename(Loadout loadout, String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty() || trimmed.equals(loadout.name())) return loadout.name();
        loadout.name = freeName(trimmed, loadout);
        return loadout.name;
    }

    /** {@code base}, or {@code base 2}, {@code base 3}… whichever no loadout uses yet. */
    String freeName(String base) {
        return freeName(base, null);
    }

    /** {@link #freeName(String)}, not counting {@code except} (the loadout being renamed) as a user of a name. */
    private String freeName(String base, @Nullable Loadout except) {
        if (!taken(base, except)) return base;
        for (int i = 2; ; i++) {
            String candidate = base + " " + i;
            if (!taken(candidate, except)) return candidate;
        }
    }

    private boolean taken(String name, @Nullable Loadout except) {
        Loadout owner = loadout(name);
        return owner != null && owner != except;
    }

    /**
     * Where one slot of a loadout stands, given the trim on the gear in that slot right now
     * ({@code wornPattern}/{@code wornMaterial} are null when the slot is empty or untrimmed).
     * A slot with no material chosen is done once the pattern matches.
     */
    public SlotStatus status(Loadout loadout, Slot slot, @Nullable String wornPattern, @Nullable String wornMaterial) {
        Pick pick = loadout.pick(slot);
        if (pick.isEmpty()) return SlotStatus.EMPTY;
        if (pick.pattern().equals(wornPattern)
            && (pick.material() == null || pick.material().equals(wornMaterial))) {
            return SlotStatus.DONE;
        }
        return isFound(pick.pattern()) ? SlotStatus.READY : SlotStatus.MISSING;
    }

    /** Patterns the loadout uses whose templates are not found yet. */
    public List<String> missingTemplates(Loadout loadout) {
        List<String> out = new ArrayList<>();
        for (String p : loadout.patterns()) if (!isFound(p)) out.add(p);
        return out;
    }

    // ---------------------------------------------------------------- JSON

    /** Saves the plan as a JSON object (see {@link #fromJson} for the layout). */
    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        root.add("wanted", array(this.wanted));
        root.add("seen", array(this.seen));

        root.add("found_by_hand", ticks(this.manual));
        root.add("materials_by_hand", ticks(this.manualMaterials));
        root.addProperty("hide_found", this.hideFound);

        JsonArray loadoutsJson = new JsonArray();
        for (Loadout l : this.loadouts) {
            JsonObject lj = new JsonObject();
            lj.addProperty("name", l.name());
            lj.addProperty("base", l.base());
            JsonObject slots = new JsonObject();
            for (Slot s : Slot.values()) {
                Pick p = l.pick(s);
                if (p.pattern() == null && p.material() == null) continue;
                JsonObject pj = new JsonObject();
                if (p.pattern() != null) pj.addProperty("pattern", p.pattern());
                if (p.material() != null) pj.addProperty("material", p.material());
                slots.add(s.key, pj);
            }
            lj.add("slots", slots);
            loadoutsJson.add(lj);
        }
        root.add("loadouts", loadoutsJson);
        return root;
    }

    /**
     * Replaces this plan with the one saved in {@code root}. Unknown or malformed entries are skipped,
     * so one bad line never loses the rest of the plan.
     *
     * <pre>{
     *   "version": 1,
     *   "wanted": ["minecraft:silence"],
     *   "seen": ["minecraft:sentry"],
     *   "found_by_hand": {"minecraft:ward": true},
     *   "materials_by_hand": {"minecraft:silence minecraft:gold": true},
     *   "hide_found": false,
     *   "loadouts": [{"name": "Main", "base": "netherite",
     *                 "slots": {"head": {"pattern": "minecraft:silence", "material": "minecraft:gold"}}}]
     * }</pre>
     */
    public void fromJson(JsonObject root) {
        clear();
        readStrings(root.get("wanted"), this.wanted);
        readStrings(root.get("seen"), this.seen);

        readTicks(root.get("found_by_hand"), this.manual);
        readTicks(root.get("materials_by_hand"), this.manualMaterials);
        if (root.get("hide_found") instanceof JsonElement h && h.isJsonPrimitive()
            && h.getAsJsonPrimitive().isBoolean()) {
            this.hideFound = h.getAsBoolean();
        }

        if (root.get("loadouts") instanceof JsonArray loadoutsJson) {
            for (JsonElement el : loadoutsJson) {
                if (!(el instanceof JsonObject lj)) continue;
                String name = string(lj.get("name"));
                if (name == null || name.isBlank()) name = "Loadout";
                Loadout l = new Loadout(freeName(name.strip()));
                String base = string(lj.get("base"));
                if (base != null) l.base(base.toLowerCase(Locale.ROOT));
                if (lj.get("slots") instanceof JsonObject slots) {
                    for (Map.Entry<String, JsonElement> e : slots.entrySet()) {
                        Slot slot = Slot.byKey(e.getKey());
                        if (slot == null || !(e.getValue() instanceof JsonObject pj)) continue;
                        l.pick(slot, new Pick(string(pj.get("pattern")), string(pj.get("material"))));
                    }
                }
                this.loadouts.add(l);
            }
        }
    }

    private static JsonObject ticks(Map<String, Boolean> ticks) {
        JsonObject out = new JsonObject();
        ticks.forEach(out::addProperty);
        return out;
    }

    private static void readTicks(@Nullable JsonElement el, Map<String, Boolean> into) {
        if (!(el instanceof JsonObject json)) return;
        for (Map.Entry<String, JsonElement> e : json.entrySet()) {
            if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isBoolean()) {
                into.put(e.getKey(), e.getValue().getAsBoolean());
            }
        }
    }

    private static JsonArray array(Set<String> values) {
        JsonArray out = new JsonArray();
        for (String v : values) out.add(v);
        return out;
    }

    private static void readStrings(@Nullable JsonElement el, Set<String> into) {
        if (!(el instanceof JsonArray arr)) return;
        for (JsonElement v : arr) {
            String s = string(v);
            if (s != null && !s.isBlank()) into.add(s);
        }
    }

    @Nullable
    private static String string(@Nullable JsonElement el) {
        if (el == null || !el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) return null;
        return el.getAsString();
    }
}
