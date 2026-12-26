package net.nosam08.enchantmaxxing.info;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.info.viewers.RecipeViewers;
import net.nosam08.enchantmaxxing.mixins.HandledScreenAccessor;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;

/**
 * The info key: opens the page of the enchantment being pointed at, a list to pick from if the item
 * has several, or else the list of all of them.
 */
public final class EnchantmentViewer {
    private EnchantmentViewer() {}

    public static void register() {
        KeyMapping key = FttControls.viewer();
        ScreenEvents.BEFORE_INIT.register((client, opened, width, height) ->
            ScreenKeyboardEvents.afterKeyPress(opened).register((screen, event) -> {
                if (key.matches(event)) onKey(client, screen);
            }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) openHeld(client, null);
        });
    }

    private static void onKey(Minecraft client, Screen screen) {
        if (client.getConnection() == null || screen.isInputCaptured()) return;

        if (screen instanceof EnchantmaxMenu menu) {
            if (menu.is_naming()) return;
            var hovered = menu.hovered_enchantment();
            client.gui.setScreen(hovered != null ? new EnchantmentInfoMenu(hovered, menu) : new EnchantmentCatalogMenu(menu));
        } else if (screen instanceof BaseUIScreen<?>) {
            if (!(screen instanceof ViewerScreen)) openHeld(client, screen);
        } else if (RecipeViewers.typing()) {
            return;
        } else if (screen instanceof AbstractContainerScreen<?> container) {
            // A container is closed by opening another screen, so there is no going back to it.
            var item = pointedAt(container);
            if (item.isEmpty()) openHeld(client, null);
            else open(client, item, Enchantips.effective_enchantments(item), null);
        } else {
            // Any other screen, such as a sign, only reacts if it is a recipe viewer's.
            var item = RecipeViewers.hovered(screen);
            if (!item.isEmpty()) open(client, item, Enchantips.effective_enchantments(item), screen);
        }
    }

    /** The item on the cursor, in the hovered slot or in a recipe viewer's panel, whichever comes first. */
    private static ItemStack pointedAt(AbstractContainerScreen<?> screen) {
        var carried = screen.getMenu().getCarried();
        if (!carried.isEmpty()) return carried;
        var slot = ((HandledScreenAccessor) screen).enchantify$getHoveredSlot();
        return slot != null && slot.slot() != null ? slot.slot().getItem() : RecipeViewers.hovered(screen);
    }

    /** Held gear does not count, or having a tool in hand would hide the list of every enchantment. */
    private static void openHeld(Minecraft client, @Nullable Screen parent) {
        if (client.player == null) return;
        var item = client.player.getMainHandItem();
        open(client, item, item.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY), parent);
    }

    private static void open(Minecraft client, ItemStack item, ItemEnchantments enchantments, @Nullable Screen parent) {
        client.gui.setScreen(switch (enchantments.size()) {
            case 0 -> new EnchantmentCatalogMenu(parent);
            case 1 -> new EnchantmentInfoMenu(enchantments.keySet().iterator().next(), parent);
            default -> new EnchantmentPickerMenu(item.getHoverName(), enchantments, parent);
        });
    }
}
