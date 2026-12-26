package net.nosam08.enchantmaxxing.emm.diamond;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Shapes and colors of the Diamond menu. The diamond is a square on its corner, so all four sides are equal.
 * Its sprites are white and tinted here; they live in {@code textures/gui/sprites/diamond/}.
 */
final class DiamondArt {

    /** Corner to corner, both ways. */
    static final int SIZE = 36;
    static final int HALF = SIZE / 2;
    static final int RIBBON_HEIGHT = 20;
    /** How deep the notch cuts into a ribbon's end. */
    static final int TAIL = RIBBON_HEIGHT / 2;

    private static final Identifier PLATE = Identifier.fromNamespaceAndPath("enchantmaxxing", "diamond/plate");
    private static final Identifier EDGE = Identifier.fromNamespaceAndPath("enchantmaxxing", "diamond/edge");

    /** An eye of ender clicking into its portal frame (eyeplace1-3). */
    static final SoundEvent APPLY_SOUND = SoundEvents.END_PORTAL_FRAME_FILL;

    private DiamondArt() {}

    /** The colors of a diamond's inside and edge, and of the ribbon behind it. */
    enum Look {
        IDLE(0xFF4A2F70, 0xFF8F63D9, 0xFF2B1C42),
        HOVER(0xFF62409A, 0xFFD2B4FF, 0xFF3A2659),
        PICKED(0xFF9150F0, 0xFFF3E4FF, 0xFF55309A),
        CURSE(0xFF6B2A33, 0xFFC24B52, 0xFF3A191F),
        CURSE_HOVER(0xFF8A3540, 0xFFFF9A90, 0xFF4D2229),
        CURSE_PICKED(0xFFC93A44, 0xFFFFD9D4, 0xFF7A262E);

        final int plate, edge, ribbon;

        Look(int plate, int edge, int ribbon) {
            this.plate = plate;
            this.edge = edge;
            this.ribbon = ribbon;
        }

        static Look of(boolean curse, boolean picked, boolean highlighted) {
            if (picked) return curse ? CURSE_PICKED : PICKED;
            if (highlighted) return curse ? CURSE_HOVER : HOVER;
            return curse ? CURSE : IDLE;
        }
    }

    static void plate(GuiGraphicsExtractor context, int x, int y, int color) {
        context.blitSprite(GuiPipeline.TEXTURED, PLATE, x, y, SIZE, SIZE, color);
    }

    static void edge(GuiGraphicsExtractor context, int x, int y, int color) {
        context.blitSprite(GuiPipeline.TEXTURED, EDGE, x, y, SIZE, SIZE, color);
    }

    /** Draws something rectangular cut to the diamond's shape. Two rows at a time: the edge covers the steps. */
    static void inside(GuiGraphicsExtractor context, int x, int y, Runnable draw) {
        for (int row = 0; row < SIZE; row += 2) {
            int inset = row < HALF ? HALF - 2 - row : row - HALF;
            context.enableScissor(x + inset, y + row, x + SIZE - inset, y + row + 2);
            draw.run();
            context.disableScissor();
        }
    }

    /** Whether a point, measured from the diamond's top left corner, is inside it. */
    static boolean contains(double x, double y) {
        return Math.abs(x - HALF) + Math.abs(y - HALF) <= HALF;
    }

    /** A ribbon's plain part, open at both ends. */
    static void band(GuiGraphicsExtractor context, int x, int y, int width, int fill, int edge) {
        if (width <= 0) return;
        context.fill(x, y, x + width, y + RIBBON_HEIGHT, fill);
        context.fill(x, y, x + width, y + 1, edge);
        context.fill(x, y + RIBBON_HEIGHT - 1, x + width, y + RIBBON_HEIGHT, edge);
    }

    /** A ribbon with a swallowtail on its right end. */
    static void ribbon(GuiGraphicsExtractor context, int x, int y, int width, int fill, int edge) {
        if (width < TAIL) return;
        band(context, x, y, width - TAIL, fill, edge);
        int left = x + width - TAIL;
        for (int row = 0; row < RIBBON_HEIGHT; row++) {
            int length = tail(row);
            boolean rim = row == 0 || row == RIBBON_HEIGHT - 1;
            context.fill(left, y + row, left + length, y + row + 1, rim ? edge : fill);
            if (!rim) context.fill(left + length - 1, y + row, left + length, y + row + 1, edge);
        }
    }

    /** How far a row of the swallowtail reaches: furthest at the top and bottom, one pixel in the middle. */
    static int tail(int row) {
        int half = RIBBON_HEIGHT / 2;
        return row < half ? half - row : row - half + 1;
    }
}
