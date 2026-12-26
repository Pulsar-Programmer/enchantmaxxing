package net.nosam08.enchantmaxxing.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Background painted behind a container's children. The panel looks are drawn with plain fills, so
 * no textures ship with the mod; they're modelled on owo-ui's panel textures, not copied from them.
 */
@FunctionalInterface
public interface Surface {

    void draw(GuiGraphicsExtractor context, UIComponent component);

    /** Nothing. */
    Surface BLANK = (context, component) -> {};

    /** The dark see-through wash vanilla puts behind in-game menus. */
    Surface VANILLA_TRANSLUCENT = (context, component) -> context.fillGradient(
        component.x(), component.y(), component.x() + component.width(), component.y() + component.height(),
        0xC0101010, 0xD0101010
    );

    /** Light, vanilla-inventory style panel. */
    Surface PANEL = (context, component) -> Panels.panel(context, component.x(), component.y(), component.width(), component.height(), false);

    /** Dark gray panel with a black rim and a soft bevel. */
    Surface DARK_PANEL = (context, component) -> Panels.panel(context, component.x(), component.y(), component.width(), component.height(), true);

    /** Fill of a grayed-out well. */
    int GRAY = 0xFF434343;

    /** Recessed well, like an inventory slot. */
    Surface PANEL_INSET = (context, component) -> Panels.inset(context, component.x(), component.y(), component.width(), component.height(), 0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF);

    /** The same well, grayed out. */
    Surface PANEL_INSET_GRAY = (context, component) -> Panels.inset(context, component.x(), component.y(), component.width(), component.height(), GRAY, 0xFF2A2A2A, 0xFF585858);

    /** A one-pixel border of the given ARGB color. */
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
            if (w <= 0 || h <= 0) return;
            context.fill(x, y, x + w, y + 1, color);
            context.fill(x, y + h - 1, x + w, y + h, color);
            context.fill(x, y + 1, x + 1, y + h - 1, color);
            context.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
        }

        static void panel(GuiGraphicsExtractor context, int x, int y, int w, int h, boolean dark) {
            if (w < 4 || h < 4) {
                if (w > 0 && h > 0) context.fill(x, y, x + w, y + h, dark ? 0xFF2E2E2E : 0xFFC6C6C6);
                return;
            }
            int rim = 0xFF000000;
            int fill = dark ? 0xFF2E2E2E : 0xFFC6C6C6;
            int light = dark ? 0xFF4A4A4A : 0xFFFFFFFF;
            int shade = dark ? 0xFF1A1A1A : 0xFF555555;

            // Black rim with the corners nipped off, like vanilla's container backgrounds.
            context.fill(x + 1, y, x + w - 1, y + 1, rim);
            context.fill(x + 1, y + h - 1, x + w - 1, y + h, rim);
            context.fill(x, y + 1, x + 1, y + h - 1, rim);
            context.fill(x + w - 1, y + 1, x + w, y + h - 1, rim);

            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
            // Highlight along the top and left edges, shadow along the bottom and right.
            context.fill(x + 1, y + 1, x + w - 2, y + 2, light);
            context.fill(x + 1, y + 2, x + 2, y + h - 2, light);
            context.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, shade);
            context.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, shade);
        }

        static void inset(GuiGraphicsExtractor context, int x, int y, int w, int h, int fill, int shade, int light) {
            if (w <= 0 || h <= 0) return;
            context.fill(x, y, x + w, y + h, fill);
            context.fill(x, y, x + w - 1, y + 1, shade);
            context.fill(x, y + 1, x + 1, y + h - 1, shade);
            context.fill(x + 1, y + h - 1, x + w, y + h, light);
            context.fill(x + w - 1, y + 1, x + w, y + h - 1, light);
        }
    }
}
