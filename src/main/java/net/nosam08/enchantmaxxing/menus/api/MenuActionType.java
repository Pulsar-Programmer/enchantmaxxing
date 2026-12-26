package net.nosam08.enchantmaxxing.menus.api;

import com.google.gson.JsonObject;

import net.nosam08.enchantmaxxing.menus.quick.QuickMenuDef;

/**
 * Turns the {@code "action"} object of a button in a menu file into a {@link MenuAction}. Register
 * one with {@link FttMenus#registerAction} and menu files can use it as {@code "type": "<your id>"}.
 *
 * <p>Read your settings from {@code params} (the action object without its {@code "type"}) once,
 * here, and throw {@link IllegalArgumentException} with a short, plain message if they're wrong:
 * FTT greys the button out and shows that message in its tooltip.
 *
 * <p>{@code source} says who wrote the menu. Menus from resource packs can come from a server, so
 * anything that acts for the player (sending chat, spending items) should refuse other sources
 * than {@link QuickMenuDef.Source#PLAYER}, the way the built-in {@code command} action does.
 */
@FunctionalInterface
public interface MenuActionType {
    MenuAction create(JsonObject params, QuickMenuDef.Source source);
}
