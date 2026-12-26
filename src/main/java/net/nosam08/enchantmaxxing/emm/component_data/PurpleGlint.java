package net.nosam08.enchantmaxxing.emm.component_data;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.TextureTransform;

/** Vanilla's item glint, drawn over a rectangle of the GUI. */
public final class PurpleGlint {

    /** GUI pixels per repeat: the texture's own size, so one texel covers one GUI pixel. */
    static final int TEXTURE_SIZE = 128;
    /** The tilt vanilla gives the glint in TextureTransform#setupGlintTexturing. */
    static final float TILT = (float) Math.toRadians(10);

    private PurpleGlint() {}

    /** The rectangle, in the glint's tilted space, that covers a width by height button. */
    record Cover(int x, int y, int width, int height) {
        static Cover of(int width, int height) {
            double sin = Math.sin(TILT), cos = Math.cos(TILT);
            int left = (int) Math.floor(-height * sin);
            int right = (int) Math.ceil(width * cos);
            int bottom = (int) Math.ceil(width * sin + height * cos);
            return new Cover(left, 0, right - left, bottom);
        }
    }

    /**
     * Draws the glint at full strength whatever the Glint Strength option says, because it is the
     * only mark of a selected enchantment. The scroll is vanilla's own, so it follows Glint Speed.
     */
    public static void draw(GuiGraphicsExtractor context, int x, int y, int width, int height) {
        var scroll = TextureTransform.GLINT_TEXTURING.createMatrix();
        Cover cover = Cover.of(width, height);

        // A blit can't tilt its texture, so tilt the quad instead and clip it to the button.
        context.enableScissor(x, y, x + width, y + height);
        context.pose().pushMatrix();
        context.pose().translate(x, y).rotate(-TILT);
        context.blit(EnchantmentButton.ENCHANT_GLINT_PIPELINE, ItemFeatureRenderer.ENCHANTED_GLINT_ITEM, cover.x(), cover.y(),
            scroll.m30() * TEXTURE_SIZE + cover.x(), scroll.m31() * TEXTURE_SIZE + cover.y(),
            cover.width(), cover.height(), TEXTURE_SIZE, TEXTURE_SIZE, 0xFFFFFFFF);
        context.pose().popMatrix();
        context.disableScissor();
    }
}
