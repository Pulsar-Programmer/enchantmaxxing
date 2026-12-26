package net.nosam08.enchantmaxxing.aom.graph;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.nosam08.enchantmaxxing.ui.Surface;

/**
 * Colors and pixel-art drawing helpers for the graph menu, taken from vanilla's own GUI: the light
 * gray container panel, recessed slots with a dark top-left and white bottom-right edge, the
 * container title gray, and the anvil screen's green and red level costs.
 */
final class GraphStyle {
    private GraphStyle() {}

    /** Vanilla container title text. */
    static final int TITLE = 0xFF404040;
    /** The anvil screen's level cost, and its "Too Expensive!" red. */
    static final int ANVIL_GREEN = 0xFF80FF20;
    static final int RED = 0xFFFF6060;
    static final int GOLD = 0xFFFFD84A;
    static final int STEP = 0xFFFFFF55;
    static final int WP = 0xFF55FFFF;
    static final int MUTED = 0xFFA0A0A0;
    static final int TEXT = 0xFFFFFFFF;

    static final int TARGET_LINE = 0xFFD8D8D8;
    static final int SACRIFICE_LINE = 0xFFB07CFF;
    static final int LINE_SHADOW = 0xFF0C0C0C;
    static final int RESULT_FRAME = 0xFF80FF20;
    static final int OBJECT_FRAME = 0xFF55FFFF;

    static final int WELL_FILL = 0xFF262626;
    static final int BAND = 0x0EFFFFFF;
    static final int ROW_ALT = 0x12FFFFFF;
    static final int SLOT_HOVER = 0x80FFFFFF;

    /** Translated text from {@code gui.enchantify.graph.<key>} in the lang files. */
    static MutableComponent tr(String key, Object... args) {
        return Component.translatable("gui.enchantify.graph." + key, args);
    }

    /** Drops the alpha byte, for text component colors. */
    static int rgb(int argb) {
        return argb & 0xFFFFFF;
    }

    /** A dark recessed area set into the light panel: dark top-left edge, white bottom-right edge. */
    static void well(GuiGraphicsExtractor context, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        context.fill(x, y, x + w, y + h, WELL_FILL);
        context.fill(x, y, x + w - 1, y + 1, 0xFF373737);
        context.fill(x, y + 1, x + 1, y + h - 1, 0xFF373737);
        context.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, 0xFFFFFFFF);
    }

    /** {@link #well} as a container surface. */
    static final Surface WELL = (context, c) -> well(context, c.x(), c.y(), c.width(), c.height());

    /** A small dark chip for one figure in the header. */
    static final Surface CHIP = (context, c) -> {
        int x = c.x(), y = c.y(), w = c.width(), h = c.height();
        context.fill(x, y, x + w, y + h, 0xFF000000);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF3A3A3A);
        context.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF555555);
    };

    /**
     * A vanilla inventory slot of the given size: gray face, dark top-left edge, white bottom-right
     * edge. A non-zero {@code frame} color draws a one-pixel ring just outside it.
     */
    static void slot(GuiGraphicsExtractor context, int x, int y, int size, int frame) {
        if (frame != 0) {
            context.fill(x - 1, y - 1, x + size + 1, y, frame);
            context.fill(x - 1, y + size, x + size + 1, y + size + 1, frame);
            context.fill(x - 1, y, x, y + size, frame);
            context.fill(x + size, y, x + size + 1, y + size, frame);
        }
        context.fill(x, y, x + size, y + size, 0xFF8B8B8B);
        context.fill(x, y, x + size - 1, y + 1, 0xFF373737);
        context.fill(x, y + 1, x + 1, y + size - 1, 0xFF373737);
        context.fill(x + 1, y + size - 1, x + size, y + size, 0xFFFFFFFF);
        context.fill(x + size - 1, y + 1, x + size, y + size - 1, 0xFFFFFFFF);
    }
}
