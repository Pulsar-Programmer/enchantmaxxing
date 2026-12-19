package net.nosam08.enchantmaxxing.menus.api;

import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A button another mod adds to one of FTT's menus with {@link FttMenus#addButton}.
 *
 * <pre>{@code
 * FttMenus.addButton(MenuSlot.MAXING_BAR, MenuButton.of(Component.literal("Share"), ctx -> share(ctx.item()))
 *     .icon(new ItemStack(Items.PAPER))
 *     .tooltip(Component.literal("Copy this build to chat"))
 *     .visibleWhen(ctx -> !ctx.item().isEmpty()));
 * }</pre>
 *
 * @param label    the button's text, or its tooltip when {@code iconOnly}
 * @param icon     drawn on the left of the button, or {@link ItemStack#EMPTY} for none
 * @param iconOnly a small square button with just the icon
 * @param tooltip  hover text, or null
 * @param visible  whether to show the button for this menu and item
 * @param action   what it does
 */
public record MenuButton(
    Component label,
    ItemStack icon,
    boolean iconOnly,
    @Nullable Component tooltip,
    Predicate<MenuActionContext> visible,
    MenuAction action
) {
    public static MenuButton of(Component label, MenuAction action) {
        return new MenuButton(label, ItemStack.EMPTY, false, null, ctx -> true, action);
    }

    public MenuButton icon(ItemStack icon) {
        return new MenuButton(label, icon, iconOnly, tooltip, visible, action);
    }

    /** Shows just the icon in a small square button; the label moves into the tooltip. */
    public MenuButton iconOnly(ItemStack icon) {
        return new MenuButton(label, icon, true, tooltip, visible, action);
    }

    public MenuButton tooltip(Component tooltip) {
        return new MenuButton(label, icon, iconOnly, tooltip, visible, action);
    }

    public MenuButton visibleWhen(Predicate<MenuActionContext> visible) {
        return new MenuButton(label, icon, iconOnly, tooltip, visible, action);
    }
}
