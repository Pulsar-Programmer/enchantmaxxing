package net.nosam08.enchantmaxxing.tooltips;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/** Manager and creator of the Enchantment Tooltips. */
public class Enchantips {
    /**
     * Every active build, by the item it belongs to. A key can hold more than one build: two
     * items that are exactly alike (same type, enchantments, work penalty and name) share a key,
     * and each can carry its own build (issue 88). There is no way, or need, to tell such items
     * apart while they stay identical; the builds split onto separate keys the moment an
     * enchantment lands on one of them (see {@link #shift_active_task}).
     */
    public static HashMap<ItemStackKey, ArrayList<EnchantmaxProfile>> ACTIVE_TASKS = new HashMap<>(); //maybe move to Client mod init?

    /** The builds on this item's key, oldest first. Empty (never null) when there are none. */
    public static List<EnchantmaxProfile> builds(ItemStackKey key){
        var list = ACTIVE_TASKS.get(key);
        return list == null ? List.of() : list;
    }

    /** The builds on this item, oldest first. Empty (never null) when there are none. */
    public static List<EnchantmaxProfile> builds(ItemStack item){
        return builds(new ItemStackKey(item));
    }

    /** The oldest build on this item, or null. */
    public static EnchantmaxProfile first_build(ItemStack item){
        var list = builds(item);
        return list.isEmpty() ? null : list.get(0);
    }

    /** Calls {@code action} once per build, with its key. Builds on one key come oldest first. */
    public static void for_each_build(BiConsumer<ItemStackKey, EnchantmaxProfile> action){
        for (var entry : ACTIVE_TASKS.entrySet()) {
            for (var build : entry.getValue()) {
                action.accept(entry.getKey(), build);
            }
        }
    }

    /** Adds a build to a key without any checks (used by loading and by moves between keys). */
    public static void put_build(ItemStackKey key, EnchantmaxProfile build){
        ACTIVE_TASKS.computeIfAbsent(key, k -> new ArrayList<>()).add(build);
    }

    /** Removes this exact build (by identity) from its key. Returns whether it was there. */
    public static boolean remove_build(ItemStackKey key, EnchantmaxProfile build){
        var list = ACTIVE_TASKS.get(key);
        if (list == null) return false;
        boolean removed = list.removeIf(b -> b == build);
        if (list.isEmpty()) ACTIVE_TASKS.remove(key);
        return removed;
    }

    /**
     * Starts the tooltips calculation based on the selected enchantments and their chosen levels.
     *
     * <p>If identical items already carry builds, the new one is added beside them only while
     * there are more identical items in reach (your inventory and the open container) than builds.
     * Otherwise it replaces the newest build, which is what pressing X on a single item has always
     * done. A build equal to one already there is not added twice.
     */
    public static void start_tooltips(ItemStack item, EnchantmaxProfile selected_enchantments){
        selected_enchantments.remember_target();
        var key = new ItemStackKey(item);
        var list = ACTIVE_TASKS.computeIfAbsent(key, k -> new ArrayList<>());

        for (var existing : list) {
            if (same_build(existing, selected_enchantments)) {
                net.nosam08.enchantmaxxing.profiles.ProfileStore.save();
                return;
            }
        }

        if (list.isEmpty()) {
            list.add(selected_enchantments);
        } else if (list.size() < identical_items_in_reach(key)) {
            String group = list.get(0).group != null ? list.get(0).group : UUID.randomUUID().toString();
            for (var existing : list) existing.group = group;
            selected_enchantments.group = group;
            list.add(selected_enchantments);
        } else {
            var replaced = list.remove(list.size() - 1);
            selected_enchantments.group = replaced.group;
            list.add(selected_enchantments);
        }
        net.nosam08.enchantmaxxing.profiles.ProfileStore.save();
    }

