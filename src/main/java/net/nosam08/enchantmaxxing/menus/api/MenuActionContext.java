package net.nosam08.enchantmaxxing.menus.api;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Where a button was pressed.
 *
 * @param client the game
 * @param item   the item the menu is about: the one hovered or held when the menu opened, or empty
 * @param screen the screen the button is on, so an action can come back to it
 */
public record MenuActionContext(Minecraft client, ItemStack item, @Nullable Screen screen) {

    /** Closes whatever menu is open. */
    public void close() {
        this.client.gui.setScreen(null);
    }

    /** Opens another screen. */
    public void open(Screen next) {
        this.client.gui.setScreen(next);
    }

    /** Shows a short message above the hotbar, the way FTT's own keys do. */
    public void notify(Component message) {
        this.client.gui.hud.setOverlayMessage(message, false);
    }
}
