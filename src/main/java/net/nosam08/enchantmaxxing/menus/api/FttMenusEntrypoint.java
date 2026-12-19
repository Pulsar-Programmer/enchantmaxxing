package net.nosam08.enchantmaxxing.menus.api;

/**
 * Lets another mod add to FTT's menus without loading FTT's classes when FTT isn't installed.
 * List the class under {@code "ftt-menus"} in your {@code fabric.mod.json}:
 *
 * <pre>{@code
 * "entrypoints": {
 *   "ftt-menus": ["com.example.mymod.MyFttMenus"]
 * }
 * }</pre>
 *
 * FTT calls {@link #registerMenus()} once while the game starts, on the client. Call
 * {@link FttMenus}'s register methods from there. Full guide: {@code docs/custom-menus.md}.
 */
public interface FttMenusEntrypoint {
    void registerMenus();
}