    /** Counts items identical to {@code key} that the player can reach right now: every slot of
     * the open menu (which includes their inventory) plus the stack on the cursor. At least 1. */
    public static int identical_items_in_reach(ItemStackKey key){
        var client = Minecraft.getInstance(); // null outside the game, e.g. in unit tests
        var player = client == null ? null : client.player;
        if (player == null) return 1;
        int count = 0;
        var menu = player.containerMenu;
        for (var slot : menu.slots) {
            var stack = slot.getItem();
            if (!stack.isEmpty() && key.equals(new ItemStackKey(stack))) count += stack.getCount();
        }
        var carried = menu.getCarried();
        if (!carried.isEmpty() && key.equals(new ItemStackKey(carried))) count += carried.getCount();
        return Math.max(1, count);
    }

    /** Whether two builds aim at the same enchantments and levels. */
    public static boolean same_build(EnchantmaxProfile a, EnchantmaxProfile b){
        return signature(a.target()).equals(signature(b.target()));
    }

    private static String signature(List<EnchantmentInstance> list){
        return list.stream()
            .map(e -> e.enchantment().getRegisteredName() + "=" + e.level())
            .sorted()
            .reduce("", (x, y) -> x + "," + y);
    }

    /** Generates the tooltips on the physical item. */
    public static void generate_tooltips(List<Component> lines, EnchantmaxProfile selected_enchantments, ItemStack stack){
        for (var ench_level : selected_enchantments.profile) {
            var name = Enchantment.getFullname(ench_level.enchantment(), ench_level.level());
            var insert_idx = enchantment_line_idx(stack);
            lines.add(insert_idx, Component.translatable(name.getString()).withColor(EnchantifyClient.CONFIG.hoverColor.getRGB() & 0xFFFFFF));
        }
    }

    /** Generates the tooltips for every build on the item. With one build this is exactly
     * {@link #generate_tooltips}; with several, each build's list gets a "Build 1 of 2" line. */
    public static void generate_all_tooltips(List<Component> lines, List<EnchantmaxProfile> builds, ItemStack stack){
        if (builds.size() == 1) {
            generate_tooltips(lines, builds.get(0), stack);
            return;
        }
        // Every line goes in at the same index, so later inserts land above earlier ones. Walk the
        // builds backwards and put each header in after its list, so Build 1 ends up on top.
        for (int i = builds.size() - 1; i >= 0; i--) {
            generate_tooltips(lines, builds.get(i), stack);
            lines.add(enchantment_line_idx(stack), Component.translatable(
                "tooltip.enchantify.build_of", i + 1, builds.size()).withColor(0xAAAAAA));
        }
    }
    public static int enchantment_line_idx(ItemStack stack){
        int enchantmentCount = 0;
        boolean is_book = stack.getItem() == Items.ENCHANTED_BOOK || stack.getItem() == Items.BOOK;
        ItemEnchantments enchants = stack.get(is_book ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS);
        
        if (enchants != null) {
            enchantmentCount = enchants.size();
        }
        
        // Insert after item name + enchantments (usually line 0 is name, then enchantments)
        int insertIndex = 1 + enchantmentCount;

        return insertIndex;
    }

    /** Returns the stack's enchantments from the correct component: books keep theirs in
     * STORED_ENCHANTMENTS, everything else in ENCHANTMENTS. Using {@code getEnchantments()}
     * directly returns empty for books, which made every book hash to the same task key. */
    public static ItemEnchantments effective_enchantments(ItemStack stack){
        boolean is_book = stack.getItem() == Items.ENCHANTED_BOOK || stack.getItem() == Items.BOOK;
        ItemEnchantments data = stack.get(is_book
            ? DataComponents.STORED_ENCHANTMENTS
            : DataComponents.ENCHANTMENTS);
        return data != null ? data : ItemEnchantments.EMPTY;
    }

