package net.nosam08.enchantmaxxing.builds;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;

/** What separate builds (issue 88) remember about one build, held in {@link EnchantmaxProfile#build}. */
public class BuildInfo {
    /** The whole build as it was chosen, never shrunk, so it can move onto another item by working out
     * again what that item still needs. Empty until {@link BuildBook#start} or a load fills it. */
    public List<EnchantmentInstance> target = new ArrayList<>();

    /** Builds started on identical items share a group id, so they may trade items later. Null
     * when the build was the only one on its item. */
    public String group = null;

    /** Adds the build's data to its saved task. A target equal to what is left is not written. */
    public static void write(JsonObject task, EnchantmaxProfile build) {
        var info = build.build;
        if (!info.target.isEmpty() && !info.target.equals(build.profile)) {
            JsonArray target = new JsonArray();
            for (EnchantmentInstance goal : info.target) {
                JsonObject g = new JsonObject();
                g.addProperty("id", goal.enchantment().getRegisteredName());
                g.addProperty("level", goal.level());
                target.add(g);
            }
            task.add("target", target);
        }
        if (info.group != null) task.addProperty("group", info.group);
    }

    /** Restores what {@link #write} saved. Without a target, what is left is the target. */
    public static void read(JsonObject task, EnchantmaxProfile build, HolderLookup.RegistryLookup<Enchantment> enchantments) {
        var info = build.build;
        if (task.has("target")) {
            for (JsonElement element : task.getAsJsonArray("target")) {
                JsonObject g = element.getAsJsonObject();
                Identifier id = Identifier.tryParse(g.get("id").getAsString());
                if (id == null) continue;
                int level = g.get("level").getAsInt();
                enchantments.get(ResourceKey.create(Registries.ENCHANTMENT, id))
                    .ifPresent(ench -> info.target.add(new EnchantmentInstance(ench, level)));
            }
        }
        if (info.target.isEmpty()) info.target.addAll(build.profile);
        if (task.has("group")) info.group = task.get("group").getAsString();
    }
}
