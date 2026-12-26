package net.nosam08.enchantmaxxing.checklist;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.builds.BuildBook;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Mark;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Need;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Sighting;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.profiles.ProfileStore;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/**
 * The item checklists (issue #106): for each active task, the enchantments its item still needs,
 * ticked off by hand. Matching books are spotted in the player's inventory, in containers they open
 * and in villager trades; with Labs "Autocheck" those boxes turn partial by themselves.
 * {@link ChecklistMenu} shows one item's list.
 *
 * The needs are read straight from the task's profile, so applying an enchantment makes its line drop
 * off by itself. Hand ticks belong to one item and live on its profile ({@link EnchantmaxProfile#marks}).
 * Where books were seen is shared by all items and stored per world (see {@link ChecklistStore}).
 */
public final class Checklist {

    private Checklist() {}

    /**
     * One checklist line, with the enchantment the screen needs to draw it.
     *
     * @param constraint whether the anvil order needs this book first among those still open
     */
    public record Entry(Row row, Holder<Enchantment> enchantment, boolean constraint) {}

    /** Highest book level seen in a container, by enchantment id. */
    static final Map<String, Integer> STORAGE = new HashMap<>();
    /** Highest book level seen in a villager's trades, by enchantment id. */
    static final Map<String, Integer> VILLAGER = new HashMap<>();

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

