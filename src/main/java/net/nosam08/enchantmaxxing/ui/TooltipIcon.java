package net.nosam08.enchantmaxxing.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A 16x16 picture drawn at the left of a component's tooltip, next to its text lines. When a hovered
 * component has one, {@link BaseUIScreen} draws the tooltip panel itself instead of handing the text to
 * vanilla, since vanilla text tooltips can't hold a picture.
 */
@FunctionalInterface
public interface TooltipIcon {

    /** Side length of the icon in GUI pixels. */
    int SIZE = 16;

    /** Draws the icon with its top-left corner at (x, y). */
    void draw(GuiGraphicsExtractor context, int x, int y);
}