    /** Computes the enchantments gained between two stacks (new or upgraded levels). */
    public static ArrayList<EnchantmentInstance> added_enchantments(ItemStack before, ItemStack after){
        var before_data = effective_enchantments(before);
        var after_data = effective_enchantments(after);
        ArrayList<EnchantmentInstance> added = new ArrayList<>();
        for (var new_ench : after_data.keySet()) {
            int previous_level = before_data.getLevel(new_ench);
            int now_level = after_data.getLevel(new_ench);
            if(now_level > previous_level){
                added.add(new EnchantmentInstance(new_ench, now_level));
            }
        }
        return added;
    }

    /**
     * Shifts the active task by removing what was combined with it.
     *
     * <p>When the item's key holds several builds (identical items, issue 88), the build that
     * wants what was just applied moves with the item; the others stay on the item's old key,
     * which still matches the untouched copies. If none of them clearly wants it (say every build
     * starts with Unbreaking III), the oldest moves. That guess can be wrong, so if a later step
     * puts on an enchantment that clashes with the build the item got, and a build from the same
     * group sitting on another item would take it, the two builds trade items (see
     * {@link #find_swap}).
     */
    public static void shift_active_task(ItemStack item, ArrayList<EnchantmentInstance> enchantments, ItemStack result){
        var key = new ItemStackKey(item);
        var list = ACTIVE_TASKS.get(key);
        if(list == null || list.isEmpty()) return;

        var task = list.get(pick_build(list, enchantments));
        remove_build(key, task);

        if(clashes(task, enchantments)){
            var swap = find_swap(task, result);
            if(swap != null){
                var other_key = swap.getA();
                var other = swap.getB();
                remove_build(other_key, other);
                // The build this item was carrying goes over to the other item...
                task.profile = still_needed(task.target(), other_key.inner());
                if(!task.profile.isEmpty()) put_build(other_key, task);
                // ...and the other item's build comes here, minus what this item already has.
                other.profile = still_needed(other.target(), result);
                if(!other.profile.isEmpty()) put_build(new ItemStackKey(result), other);
                net.nosam08.enchantmaxxing.profiles.ProfileStore.save();
                return;
            }
        }

        for (EnchantmentInstance entry : enchantments) {
            task.profile.removeIf((EnchantmentInstance profile_entry) -> {
                if(!entry.enchantment().getRegisteredName().equals(profile_entry.enchantment().getRegisteredName())) return false;
                if(entry.level() >= profile_entry.level()){
                    //then override
                    return true;
                }
                return false;
            });
        }
        if(task.profile.isEmpty()){ //task hit zero: drop it instead of re-adding
            net.nosam08.enchantmaxxing.profiles.ProfileStore.save();
            return;
        }
        put_build(new ItemStackKey(result), task);
        net.nosam08.enchantmaxxing.profiles.ProfileStore.save();
    }

    /** Picks which of several builds on one key should follow the item that was just enchanted:
     * the one that wants the most of what was applied, never one it clashes with if another fits.
     * Ties go to the oldest build. */
    public static int pick_build(List<EnchantmaxProfile> builds, List<EnchantmentInstance> added){
        int best = 0;
        int best_score = Integer.MIN_VALUE;
        for (int i = 0; i < builds.size(); i++) {
            var build = builds.get(i);
            int score = clashes(build, added) ? -1000 : 0;
            for (var applied : added) {
                for (var wanted : build.profile) {
                    if (same_enchantment(applied, wanted)) { score++; break; }
                }
            }
            if (score > best_score) { best = i; best_score = score; }
        }
        return best;
    }

    /** Whether any of {@code enchantments} can't sit on an item next to this build's goals
     * (Sharpness against a Smite build, Riptide against Loyalty and so on). */
    public static boolean clashes(EnchantmaxProfile build, List<EnchantmentInstance> enchantments){
        for (var e : enchantments) {
            for (var goal : build.target()) {
                if (same_enchantment(e, goal)) continue;
                if (!Enchantment.areCompatible(e.enchantment(), goal.enchantment())) return true;
            }
        }
        return false;
    }