    /** An enchanted book holding just this enchantment, for a line's icon. */
    static ItemStack book(Holder<Enchantment> enchantment, int level) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(enchantment, level);
        return book;
    }

    private static Row resolve(Need need, List<Sighting> seen, Mark mark) {
        return ChecklistPlan.resolve(need, seen, mark, LabsConfig.autocheck);
    }

    /** One item's checklist, in the order its profile lists the enchantments, given its anvil order. */
    public static List<Entry> entries(EnchantmaxProfile profile, String order) {
        var seen = sightings();
        List<Row> rows = new ArrayList<>(profile.profile.size());
        for (EnchantmentInstance inst : profile.profile) {
            Need need = new Need(inst.enchantment().getRegisteredName(), inst.level(),
                inst.enchantment().is(EnchantmentTags.IN_ENCHANTING_TABLE));
            rows.add(resolve(need, seen, profile.marks.get(need.id())));
        }
        Set<String> constraint = ChecklistPlan.constraint(order,
            rows.stream().filter(row -> !row.done()).map(row -> row.need().id()).collect(Collectors.toSet()));
        List<Entry> out = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            out.add(new Entry(row, profile.profile.get(i).enchantment(),
                constraint.contains(row.need().id())));
        }
        return out;
    }

    /** Toggles one line of one item's checklist to {@code target} (READY or PARTIAL), or back off it. */
    public static void toggle(EnchantmaxProfile profile, Need need, Status target) {
        var seen = sightings();
        Row current = resolve(need, seen, profile.marks.get(need.id()));
        Row automatic = resolve(need, seen, null);
        Mark next = ChecklistPlan.toggle(current, automatic, target);
        if (next == null) profile.marks.remove(need.id());
        else profile.marks.put(need.id(), next);
        ProfileStore.save();
    }

    /** Keeps an item's hand ticks when its build is planned again, for the enchantments that did not change. */
    public static void carry_over(EnchantmaxProfile from, EnchantmaxProfile to) {
        if (from == null || from == to) return;
        for (EnchantmentInstance old : from.profile) {
            String id = old.enchantment().getRegisteredName();
            Mark mark = from.marks.get(id);
            if (mark == null) continue;
            for (EnchantmentInstance now : to.profile) {
                if (now.level() == old.level() && now.enchantment().getRegisteredName().equals(id)) to.marks.put(id, mark);
            }
        }
    }

    /**
     * Records the enchanted books among these stacks as seen at {@code source} (STORAGE or VILLAGER),
     * keeping the highest level per enchantment. A new or better book clears an untick
     * for that enchantment. Saves only when something new was learned.
     */
    public static void saw(Collection<ItemStack> stacks, Source source) {
        Map<String, Integer> into = source == Source.VILLAGER ? VILLAGER : STORAGE;
        boolean[] changed = {false};
        boolean[] unticked = {false};
        for (ItemStack stack : stacks) {
            books(stack, (id, level) -> {
                Integer prev = into.get(id);
                if (prev == null || prev < level) {
                    into.put(id, level);
                    // Fresh evidence beats an old untick.
                    for (var task : BuildBook.all()) {
                        unticked[0] |= task.getValue().marks.remove(id, Mark.NEED);
                    }
                    changed[0] = true;
                }
            });
        }
        if (changed[0]) ChecklistStore.save();
        if (unticked[0]) ProfileStore.save();
    }

    /**
     * Called after enchantments are applied to an item, giving {@code result}: the book that covered
     * them has been used up, so drop that item's ticks for them and the container sighting. Villager
     * sightings stay, since the villager still sells it.
     */
    public static void consumed(Collection<EnchantmentInstance> applied, ItemStack result) {
        EnchantmaxProfile profile = BuildBook.newest_build(new ItemStackKey(result));
        boolean unticked = false;
        boolean forgotten = false;
        for (EnchantmentInstance inst : applied) {
            String id = inst.enchantment().getRegisteredName();
            if (profile != null) unticked |= profile.marks.remove(id) != null;
            Integer stored = STORAGE.get(id);
            if (stored != null && stored <= inst.level()) {
                STORAGE.remove(id);
                forgotten = true;
            }
        }
        if (unticked) ProfileStore.save();
        if (forgotten) ChecklistStore.save();
    }

    /** Whether this enchantment is ticked on this item's checklist. Used by the hover guide. */
    public static boolean covered(EnchantmaxProfile profile, EnchantmentInstance inst) {
        String id = inst.enchantment().getRegisteredName();
        return resolve(new Need(id, inst.level(), false), sightings(), profile.marks.get(id)).done();
    }

    /** Forgets the remembered books (on disconnect, after the store has flushed). */
    public static void clear() {
        STORAGE.clear();
        VILLAGER.clear();
    }

    /** Serializes one item's hand ticks, saved with its task in {@code profiles.json}. */
    public static JsonObject marks_to_json(EnchantmaxProfile profile) {
        JsonObject marks = new JsonObject();
        profile.marks.forEach((id, mark) -> marks.addProperty(id, mark.name()));
        return marks;
    }

    /** Restores what {@link #marks_to_json} wrote. Missing or unknown values are skipped. */
    public static void marks_from_json(JsonElement marks, EnchantmaxProfile profile) {
        if (marks == null || !marks.isJsonObject()) return;
        for (var e : marks.getAsJsonObject().entrySet()) {
            try {
                profile.marks.put(e.getKey(), Mark.valueOf(e.getValue().getAsString()));
            } catch (RuntimeException ignored) {}
        }
    }

    /** Serializes the remembered books for {@link ChecklistStore}. */
    public static JsonObject to_json() {
        JsonObject root = new JsonObject();
        root.add("storage", levels(STORAGE));
        root.add("villager", levels(VILLAGER));
        return root;
    }

    private static JsonObject levels(Map<String, Integer> map) {
        JsonObject o = new JsonObject();
        map.forEach(o::addProperty);
        return o;
    }

    /** Replaces the remembered books with what {@link #to_json()} wrote. Unknown values are skipped. */
    public static void from_json(JsonObject root) {
        clear();
        if (root == null) return;
        read_levels(root, "storage", STORAGE);
        read_levels(root, "villager", VILLAGER);
    }

    private static void read_levels(JsonObject root, String key, Map<String, Integer> into) {
        if (!root.has(key) || !root.get(key).isJsonObject()) return;
        for (var e : root.getAsJsonObject(key).entrySet()) {
            try {
                into.put(e.getKey(), e.getValue().getAsInt());
            } catch (RuntimeException ignored) {}
        }
    }
}
