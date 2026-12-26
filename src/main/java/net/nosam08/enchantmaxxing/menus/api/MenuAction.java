package net.nosam08.enchantmaxxing.menus.api;

/** What a menu button does when it's pressed. */
@FunctionalInterface
public interface MenuAction {
    void run(MenuActionContext context);
}
