package net.nosam08.enchantmaxxing.tooltips.ds;

import java.util.ArrayList;
import java.util.HashMap;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.core.Holder;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;

public class EnchantmaxProfile {
    /** What is still left to apply. Shrinks as enchantments land on the item. */
    public ArrayList<EnchantmentInstance> profile = new ArrayList<>();

    /** The whole build as it was chosen, never shrunk. Lets a build be moved onto another item
     * (see {@code Enchantips#swap_builds}) by working out again what that item still needs.
     * Empty for builds loaded from a save that predates it; {@link #target()} falls back then. */
    public ArrayList<EnchantmentInstance> target = new ArrayList<>();

    /** Builds that were started on identical items share a group id (issue 88). Two builds in a
     * group may trade items while the items are still interchangeable. Null when the build was
     * the only one on its item. */
    public String group = null;

    /** Empty profile, used when loading from disk. */
    public EnchantmaxProfile(){}

    public EnchantmaxProfile(HashMap<Integer, Tuple<Integer, HashMap<Holder<Enchantment>, Tuple<Integer, EnchantmentButton>>>> selected_enchantments){
        for (Tuple<Integer, HashMap<Holder<Enchantment>, Tuple<Integer, EnchantmentButton>>> bucket_groups : selected_enchantments.values()) {
            for (var hm_entry : bucket_groups.getB().entrySet()) {
                var ench = hm_entry.getKey();
                var level = hm_entry.getValue().getA();
                profile.add(new EnchantmentInstance(ench, level));
            }
        }
    }

    /** The full build: {@link #target} if recorded, otherwise what is left. */
    public ArrayList<EnchantmentInstance> target(){
        return target.isEmpty() ? profile : target;
    }

    /** Records the current remaining list as the full build, if none was recorded yet. */
    public void remember_target(){
        if (target.isEmpty()) target = new ArrayList<>(profile);
    }
}
