package net.nosam08.enchantmaxxing.builds;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.checklist.Checklist;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/**
 * Several builds on one item key (issue 88, Labs "Separate Builds"). Two items that are exactly alike
 * (same type, enchantments, work penalty and name) share a key in {@link Enchantips#ACTIVE_TASKS}, and
 * each can carry its own build. There is no way, or need, to tell such items apart while they stay
 * identical; the builds split onto separate keys the moment an enchantment lands on one of them
 * (see {@link BuildShift}). With the flag off, a new build replaces the one on its key.
 */
public final class BuildBook {
    private BuildBook() {}

    /** The builds on this key, oldest first. Empty (never null) when there are none. */
    public static List<EnchantmaxProfile> builds(ItemStackKey key){
        return Enchantips.ACTIVE_TASKS.getOrDefault(key, new ArrayList<>());
    }

    /** The builds on this item, oldest first. Empty (never null) when there are none. */
    public static List<EnchantmaxProfile> builds(ItemStack item){
        return builds(new ItemStackKey(item));
    }

    /** The oldest build on this key, or null. */
    public static EnchantmaxProfile first_build(ItemStackKey key){
        var list = builds(key);
        return list.isEmpty() ? null : list.getFirst();
    }

    /** The build that most recently came to this key, or null. */
    public static EnchantmaxProfile newest_build(ItemStackKey key){
        var list = builds(key);
        return list.isEmpty() ? null : list.getLast();
    }

    /** Every build with its key. Builds on one key come oldest first. */
    public static List<Map.Entry<ItemStackKey, EnchantmaxProfile>> all(){
        List<Map.Entry<ItemStackKey, EnchantmaxProfile>> out = new ArrayList<>();
        Enchantips.ACTIVE_TASKS.forEach((key, builds) -> builds.forEach(build -> out.add(Map.entry(key, build))));
        return out;
    }

    /** Adds a build beside any others on the key, whatever the flag says, so that loading a world
     * with it off loses nothing. */
    public static void add_build(ItemStackKey key, EnchantmaxProfile build){
        Enchantips.ACTIVE_TASKS.computeIfAbsent(key, k -> new ArrayList<>()).add(build);
    }

    /** Puts a build on a key: beside the others with the flag on, in their place with it off. */
    public static void put_build(ItemStackKey key, EnchantmaxProfile build){
        if (!LabsConfig.separate_builds) Enchantips.ACTIVE_TASKS.remove(key);
        add_build(key, build);
    }

    /** Takes this exact build (by identity) off its key. Returns whether it was there. */
    public static boolean remove_build(ItemStackKey key, EnchantmaxProfile build){
        var list = Enchantips.ACTIVE_TASKS.get(key);
        if (list == null) return false;
        boolean removed = list.removeIf(b -> b == build);
        if (list.isEmpty()) Enchantips.ACTIVE_TASKS.remove(key);
        return removed;
    }

    /** The full build: its recorded target if there is one, otherwise what is left. */
    public static List<EnchantmentInstance> target(EnchantmaxProfile build){
        return build.build.target.isEmpty() ? build.profile : build.build.target;
    }

    /**
     * Starts a build on an item. With the flag on, it goes beside the builds already there while more
     * identical items are in reach than builds; a build equal to one already there is not added twice.
     * Otherwise it replaces the newest build and keeps that one's ticks, which is what pressing X on a
     * single item has always done.
     */
    public static void start(ItemStack item, EnchantmaxProfile build){
        start(item, build, identical_items_in_reach(new ItemStackKey(item)));
    }

    /** {@link #start(ItemStack, EnchantmaxProfile)} with this many identical items in reach. */
    public static void start(ItemStack item, EnchantmaxProfile build, int in_reach){
        build.build.target = new ArrayList<>(build.profile);
        var key = new ItemStackKey(item);
        var newest = newest_build(key);

        if (LabsConfig.separate_builds && newest != null) {
            var list = builds(key);
            if (list.stream().anyMatch(existing -> same_build(existing, build))) return;
            if (list.size() < in_reach) {
                add_beside(key, build);
                return;
            }
            build.build.group = newest.build.group;
            remove_build(key, newest);
        }
        Checklist.carry_over(newest, build);
        put_build(key, build);
    }

    /** Adds a build beside the ones on this key and puts them all in one group. */
    private static void add_beside(ItemStackKey key, EnchantmaxProfile build){
        var first = first_build(key);
        String group = first.build.group != null ? first.build.group : UUID.randomUUID().toString();
        add_build(key, build);
        for (var member : builds(key)) member.build.group = group;
    }

    /** Counts items identical to {@code key} that the player can reach right now: their inventory,
     * the open container and the cursor. */
    private static int identical_items_in_reach(ItemStackKey key){
        var client = Minecraft.getInstance(); // null outside the game, e.g. in unit tests
        var player = client == null ? null : client.player;
        if (player == null) return 1;
        var inventory = player.getInventory();
        int count = count(key, player.containerMenu.getCarried());
        for (int i = 0; i < inventory.getContainerSize(); i++) count += count(key, inventory.getItem(i));
        for (var slot : player.containerMenu.slots) {
            if (slot.container != inventory) count += count(key, slot.getItem());
        }
        return count;
    }

    private static int count(ItemStackKey key, ItemStack stack){
        return !stack.isEmpty() && key.equals(new ItemStackKey(stack)) ? stack.getCount() : 0;
    }

    /** Whether two builds on one key still want the same enchantments and levels. */
    private static boolean same_build(EnchantmaxProfile a, EnchantmaxProfile b){
        return a.profile.size() == b.profile.size() && a.profile.containsAll(b.profile);
    }
}
