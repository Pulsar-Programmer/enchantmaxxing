package net.nosam08.enchantmaxxing.menus.skin;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * Draws the pieces of a {@link MenuSkin}. The built-in surfaces, buttons and scrollbars go through
 * here, and so can screens from other mods that want to match the player's skin.
 */
public final class SkinPainter {
    private SkinPainter() {}

    private static final Map<String, Identifier> SPRITES = new HashMap<>();

    /** Turns a sprite id from a skin file into an identifier, falling back to vanilla's button if it's malformed. */
    public static Identifier sprite(String id) {
        return SPRITES.computeIfAbsent(id, key -> {
            Identifier parsed = Identifier.tryParse(key);
            return parsed != null ? parsed : Identifier.withDefaultNamespace("widget/button");
        });
    }

    /** A beveled panel, like vanilla's container backgrounds, in the panel's colors. */
    public static void panel(GuiGraphicsExtractor context, int x, int y, int w, int h, MenuSkin.Panel colors) {
        if (w < 4 || h < 4) {
            if (w > 0 && h > 0) context.fill(x, y, x + w, y + h, colors.fill());
            return;
        }
        // Rim with the corners nipped off, like vanilla's container backgrounds.
        context.fill(x + 1, y, x + w - 1, y + 1, colors.rim());
        context.fill(x + 1, y + h - 1, x + w - 1, y + h, colors.rim());
        context.fill(x, y + 1, x + 1, y + h - 1, colors.rim());
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, colors.rim());

        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, colors.fill());
        // Highlight along the top and left edges, shadow along the bottom and right.
        context.fill(x + 1, y + 1, x + w - 2, y + 2, colors.light());
        context.fill(x + 1, y + 2, x + 2, y + h - 2, colors.light());
        context.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, colors.shade());
        context.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, colors.shade());
    }

    /** A recessed well, like an inventory slot. */
    public static void inset(GuiGraphicsExtractor context, int x, int y, int w, int h, MenuSkin.Inset colors) {
        if (w <= 0 || h <= 0) return;
        context.fill(x, y, x + w, y + h, colors.fill());
        context.fill(x, y, x + w - 1, y + 1, colors.shadow());
        context.fill(x, y + 1, x + 1, y + h - 1, colors.shadow());
        context.fill(x + 1, y + h - 1, x + w, y + h, colors.light());
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, colors.light());
    }

    /** A one-pixel border. */
    public static void outline(GuiGraphicsExtractor context, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y + 1, x + 1, y + h - 1, color);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /**
     * A button's background in the current skin. Returns the color its text should be, so the caller
     * can draw the label however it lays it out.
     */
    public static int button(GuiGraphicsExtractor context, int x, int y, int w, int h, boolean active, boolean hovered) {
        MenuSkin.ButtonStyle style = MenuSkins.current().button();
        if (!style.flat()) {
            String sprite = !active ? style.disabledSprite() : hovered ? style.hoveredSprite() : style.sprite();
            context.blitSprite(GuiPipeline.TEXTURED, sprite(sprite), x, y, w, h);
        } else if (w > 0 && h > 0) {
            int fill = !active ? style.disabledFill() : hovered ? style.hoveredFill() : style.fill();
            int border = active && hovered ? style.hoveredBorder() : style.border();
            context.fill(x, y, x + w, y + h, fill);
            outline(context, x, y, w, h, border);
        }
        return !active ? style.disabledText() : hovered ? style.hoveredText() : style.textColor();
    }

    /** A scrollbar's track and handle in the current skin. */
    public static void scrollbar(GuiGraphicsExtractor context, int tx, int ty, int tw, int th,
                                 int hx, int hy, int hw, int hh) {
        MenuSkin.ScrollbarStyle style = MenuSkins.current().scrollbar();
        if (style.flat()) {
            context.fill(tx, ty, tx + tw, ty + th, style.track());
            context.fill(hx, hy, hx + hw, hy + hh, style.handle());
        } else {
            context.blitSprite(GuiPipeline.TEXTURED, sprite(style.trackSprite()), tx, ty, tw, th);
            context.blitSprite(GuiPipeline.TEXTURED, sprite(style.handleSprite()), hx, hy, hw, hh);
        }
    }
}
