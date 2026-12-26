package net.nosam08.enchantmaxxing.info;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;

/** The info key: opens the page of the enchantment being pointed at, or else the list of all of them. */
public final class EnchantmentViewer {
    private EnchantmentViewer() {}

    public static void register() {
        KeyMapping key = FttControls.viewer();
        ScreenEvents.BEFORE_INIT.register((client, opened, width, height) ->
            ScreenKeyboardEvents.afterKeyPress(opened).register((screen, event) -> {
                if (key.matches(event) && listens(screen)) open(client);
            }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) open(client);
        });
    }

    /** Inventories and FTT's own menus, unless the player is typing or already in the viewer. */
    private static boolean listens(Screen screen) {
        if (screen instanceof AbstractContainerScreen<?> container) return !container.isInputCaptured();
        if (screen instanceof EnchantmaxMenu menu) return !menu.is_naming();
        return screen instanceof BaseUIScreen<?> && !(screen instanceof ViewerScreen);
    }

    private static void open(Minecraft client) {
        if (client.getConnection() == null) return;
        var current = client.gui.screen();
        // A container is closed by opening another screen, so there is no going back to it.
        var parent = current instanceof AbstractContainerScreen<?> ? null : current;

        if (current instanceof EnchantmaxMenu menu) {
            var hovered = menu.hovered_enchantment();
            if (hovered != null) {
                client.gui.setScreen(new EnchantmentInfoMenu(hovered, parent));
                return;
            }
        } else {
            var book = EnchantifyClient.detect_hovered_item(client).get(DataComponents.STORED_ENCHANTMENTS);
            if (book != null && book.keySet().size() == 1) {
                client.gui.setScreen(new EnchantmentInfoMenu(book.keySet().iterator().next(), parent));
                return;
            }
        }
        client.gui.setScreen(new EnchantmentCatalogMenu(parent));
    }
}
