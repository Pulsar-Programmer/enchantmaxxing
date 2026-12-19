package net.nosam08.enchantmaxxing.info.viewers;

import java.util.List;

/**
 * One recipe viewer (EMI, JEI or REI), asked only through reflection. Implementations never name
 * Minecraft or viewer classes directly, so FTT loads and runs the same whether or not they're installed.
 */
public interface RecipeViewerBridge {

    /** The viewer's name, for log messages. */
    String name();

    /**
     * What this viewer has under the mouse on {@code screen} (its side panel, bookmarks or recipe
     * pages), as candidate item stacks in the viewer's own order. Empty when the mouse is over none.
     * The caller keeps the first non-empty {@code ItemStack}.
     *
     * @throws Reflect.BridgeException when the viewer's API has changed and can't be called
     */
    List<Object> hoveredStacks(Object screen);
}
