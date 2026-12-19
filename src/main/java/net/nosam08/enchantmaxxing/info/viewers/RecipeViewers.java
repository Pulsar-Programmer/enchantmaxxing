package net.nosam08.enchantmaxxing.info.viewers;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;

/**
 * Asks whichever recipe viewers are installed (EMI, JEI, REI) what item is under the mouse, so the
 * Enchantment Viewer key works on books in their side panels too. A viewer that isn't installed is
 * never asked, and one whose API has changed is switched off after one warning in the log.
 */
public final class RecipeViewers {

    private static List<RecipeViewerBridge> bridges;
    private static final Set<String> broken = new HashSet<>();

    private RecipeViewers() {}

    private static List<RecipeViewerBridge> bridges() {
        if (bridges == null) {
            List<RecipeViewerBridge> found = new ArrayList<>();
            FabricLoader loader = FabricLoader.getInstance();
            if (loader.isModLoaded(EmiBridge.MOD_ID)) found.add(new EmiBridge());
            if (loader.isModLoaded(JeiBridge.MOD_ID)) found.add(new JeiBridge());
            if (loader.isModLoaded(ReiBridge.MOD_ID)) found.add(new ReiBridge());
            bridges = found;
        }
        return bridges;
    }

    /** Whether any recipe viewer FTT can read is installed. */
    public static boolean any() {
        return !bridges().isEmpty();
    }

    /** The item a recipe viewer has under the mouse on {@code screen}, or {@link ItemStack#EMPTY}. */
    public static ItemStack hoveredStack(Screen screen) {
        for (RecipeViewerBridge bridge : bridges()) {
            if (broken.contains(bridge.name())) {
                continue;
            }
            try {
                for (Object candidate : bridge.hoveredStacks(screen)) {
                    if (candidate instanceof ItemStack stack && !stack.isEmpty()) {
                        return stack;
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                broken.add(bridge.name());
                EnchantifyClient.LOGGER.warn("Couldn't read the hovered item from {}; the Enchantment Viewer key "
                    + "won't see its panels until the next restart. This FTT build may not match this {} version.",
                    bridge.name(), bridge.name(), e);
            }
        }
        return ItemStack.EMPTY;
    }
}
