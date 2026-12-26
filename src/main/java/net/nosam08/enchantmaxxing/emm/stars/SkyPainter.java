package net.nosam08.enchantmaxxing.emm.stars;

import java.util.Random;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws the star chart's shapes out of plain fills, so no textures ship with the mod. */
final class SkyPainter {
    private SkyPainter() {}

    private static final int DUST = 150;
    /** Distance from the centre (share of the half diagonal), angle, twinkle offset and brightness of each background star. */
    private static final float[] DUST_DATA = new float[DUST * 4];

    static {
        Random random = new Random(26);
        for (int i = 0; i < DUST; i++) {
            DUST_DATA[i * 4] = (float) Math.sqrt(random.nextFloat());
            DUST_DATA[i * 4 + 1] = random.nextFloat() * 6.2832f;
            DUST_DATA[i * 4 + 2] = random.nextFloat() * 6.2832f;
            DUST_DATA[i * 4 + 3] = 0.25f + 0.55f * random.nextFloat();
        }
    }

    /** The color with its alpha multiplied by {@code share}. */
    static int fade(int argb, double share) {
        int alpha = (int) Math.round((argb >>> 24) * Math.max(0, Math.min(1, share)));
        return alpha << 24 | argb & 0xFFFFFF;
    }

    /** A night sky that turns slowly around (cx, cy). */
    static void sky(GuiGraphicsExtractor context, int width, int height, int cx, int cy, double seconds) {
        context.fillGradient(0, 0, width, height, 0xE80A0A1E, 0xE81D0F33);
        double reach = Math.hypot(width, height) / 2;
        for (int i = 0; i < DUST; i++) {
            double angle = DUST_DATA[i * 4 + 1] + seconds * 0.008;
            double distance = DUST_DATA[i * 4] * reach;
            int x = (int) Math.round(cx + Math.cos(angle) * distance);
            int y = (int) Math.round(cy + Math.sin(angle) * distance);
            if (x < 0 || y < 0 || x >= width || y >= height) continue;
            double twinkle = DUST_DATA[i * 4 + 3] * (0.7 + 0.3 * Math.sin(seconds * 1.7 + DUST_DATA[i * 4 + 2]));
            context.fill(x, y, x + 1, y + 1, fade(i % 5 == 0 ? 0xFFC9B6FF : 0xFFFFFFFF, twinkle));
        }
    }

    static void line(GuiGraphicsExtractor context, double x0, double y0, double x1, double y1, int thickness, int color) {
        double length = Math.hypot(x1 - x0, y1 - y0);
        if (length < 0.5 || color >>> 24 == 0) return;
        var pose = context.pose();
        pose.pushMatrix();
        pose.translate((float) x0, (float) y0);
        pose.rotate((float) Math.atan2(y1 - y0, x1 - x0));
        pose.translate(0, -thickness / 2f);
        context.fill(0, 0, (int) Math.round(length), thickness, color);
        pose.popMatrix();
    }

    /** Part of a circle, drawn as short straight pieces. */
    static void arc(GuiGraphicsExtractor context, double cx, double cy, double radius, double from, double to, int color) {
        int pieces = Math.max(1, (int) Math.ceil(Math.abs(to - from) * radius / 6));
        for (int i = 0; i < pieces; i++) {
            double a = from + (to - from) * i / pieces, b = from + (to - from) * (i + 1) / pieces;
            line(context, cx + Math.cos(a) * radius, cy + Math.sin(a) * radius,
                cx + Math.cos(b) * radius, cy + Math.sin(b) * radius, 1, color);
        }
    }

    static void disc(GuiGraphicsExtractor context, int cx, int cy, int radius, int color) {
        if (color >>> 24 == 0) return;
        for (int dy = -radius; dy < radius; dy++) {
            int half = (int) Math.round(Math.sqrt(radius * radius - (dy + 0.5) * (dy + 0.5)));
            context.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
        }
    }

    /** A small diamond: the mark for one level on a ray. */
    static void dot(GuiGraphicsExtractor context, double px, double py, int color) {
        int x = (int) Math.round(px), y = (int) Math.round(py);
        context.fill(x - 1, y, x + 2, y + 1, color);
        context.fill(x, y - 1, x + 1, y, color);
        context.fill(x, y + 1, x + 1, y + 2, color);
    }

    /** A four-pointed star with a soft glow. */
    static void star(GuiGraphicsExtractor context, double px, double py, int arm, int color, double glow) {
        int x = (int) Math.round(px), y = (int) Math.round(py);
        if (glow > 0) {
            disc(context, x, y, arm + 3, fade(color, 0.10 * glow));
            disc(context, x, y, arm, fade(color, 0.18 * glow));
        }
        for (int i = 1; i <= arm; i++) {
            int c = fade(color, 1 - (i - 1) / (double) arm * 0.75);
            context.fill(x + i, y, x + i + 1, y + 1, c);
            context.fill(x - i, y, x - i + 1, y + 1, c);
            context.fill(x, y + i, x + 1, y + i + 1, c);
            context.fill(x, y - i, x + 1, y - i + 1, c);
        }
        int body = Math.max(1, arm / 3);
        context.fill(x - body, y - body, x + body + 1, y + body + 1, fade(color, 0.55));
        context.fill(x, y, x + 1, y + 1, 0xFFFFFFFF);
    }
}
