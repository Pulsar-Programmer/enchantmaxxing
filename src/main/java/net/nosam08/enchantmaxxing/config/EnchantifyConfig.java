package net.nosam08.enchantmaxxing.config;

import main.walksy.lib.api.config.value.WLColor;

public class EnchantifyConfig {
    /**The color of enchantments that appear under the item. */
    public WLColor hoverColor = new WLColor(0xFFA500);
    
    /** Skips the `X` button press required to start maxing out an item. */
    //automatically applies the default profile of the item
    public boolean defaultX = false;

    /** Determines whether to enchantmax enchantments that are already applied. */
    public boolean is_static = false;

    /**
     * Forces every enchantment to be treated as combinable, ignoring exclusive sets entirely.
     * Escape hatch for compatibility mods that unlock combining (e.g. stacking all protections)
     * by overriding the anvil's combine logic *without* going through
     * {@link net.minecraft.world.item.enchantment.Enchantment#areCompatible} — those can't be auto-detected,
     * so this lets the user opt in manually. Applied live the next time a menu is opened.
     */
    public boolean force_combinable = false;

    /**
     * In the Enchantmax menu, a click selects an enchantment at its highest level and a second click
     * deselects it, with no level buttons. Turn off to show the row of level buttons instead.
     */
    public boolean toggle_max_level = true;





    /** Determines whether to use the Autofuse menu or not. */
    public boolean do_afterfuse = false; //should be turned on in later versions of the Autofuse Update

    /** Determines whether to use the Anvil sound when clicking apply to your item. */
    public boolean anvil_apply_sound = false;

    /** Determines whether to implement the fancy menu or the regular one. */
    public boolean do_fancy_menu = false; //TODO

    /** Determines the order of the curses in the menu. */
    public CurseOrderOptions curse_order = CurseOrderOptions.BOTTOM;

    /** Shows a tooltip when hovering an enchantment button in the menu. Turn off to hide them all. */
    public boolean enchant_tooltips = true;

    /** Shows the enchantment's name in its tooltip. Always shown while {@link #icon_buttons} is on. */
    public boolean tooltip_name = false;

    /** Shows the enchantment's description (the {@code enchantment.<ns>.<path>.desc} lang key) in its tooltip. */
    public boolean tooltip_description = true;

    /** Shows the enchantment's max level in its tooltip. */
    public boolean tooltip_max_level = false;

    /** Shows the enchantment's 16x16 sprite in its tooltip. */
    public boolean tooltip_icon = true;

    /** Draws each enchantment button as the enchantment's sprite instead of its name; the name moves to the tooltip. */
    public boolean icon_buttons = false;



    // /** Determines whether to do anvil prioritization notes. */
    // public boolean do_anvil_notes = false;

    // /** The color of anvil prioritization notes. */
    // public Integer next_fuse_color = 0x00A8FF;
}