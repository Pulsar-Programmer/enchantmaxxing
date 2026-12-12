package net.nosam08.enchantmaxxing.emm.component_data;

import java.util.function.Consumer;

import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

public class EnchantmentButton extends ButtonComponent {

    /**
     * Vanilla's soul fire textures. Each is an animated strip of {@link #FIRE_FRAMES} square
     * {@link #FIRE_SIZE}px frames stacked vertically (16x512), the same layout as regular fire.
     * They are drawn as plain textures, so the animation is stepped here by picking a frame.
     */
    private static final Identifier[] BLUE_FIRE = {
        Identifier.fromNamespaceAndPath("minecraft", "textures/block/soul_fire_0.png"),
        Identifier.fromNamespaceAndPath("minecraft", "textures/block/soul_fire_1.png")
    };
    private static final int FIRE_SIZE = 16;
    private static final int FIRE_FRAMES = 32;
    /** Vanilla fire advances one frame per game tick (50 ms). */
    private static final long FIRE_FRAME_MILLIS = 50L;
    /** White tint at ~75% alpha, so the button text still reads through the flames. */
    private static final int FIRE_COLOR = 0xC0FFFFFF;

    public boolean enchanted = false;
    /** Tracks the index of the bucket. */
    public int b_index;
    /** Tracks the index of the bucketgroup. */
    public int bg_index;

    public EnchantmentButton(net.minecraft.network.chat.Component message, Consumer<ButtonComponent> onPress, int b_index, int bg_index) {
        super(message, onPress);
        this.b_index = b_index;
        this.bg_index = bg_index;
    }

    // @Override
    // public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        
    //     // Auto-generated method stub
    //     super.renderWidget(context, mouseX, mouseY, delta);
    // }

    // @Override
    // public ButtonComponent renderer(Renderer renderer) {
    //     // Auto-generated method stub
    //     return super.renderer(renderer);
    // }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        super.draw(context, mouseX, mouseY, partialTicks, delta);

        if(enchanted){
            drawBlueFire(context, System.currentTimeMillis() / FIRE_FRAME_MILLIS);
        }
    }

    /**
     * Draws animated blue (soul) fire rising from the bottom edge of the button. The flames are
     * tiled in 16px columns centred on the button; each column alternates between the two soul
     * fire textures and starts on a different frame so the row flickers instead of moving in step.
     */
    void drawBlueFire(GuiGraphicsExtractor context, long tick) {
        int x = this.x();
        int y = this.y();
        int width = this.width();
        int height = this.height();
        if (width <= 0 || height <= 0) return;

        // Flames are at most one frame tall; on a shorter button show the bottom of the frame.
        int flameHeight = Math.min(FIRE_SIZE, height);
        int flameTop = y + height - flameHeight;
        int vInFrame = FIRE_SIZE - flameHeight;

        // Whole columns, centred. A button narrower than one frame gets one cropped column.
        int columns = Math.max(1, width / FIRE_SIZE);
        int columnWidth = Math.min(FIRE_SIZE, width);
        int startX = x + (width - columns * columnWidth) / 2;

        for (int col = 0; col < columns; col++) {
            int frame = (int) Math.floorMod(tick + col * 11L, (long) FIRE_FRAMES);
            context.blit(
                GuiPipeline.TEXTURED,
                BLUE_FIRE[col % BLUE_FIRE.length],
                startX + col * columnWidth, flameTop,        // x, y position
                0f, frame * FIRE_SIZE + vInFrame,            // u, v of the frame in the strip
                columnWidth, flameHeight,                    // width, height to draw (1:1 pixels)
                FIRE_SIZE, FIRE_SIZE * FIRE_FRAMES,          // whole texture size (16x512)
                FIRE_COLOR
            );
        }
    }
}
