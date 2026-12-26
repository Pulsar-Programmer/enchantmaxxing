package net.nosam08.enchantmaxxing.info.viewers;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;

/** The recipe viewers that are installed. FTT needs none of them. */
public final class RecipeViewers {

    private static final List<RecipeViewer> INSTALLED = new ArrayList<>();

    static {
        // Each class is only touched when its mod is there, since it needs that mod's classes to load.
        var loader = FabricLoader.getInstance();
        if (loader.isModLoaded("jei")) INSTALLED.add(new JeiViewer());
        if (loader.isModLoaded("roughlyenoughitems")) INSTALLED.add(new ReiViewer());
        if (loader.isModLoaded("emi")) INSTALLED.add(new EmiViewer());
    }

    private RecipeViewers() {}

    /** Whether the player is typing in a recipe viewer's search box. */
    public static boolean typing() {
        return ask(RecipeViewer::typing, false);
    }

    /** The item a recipe viewer shows under the mouse, or {@link ItemStack#EMPTY}. */
    public static ItemStack hovered(Screen screen) {
        return ask(viewer -> viewer.hovered(screen), ItemStack.EMPTY);
    }

    /** The first answer other than {@code none}. A viewer FTT can no longer talk to is dropped. */
    private static <T> T ask(Question<T> question, T none) {
        for (var viewer : List.copyOf(INSTALLED)) {
            try {
                var answer = question.ask(viewer);
                if (!answer.equals(none)) return answer;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                INSTALLED.remove(viewer);
                EnchantifyClient.LOGGER.warn("The Enchantment Viewer key can't read {} and will ignore it",
                    viewer.getClass().getSimpleName(), e);
            }
        }
        return none;
    }

    private interface Question<T> {
        T ask(RecipeViewer viewer) throws ReflectiveOperationException;
    }
}
