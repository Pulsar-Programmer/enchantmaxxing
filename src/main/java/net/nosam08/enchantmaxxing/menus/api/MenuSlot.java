package net.nosam08.enchantmaxxing.menus.api;

import org.jetbrains.annotations.Nullable;

/** The places in FTT's own menus where other mods and menu files can add buttons. */
public enum MenuSlot {
    /** The bar at the bottom of the maxing menu (the X key), beside Back and Apply. The context item is the item being maxed. */
    MAXING_BAR("ftt:maxing_bar"),
    /** A row above the task list in the anvil order menu (the Y key). */
    ANVIL_ORDER("ftt:anvil_order"),
    /** The list of menus in the menu hub (the U key). */
    HUB("ftt:hub");

    private final String id;

    MenuSlot(String id) {
        this.id = id;
    }

    /** The id menu files use in {@code "pin_to"}. */
    public String id() {
        return this.id;
    }

    @Nullable
    public static MenuSlot byId(String id) {
        for (MenuSlot slot : values()) {
            if (slot.id.equals(id)) return slot;
        }
        return null;
    }
}
