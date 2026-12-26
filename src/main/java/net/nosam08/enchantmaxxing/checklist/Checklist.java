package net.nosam08.enchantmaxxing.checklist;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Mark;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Need;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Sighting;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;

/**
 * The Enchantment Checklist (issue #106): every enchantment the active tasks still need, ticked off
 * as matching books turn up in the player's inventory, in a container they open, or in a villager's
 * trades, and ordered so the next thing to get from the enchanting table is on top.
 *
 * The needs are never stored: they are read fresh from {@link Enchantips#ACTIVE_TASKS} each time,
 * so applying an enchantment at the anvil or table makes it drop off by itself. What is stored, per
 * world, is where books were seen and what the player ticked by hand (see {@link ChecklistStore}).
 */
public final class Checklist {

    private Checklist() {}

    /** One checklist line, with what the screen needs to draw it. */
    public record Entry(Row row, Holder<Enchantment> enchantment, List<ItemStack> items) {
        public String id() {
            return row.need().id();
        }
    }

    /** Hand marks, by enchantment id. */
    static final Map<String, Mark> MARKS = new HashMap<>();
    /** Highest book level seen in a container, by enchantment id. */
    static final Map<String, Integer> STORAGE = new HashMap<>();
    /** Highest book level seen in a villager's trades, by enchantment id. */
    static final Map<String, Integer> VILLAGER = new HashMap<>();

    /** Whether the screen hides rows that are already covered. Remembered per world. */
    public static boolean hide_done = false;

    /** What the active tasks need, keyed by enchantment id, in task order. */
    private record Requirement(Holder<Enchantment> holder, int level, int demand, List<ItemStack> items) {}

    private static Map<String, Requirement> requirements() {
        Map<String, Requirement> out = new LinkedHashMap<>();
        Enchantips.ACTIVE_TASKS.forEach((key, profile) -> {
            for (EnchantmentInstance inst : profile.profile) {
                String id = inst.enchantment().getRegisteredName();
                Requirement prev = out.get(id);
                if (prev == null) {
                    List<ItemStack> items = new ArrayList<>();
                    items.add(key.inner());
                    out.put(id, new Requirement(inst.enchantment(), inst.level(), 1, items));
                } else {
                    prev.items().add(key.inner());
                    out.put(id, new Requirement(prev.holder(), Math.max(prev.level(), inst.level()), prev.demand() + 1, prev.items()));
                }
            }
        });
        return out;
    }

    private static List<Need> needs(Map<String, Requirement> reqs) {
        List<Need> needs = new ArrayList<>(reqs.size());
        reqs.forEach((id, r) -> needs.add(new Need(id, r.level(), r.demand(), r.holder().is(EnchantmentTags.IN_ENCHANTING_TABLE))));
        return needs;
    }

