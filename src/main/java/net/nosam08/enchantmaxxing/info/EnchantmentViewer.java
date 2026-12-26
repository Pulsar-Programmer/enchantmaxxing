package net.nosam08.enchantmaxxing.info;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.EnchantmentChooser;
import net.nosam08.enchantmaxxing.info.viewers.RecipeViewers;
import net.nosam08.enchantmaxxing.mixins.HandledScreenAccessor;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;

/**
 * The info key: opens the page of the enchantment being pointed at, a list to pick from if the item
 * has several, or else the list of all of them. With nothing pointed at, the held item counts.
 */
public final class EnchantmentViewer {
    /** Runs before other mods' key handling, as a recipe viewer's focused search box takes every key. */
    private static final Identifier FIRST = Identifier.fromNamespaceAndPath(EnchantifyClient.MOD_ID, "first");

    private EnchantmentViewer() {}

    public static void register() {
        KeyMapping key = FttControls.viewer();
        ScreenEvents.BEFORE_INIT.register((client, opened, width, height) -> {
            var focus = new SearchFocus();
            ScreenEvents.afterTick(opened).register(screen -> focus.tick(typing(screen)));

            var allow = ScreenKeyboardEvents.allowKeyPress(opened);
            allow.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
            allow.register(FIRST, (screen, event) -> {
                double x = client.mouseHandler.getScaledXPos(client.getWindow());
                double y = client.mouseHandler.getScaledYPos(client.getWindow());
                if (key.matches(event) && typing(screen) && focus.pointing(x, y)
                    && openFromSearch(client, screen)) return false;
                focus.typed(x, y);
                return true;
            });
            ScreenKeyboardEvents.afterKeyPress(opened).register((screen, event) -> {
                if (key.matches(event) && !typing(screen)) onKey(client, screen);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) openHeld(client, null);
        });
    }

    private static boolean typing(Screen screen) {
        if (screen instanceof EnchantmaxMenu menu && menu.is_naming()) return true;
        if (screen instanceof BaseUIScreen<?> menu && menu.isTyping()) return true;
        return screen.isInputCaptured() || !(screen instanceof BaseUIScreen<?>) && RecipeViewers.typing();
    }

    /** Opens for the enchanted item being pointed at, if any, though a search box has focus. */
    private static boolean openFromSearch(Minecraft client, Screen screen) {
        // An anvil's box is for a name, which is typed with the mouse still on the item.
        if (client.getConnection() == null || screen instanceof BaseUIScreen<?> || screen instanceof AnvilScreen) return false;
        var item = pointedAt(screen);
        if (Enchantips.effective_enchantments(item).isEmpty()) return false;
        open(client, item, screen);
        return true;
    }

    private static void onKey(Minecraft client, Screen screen) {
        if (client.getConnection() == null) return;

        if (screen instanceof EnchantmentChooser menu && menu.hovered_enchantment() != null) {
            client.gui.setScreen(new EnchantmentInfoMenu(menu.hovered_enchantment(), screen));
        } else if (screen instanceof EnchantmentChooser || screen instanceof ViewerScreen) {
            if (!(screen instanceof EnchantmentCatalogMenu)) client.gui.setScreen(new EnchantmentCatalogMenu(screen));
        } else if (screen instanceof BaseUIScreen<?>) {
            openHeld(client, screen);
        } else {
            var item = pointedAt(screen);
            if (!item.isEmpty()) open(client, item, screen);
            // Any other screen, such as a sign, only reacts if it is a recipe viewer's.
            else if (screen instanceof AbstractContainerScreen<?>) openHeld(client, screen);
        }
    }

    /** The item on the cursor, in the hovered slot or in a recipe viewer's panel, whichever comes first. */
    private static ItemStack pointedAt(Screen screen) {
        if (screen instanceof AbstractContainerScreen<?> container) {
            var carried = container.getMenu().getCarried();
            if (!carried.isEmpty()) return carried;
            var slot = ((HandledScreenAccessor) container).enchantify$getHoveredSlot();
            if (slot != null && slot.slot() != null) return slot.slot().getItem();
        }
        return RecipeViewers.hovered(screen);
    }

    private static void openHeld(Minecraft client, @Nullable Screen parent) {
        if (client.player != null) open(client, client.player.getMainHandItem(), parent);
    }

    private static void open(Minecraft client, ItemStack item, @Nullable Screen parent) {
        var enchantments = Enchantips.effective_enchantments(item);
        client.gui.setScreen(switch (enchantments.size()) {
            case 0 -> new EnchantmentCatalogMenu(parent);
            case 1 -> new EnchantmentInfoMenu(enchantments.keySet().iterator().next(), parent);
            default -> new EnchantmentPickerMenu(item.getHoverName(), enchantments, parent);
        });
    }
}
