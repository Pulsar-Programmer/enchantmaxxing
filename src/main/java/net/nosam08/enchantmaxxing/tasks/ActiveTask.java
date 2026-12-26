package net.nosam08.enchantmaxxing.tasks;

import java.util.ArrayList;
import java.util.HashMap;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.core.Holder;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.builds.BuildInfo;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;

/** The enchantments one item in this world is still being built toward. Reusable presets are
 * {@link net.nosam08.enchantmaxxing.profiles.Profiles}. */
public class ActiveTask {
    public ArrayList<EnchantmentInstance> enchantments = new ArrayList<>();

    /** What the player ticked by hand on this item's checklist (#106), by enchantment id. */
    public final HashMap<String, ChecklistPlan.Mark> marks = new HashMap<>();

    /** What separate builds (#88) remember about this build. */
    public final BuildInfo build = new BuildInfo();

    /** Empty task, used when loading from disk. */
    public ActiveTask(){}

    public ActiveTask(HashMap<Integer, Tuple<Integer, HashMap<Holder<Enchantment>, Tuple<Integer, EnchantmentButton>>>> selected_enchantments){
        for (Tuple<Integer, HashMap<Holder<Enchantment>, Tuple<Integer, EnchantmentButton>>> bucket_groups : selected_enchantments.values()) {
            for (var hm_entry : bucket_groups.getB().entrySet()) {
                var ench = hm_entry.getKey();
                var level = hm_entry.getValue().getA();
                enchantments.add(new EnchantmentInstance(ench, level));
            }
        }
    }
}