    /** Looks for a build from {@code build}'s group, on another item, to trade places with: that
     * build has to sit fine on {@code result}, and {@code build} has to sit fine on its item.
     * Returns the other build with its key, or null. */
    public static Tuple<ItemStackKey, EnchantmaxProfile> find_swap(EnchantmaxProfile build, ItemStack result){
        if (build.group == null) return null;
        var result_enchants = enchantments_of(result);
        for (var entry : ACTIVE_TASKS.entrySet()) {
            var other_item = enchantments_of(entry.getKey().inner());
            for (var other : entry.getValue()) {
                if (other == build || !build.group.equals(other.group)) continue;
                if (clashes(other, result_enchants)) continue;
                if (clashes(build, other_item)) continue;
                return new Tuple<>(entry.getKey(), other);
            }
        }
        return null;
    }

    /** The goals of {@code target} that {@code stack} doesn't meet yet. */
    public static ArrayList<EnchantmentInstance> still_needed(List<EnchantmentInstance> target, ItemStack stack){
        var have = enchantments_of(stack);
        ArrayList<EnchantmentInstance> left = new ArrayList<>();
        for (var goal : target) {
            boolean met = false;
            for (var h : have) {
                if (same_enchantment(h, goal) && h.level() >= goal.level()) { met = true; break; }
            }
            if (!met) left.add(goal);
        }
        return left;
    }

    /** The stack's enchantments (stored ones for books) as a list. */
    public static ArrayList<EnchantmentInstance> enchantments_of(ItemStack stack){
        var data = effective_enchantments(stack);
        ArrayList<EnchantmentInstance> list = new ArrayList<>();
        for (var ench : data.keySet()) {
            list.add(new EnchantmentInstance(ench, data.getLevel(ench)));
        }
        return list;
    }

    private static boolean same_enchantment(EnchantmentInstance a, EnchantmentInstance b){
        return a.enchantment().getRegisteredName().equals(b.enchantment().getRegisteredName());
    }

    /** Grinding strips every (non-curse) enchantment off the item, so its active task no
     * longer applies: drop it. With several builds on identical items, one is dropped (the
     * oldest), since one item was ground. */
    public static void grindstone_task(ItemStack item){
        var key = new ItemStackKey(item);
        var list = ACTIVE_TASKS.get(key);
        if (list == null || list.isEmpty()) return;
        remove_build(key, list.get(0));
        net.nosam08.enchantmaxxing.profiles.ProfileStore.save();
    }

    /**
     * Returns a copy of the given ItemStack with all enchantments removed, but WP maintained.
     */
    public static ItemStack stripEnchantments(ItemStack stack) {
        ItemStack stripped = new ItemStack(stack.getItem(), stack.getCount());
        if (stack.has(DataComponents.REPAIR_COST)) {
            stripped.set(DataComponents.REPAIR_COST, stack.get(DataComponents.REPAIR_COST));
        }
        return stripped;
    }

    /** Removes the modded orange stuff and all other data except the Enchantment data from the ItemStack. Maintains WP. */
    public static ItemStack strip_extras(ItemStack stack) {
        ItemStack stripped = stripEnchantments(stack);
        // Build a fresh enchantments component instead of referencing the original. Read from the
        // correct source (STORED_ENCHANTMENTS for books) so each book gets a distinct key, and write
        // it back to the same component so the item still renders/tooltips its enchantments.
        boolean is_book = stack.getItem() == Items.ENCHANTED_BOOK || stack.getItem() == Items.BOOK;
        ItemEnchantments source = effective_enchantments(stack);
        ItemEnchantments.Mutable builder = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        source.keySet().forEach(entry ->
            builder.set(entry, source.getLevel(entry))
        );
        stripped.set(is_book ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS, builder.toImmutable());
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            stripped.set(DataComponents.CUSTOM_NAME, stack.get(DataComponents.CUSTOM_NAME));
        }
        // stripped.remove(DataComponents.CUSTOM_DATA); // wipes mod NBT
        return stripped;
    }
}
