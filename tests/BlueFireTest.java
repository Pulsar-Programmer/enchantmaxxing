package net.nosam08.enchantmaxxing.emm.component_data;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class BlueFireTest {
    @Test
    void animationFitsThePackagedTexture() throws Exception {
        var id = BlueFire.TEXTURE;
        var file = Path.of(System.getProperty("ftt.resourcesDir"), "assets", id.getNamespace(), id.getPath());
        var image = ImageIO.read(file.toFile());
        assertEquals(BlueFire.WIDTH, image.getWidth());
        assertEquals(BlueFire.HEIGHT * BlueFire.FRAMES, image.getHeight());
        for (int frame = 0; frame < BlueFire.FRAMES; frame++) {
            int bottom = (frame + 1) * BlueFire.HEIGHT - 1;
            for (int x = 0; x < image.getWidth(); x++) {
                assertEquals(255, image.getRGB(x, bottom) >>> 24);
            }
        }
    }

    @Test
    void flamesAdvanceEveryTickAndLoopOutOfPhase() {
        assertEquals(0, BlueFire.frame(49, 0));
        assertEquals(1, BlueFire.frame(50, 0));
        assertNotEquals(BlueFire.frame(0, 0), BlueFire.frame(0, 1));
        assertEquals(BlueFire.frame(0, -1), BlueFire.frame(50L * BlueFire.FRAMES, -1));
    }

    @Test
    void ignitionPeaksThenSettles() {
        assertEquals(8, BlueFire.flameHeight(0));
        assertEquals(18, BlueFire.flameHeight(100));
        assertEquals(13, BlueFire.flameHeight(400));
        assertEquals(13, BlueFire.flameHeight(Long.MAX_VALUE));
    }
}
