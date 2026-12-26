package net.nosam08.enchantmaxxing.emm.component_data;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import javax.imageio.ImageIO;

import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import org.junit.jupiter.api.Test;

class PurpleGlintTest {
    @Test
    void oneTexelCoversOneGuiPixel() throws Exception {
        var id = ItemFeatureRenderer.ENCHANTED_GLINT_ITEM;
        try (InputStream in = ItemFeatureRenderer.class.getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath())) {
            assertEquals(PurpleGlint.TEXTURE_SIZE, ImageIO.read(in).getWidth());
        }
    }

    @Test
    void tiltedGlintReachesEveryCorner() {
        double sin = Math.sin(PurpleGlint.TILT), cos = Math.cos(PurpleGlint.TILT);
        for (int[] size : new int[][] {{1, 20}, {46, 20}, {79, 20}, {200, 38}}) {
            var cover = PurpleGlint.Cover.of(size[0], size[1]);
            for (int x : new int[] {0, size[0]}) {
                for (int y : new int[] {0, size[1]}) {
                    double u = x * cos - y * sin, v = x * sin + y * cos;
                    assertTrue(u >= cover.x() && u <= cover.x() + cover.width());
                    assertTrue(v >= cover.y() && v <= cover.y() + cover.height());
                }
            }
        }
    }
}
