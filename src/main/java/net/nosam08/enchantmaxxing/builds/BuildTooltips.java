package net.nosam08.enchantmaxxing.builds;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;

/** Hover lines for an item that carries several builds (issue 88). */
public final class BuildTooltips {
    private BuildTooltips() {}

    /** With one build this is exactly {@link Enchantips#generate_tooltips}; with several, each
     * build's list gets a gray "1/2" above it. */
    public static void generate(List<Component> lines, List<EnchantmaxProfile> builds, ItemStack stack){
        // Every line goes in at the same index, so later inserts land above earlier ones. Walk the
        // builds backwards and put each number in after its list, so the first build ends up on top.
        for (int i = builds.size() - 1; i >= 0; i--) {
            Enchantips.generate_tooltips(lines, builds.get(i), stack);
            if (builds.size() == 1) return;
            lines.add(Enchantips.enchantment_line_idx(stack),
                Component.literal((i + 1) + "/" + builds.size()).withColor(0xAAAAAA));
        }
    }
}
