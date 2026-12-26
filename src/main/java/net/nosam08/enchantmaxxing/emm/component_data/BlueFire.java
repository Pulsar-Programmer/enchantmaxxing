package net.nosam08.enchantmaxxing.emm.component_data;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/** A seamless strip of pixel flames and embers, anchored inside the vanilla focus border. */
public final class BlueFire {
    static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("enchantmaxxing", "textures/gui/blue_fire.png");
    static final int WIDTH = 256;
    static final int HEIGHT = 16;
    static final int FRAMES = 32;

    private BlueFire() {}

    static int frame(long age, int seed) {
        return Math.floorMod(age / 50 + 13L * seed, FRAMES);
    }

    // Snap up over two ticks, then ease back down to a low flame under the label.
    static int flameHeight(long age) {
        if (age < 100) return 8 + (int) age / 10;
        float remaining = Math.max(0, 400 - age) / 300f;
        return 13 + Math.round(5 * remaining * remaining);
    }

    public static void draw(GuiGraphicsExtractor context, int x, int y, int width, int height, long age, int seed) {
        if (width <= 2 || height <= 2) return;
        int bottom = y + height - 1;
        int h = Math.min(height - 2, flameHeight(age));
        context.fillGradient(x + 1, y + 1, x + width - 1, bottom, 0x88202D52, 0xEA031438);

        int v = frame(age, seed) * HEIGHT;
        for (int offset = 1; offset < width - 1; offset += WIDTH) {
            int w = Math.min(WIDTH, width - 1 - offset);
            context.blit(GuiPipeline.TEXTURED, TEXTURE, x + offset, bottom - h, 0, v,
                w, h, w, HEIGHT, WIDTH, HEIGHT * FRAMES);
        }
    }
}
