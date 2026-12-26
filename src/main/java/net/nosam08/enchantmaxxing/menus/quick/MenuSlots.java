package net.nosam08.enchantmaxxing.menus.quick;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.menus.api.FttMenus;
import net.nosam08.enchantmaxxing.menus.api.MenuActionContext;
import net.nosam08.enchantmaxxing.menus.api.MenuButton;
import net.nosam08.enchantmaxxing.menus.api.MenuSlot;

/**
 * Builds the extra buttons for one of FTT's own menus: buttons mods added with
 * {@link FttMenus#addButton}, then a button for each menu file that {@code "pin_to"}s it.
 */
public final class MenuSlots {
    private MenuSlots() {}

    public static List<MenuButtonComponent> buttons(MenuSlot slot, MenuActionContext context) {
        List<MenuButtonComponent> out = new ArrayList<>();
        for (MenuButton button : FttMenus.buttons(slot)) {
            try {
                if (!button.visible().test(context)) continue;
            } catch (RuntimeException e) {
                EnchantifyClient.LOGGER.error("A mod's FTT menu button failed to decide if it shows", e);
                continue;
            }
            MenuButtonComponent component = new MenuButtonComponent(button.label(), safe(button), context)
                .icon(button.icon())
                .iconOnly(button.iconOnly());
            component.describe(button.tooltip(), null);
            out.add(component);
        }

        // The hub already lists every menu, so pinning one there changes nothing.
        if (slot == MenuSlot.HUB) return out;
        QuickMenus.refreshIfStale();
        for (QuickMenuDef menu : QuickMenus.pinnedTo(slot.id())) {
            Component title = QuickMenuScreen.text(menu.title());
            MenuButtonComponent component = new MenuButtonComponent(title,
                ctx -> ctx.open(new QuickMenuScreen(menu, ctx.item(), ctx.screen())), context)
                .iconId(menu.icon());
            out.add(component);
        }
        return out;
    }

    /** Wraps a mod's action so a crash in it is logged instead of closing the game. */
    private static net.nosam08.enchantmaxxing.menus.api.MenuAction safe(MenuButton button) {
        return ctx -> {
            try {
                button.action().run(ctx);
            } catch (RuntimeException e) {
                EnchantifyClient.LOGGER.error("An FTT menu button added by a mod failed", e);
                ctx.notify(Component.translatable("ftt.menus.button_failed"));
            }
        };
    }
}
