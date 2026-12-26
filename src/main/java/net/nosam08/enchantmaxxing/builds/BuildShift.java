package net.nosam08.enchantmaxxing.builds;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/**
 * Moves builds when an item changes (issue 88). When the item's key holds several builds, the
 * build that wants what was just applied moves with the item; the others stay on the old key,
 * which still matches the untouched copies. If none clearly wants it (say every build starts with
 * Unbreaking III), the oldest moves. That guess can be wrong, so if a later step puts on an
 * enchantment that clashes with the build the item got, and a build from the same group on
 * another item would take it, the two builds trade items.
 */
public final class BuildShift {
    private BuildShift() {}

    /** Shifts a build from {@code item}'s key to {@code result}'s, removing what was applied. */
    public static void shift(ItemStack item, List<EnchantmentInstance> enchantments, ItemStack result){
        var key = new ItemStackKey(item);
        var list = BuildBook.builds(key);
        if (list.isEmpty()) return;

        var task = list.get(pick_build(list, enchantments));
        BuildBook.remove_build(key, task);

        if (clashes(task, enchantments)) {
            var swap = find_swap(task, result);
            if (swap != null) {
                var other_key = swap.getA();
                var other = swap.getB();
                BuildBook.remove_build(other_key, other);
                // The build this item was carrying goes over to the other item...
                task.profile = still_needed(BuildBook.target(task), other_key.inner());
                if (!task.profile.isEmpty()) BuildBook.add_build(other_key, task);
                // ...and the other item's build comes here, minus what this item already has.
                other.profile = still_needed(BuildBook.target(other), result);
                if (!other.profile.isEmpty()) BuildBook.add_build(new ItemStackKey(result), other);
                return;
            }
        }

        for (EnchantmentInstance entry : enchantments) {
            task.profile.removeIf((EnchantmentInstance profile_entry) -> {
                if (!same_enchantment(entry, profile_entry)) return false;
                return entry.level() >= profile_entry.level();
            });
        }
        if (task.profile.isEmpty()) return; // task hit zero: drop it instead of re-adding
        BuildBook.put_build(new ItemStackKey(result), task);
    }

    /** Grinding strips the item, so one build on its key goes (the oldest: identical items can't
     * be told apart, and only one of them was ground). */
    public static boolean grind(ItemStack item){
        var key = new ItemStackKey(item);
        return BuildBook.remove_build(key, BuildBook.first_build(key));
    }

    /** Which of several builds on one key should follow the item that was just enchanted: the one
     * that wants the most of what was applied, never one it clashes with if another fits. Ties go
     * to the oldest build. */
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
            for (var goal : BuildBook.target(build)) {
                if (same_enchantment(e, goal)) continue;
                if (!Enchantment.areCompatible(e.enchantment(), goal.enchantment())) return true;
            }
        }
        return false;
    }

    /** A build from {@code build}'s group, on another item, to trade places with: that build has
     * to sit fine on {@code result}, and {@code build} has to sit fine on its item. Returns the
     * other build with its key, or null. */
    public static Tuple<ItemStackKey, EnchantmaxProfile> find_swap(EnchantmaxProfile build, ItemStack result){
        var group = build.build.group;
        if (group == null) return null;
        var result_enchants = enchantments_of(result);
        for (var entry : Enchantips.ACTIVE_TASKS.entrySet()) {
            var other_item = enchantments_of(entry.getKey().inner());
            for (var other : entry.getValue()) {
                if (other == build || !group.equals(other.build.group)) continue;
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
        var data = Enchantips.effective_enchantments(stack);
        ArrayList<EnchantmentInstance> list = new ArrayList<>();
        for (var ench : data.keySet()) {
            list.add(new EnchantmentInstance(ench, data.getLevel(ench)));
        }
        return list;
    }

    private static boolean same_enchantment(EnchantmentInstance a, EnchantmentInstance b){
        return a.enchantment().getRegisteredName().equals(b.enchantment().getRegisteredName());
    }
}
