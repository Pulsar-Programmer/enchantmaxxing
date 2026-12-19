package net.nosam08.enchantmaxxing.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkin;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;
import net.nosam08.enchantmaxxing.menus.skin.SkinPainter;

/**
 * Background painted behind a container's children. The panel looks are drawn with plain fills, so
 * no textures ship with the mod; they're modelled on owo-ui's panel textures, not copied from them.
 *
 * <p>The colors come from the player's menu skin ({@link MenuSkins#current()}), read each frame, so
 * switching skins restyles every open menu at once. The classic skin draws exactly the old colors.
 */
@FunctionalInterface
public interface Surface {

    void draw(GuiGraphicsExtractor context, UIComponent component);

    /** Nothing. */
    Surface BLANK = (context, component) -> {};

    /** The dark see-through wash vanilla puts behind in-game menus. */
    Surface VANILLA_TRANSLUCENT = (context, component) -> {
        MenuSkin skin = MenuSkins.current();
        context.fillGradient(
            component.x(), component.y(), component.x() + component.width(), component.y() + component.height(),
            skin.backdropTop(), skin.backdropBottom()
        );
    };

    /** Light, vanilla-inventory style panel. */
    Surface PANEL = (context, component) -> Panels.panel(context, component.x(), component.y(), component.width(), component.height(), false);

    /** Dark gray panel with a black rim and a soft bevel. */
    Surface DARK_PANEL = (context, component) -> Panels.panel(context, component.x(), component.y(), component.width(), component.height(), true);

    /** Recessed well, like an inventory slot. */
    Surface PANEL_INSET = (context, component) -> Panels.inset(context, component.x(), component.y(), component.width(), component.height());

    /** A one-pixel border of the given ARGB color (or the skin's replacement for it). */
    static Surface outline(int color) {
        return (context, component) -> Panels.outline(context, component.x(), component.y(), component.width(), component.height(), color);
    }

    /** Draws this surface, then {@code other} on top. */
    default Surface and(Surface other) {
        return (context, component) -> {
            this.draw(context, component);
            other.draw(context, component);
        };
    }

    /** Drawing helpers for the panel surfaces. */
    final class Panels {
        private Panels() {}

        static void outline(GuiGraphicsExtractor context, int x, int y, int w, int h, int color) {
            SkinPainter.outline(context, x, y, w, h, MenuSkins.current().recolor(color));
        }

        static void panel(GuiGraphicsExtractor context, int x, int y, int w, int h, boolean dark) {
            MenuSkin skin = MenuSkins.current();
            SkinPainter.panel(context, x, y, w, h, dark ? skin.panel() : skin.lightPanel());
        }

        static void inset(GuiGraphicsExtractor context, int x, int y, int w, int h) {
            SkinPainter.inset(context, x, y, w, h, MenuSkins.current().inset());
        }
    }
}