    /** Every place a book was seen: the live inventory plus the remembered containers and villagers. */
    private static List<Sighting> sightings() {
        List<Sighting> out = new ArrayList<>();
        // No client yet (early startup, or the unit tests): nothing is in the inventory.
        var client = Minecraft.getInstance();
        var player = client == null ? null : client.player;
        if (player != null) {
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                books(inv.getItem(i), (id, level) -> out.add(new Sighting(id, Source.INVENTORY, level)));
            }
            // Whatever is on the cursor in an open screen is in hand too.
            if (player.containerMenu != null) {
                books(player.containerMenu.getCarried(), (id, level) -> out.add(new Sighting(id, Source.INVENTORY, level)));
            }
        }
        STORAGE.forEach((id, level) -> out.add(new Sighting(id, Source.STORAGE, level)));
        VILLAGER.forEach((id, level) -> out.add(new Sighting(id, Source.VILLAGER, level)));
        return out;
    }

    private interface BookVisitor {
        void visit(String id, int level);
    }

    /** Visits each stored enchantment on an enchanted book. Anything else is ignored: an enchantment
     * on a sword cannot be moved onto other gear, so only books count as having it. */
    private static void books(ItemStack stack, BookVisitor visitor) {
        if (stack == null || stack.isEmpty() || stack.getItem() != Items.ENCHANTED_BOOK) return;
        var data = Enchantips.effective_enchantments(stack);
        for (var ench : data.keySet()) {
            visitor.visit(ench.getRegisteredName(), data.getLevel(ench));
        }
    }

    /** The checklist, highest priority first, then the covered rows. Empty when there are no active tasks. */
    public static List<Entry> entries() {
        var reqs = requirements();
        var rows = ChecklistPlan.plan(needs(reqs), sightings(), MARKS);
        List<Entry> out = new ArrayList<>(rows.size());
        for (Row row : rows) {
            Requirement r = reqs.get(row.need().id());
            out.add(new Entry(row, r.holder(), r.items()));
        }
        return out;
    }

    /** Toggles "I have it" for the enchantment with this id. */
    public static void toggle_have(String id) {
        toggle(id, false);
    }

    /** Toggles "a villager sells it" for the enchantment with this id. */
    public static void toggle_villager(String id) {
        toggle(id, true);
    }

    private static void toggle(String id, boolean villager) {
        var reqs = requirements();
        Requirement r = reqs.get(id);
        if (r == null) return;
        Need need = new Need(id, r.level(), r.demand(), r.holder().is(EnchantmentTags.IN_ENCHANTING_TABLE));
        var seen = sightings();
        Row current = ChecklistPlan.resolve(need, seen, MARKS.get(id));
        Row automatic = ChecklistPlan.resolve(need, seen, null);
        Mark next = villager ? ChecklistPlan.toggleVillager(current, automatic) : ChecklistPlan.toggleHave(current, automatic);
        if (next == null) MARKS.remove(id);
        else MARKS.put(id, next);
        ChecklistStore.save();
    }

    /** Clears every hand mark and every remembered sighting. */
    public static void reset() {
        MARKS.clear();
        STORAGE.clear();
        VILLAGER.clear();
        ChecklistStore.save();
    }

    /** Flips whether covered rows are hidden. */
    public static void toggle_hide_done() {
        hide_done = !hide_done;
        ChecklistStore.save();
    }

    /**
     * Records the enchanted books among these stacks as seen at {@code source} (STORAGE or VILLAGER),
     * keeping the highest level per enchantment. A new or better book clears an "I still need it"
     * untick for that enchantment. Saves only when something new was learned.
     */
    public static void saw(Collection<ItemStack> stacks, Source source) {
        Map<String, Integer> into = source == Source.VILLAGER ? VILLAGER : STORAGE;
        boolean[] changed = {false};
        for (ItemStack stack : stacks) {
            books(stack, (id, level) -> {
                Integer prev = into.get(id);
                if (prev == null || prev < level) {
                    into.put(id, level);
                    // Fresh evidence beats an old "I still need it" untick.
                    if (MARKS.get(id) == Mark.NEED) MARKS.remove(id);
                    changed[0] = true;
                }
            });
        }
        if (changed[0]) ChecklistStore.save();
    }

    /**
     * Called when enchantments are applied to a task's item: the book that covered them has been
     * used up, so drop its "have it" mark and its container sighting. Villager sightings stay, since
     * the villager still sells it.
     */
    public static void consumed(Collection<EnchantmentInstance> applied) {
        boolean changed = false;
        for (EnchantmentInstance inst : applied) {
            String id = inst.enchantment().getRegisteredName();
            if (MARKS.get(id) == Mark.HAVE) {
                MARKS.remove(id);
                changed = true;
            }
            Integer stored = STORAGE.get(id);
            if (stored != null && stored <= inst.level()) {
                STORAGE.remove(id);
                changed = true;
            }
        }
        if (changed) ChecklistStore.save();
    }

    /** Whether this enchantment, at this level, is covered on the checklist. Used by the hover guide. */
    public static boolean covered(Holder<Enchantment> enchantment, int level) {
        String id = enchantment.getRegisteredName();
        Need need = new Need(id, level, 1, false);
        return ChecklistPlan.resolve(need, sightings(), MARKS.get(id)).done();
    }

    /** Forgets everything (on disconnect, after the store has flushed). */
    public static void clear() {
        MARKS.clear();
        STORAGE.clear();
        VILLAGER.clear();
        hide_done = false;
    }

    /** Serializes the remembered state for {@link ChecklistStore}. */
    public static JsonObject to_json() {
        JsonObject root = new JsonObject();
        JsonObject marks = new JsonObject();
        MARKS.forEach((id, mark) -> marks.addProperty(id, mark.name()));
        root.add("marks", marks);
        root.add("storage", levels(STORAGE));
        root.add("villager", levels(VILLAGER));
        root.addProperty("hide_done", hide_done);
        return root;
    }

    private static JsonObject levels(Map<String, Integer> map) {
        JsonObject o = new JsonObject();
        map.forEach(o::addProperty);
        return o;
    }

    /** Replaces the remembered state with what {@link #to_json()} wrote. Unknown values are skipped. */
    public static void from_json(JsonObject root) {
        clear();
        if (root == null) return;
        if (root.has("marks") && root.get("marks").isJsonObject()) {
            for (var e : root.getAsJsonObject("marks").entrySet()) {
                try {
                    MARKS.put(e.getKey(), Mark.valueOf(e.getValue().getAsString()));
                } catch (RuntimeException ignored) {}
            }
        }
        read_levels(root, "storage", STORAGE);
        read_levels(root, "villager", VILLAGER);
        if (root.has("hide_done")) {
            try { hide_done = root.get("hide_done").getAsBoolean(); } catch (RuntimeException ignored) {}
        }
    }

    private static void read_levels(JsonObject root, String key, Map<String, Integer> into) {
        if (!root.has(key) || !root.get(key).isJsonObject()) return;
        for (var e : root.getAsJsonObject(key).entrySet()) {
            try {
                into.put(e.getKey(), e.getValue().getAsInt());
            } catch (RuntimeException ignored) {}
        }
    }

    /** True when at least one task is active, so the checklist has something to show. */
    public static boolean has_tasks() {
        for (EnchantmaxProfile p : Enchantips.ACTIVE_TASKS.values()) {
            if (!p.profile.isEmpty()) return true;
        }
        return false;
    }
}
