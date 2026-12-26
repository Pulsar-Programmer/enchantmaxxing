package net.nosam08.enchantmaxxing.info.viewers;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/** A mod that shows items beside the inventory or on recipe screens. */
interface RecipeViewer {

    /** Whether the player is typing in its search box. */
    boolean typing() throws ReflectiveOperationException;

    /** The item it shows under the mouse, or {@link ItemStack#EMPTY}. */
    ItemStack hovered(Screen screen) throws ReflectiveOperationException;
}
