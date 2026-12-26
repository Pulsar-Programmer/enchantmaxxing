package net.nosam08.enchantmaxxing.emm.component_data;

import java.util.function.Consumer;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

import net.minecraft.util.Util;
import net.nosam08.enchantmaxxing.labs.GlintStyle;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.resources.Identifier;

public class EnchantmentButton extends ButtonComponent {

    /**
     * GUI-space enchantment glint pipeline. Built the same way as vanilla's textured GUI pipeline
     * in 26.4 (RenderPipelines#gui: core/position_tex_color shaders, Sampler0, the Projection and
     * DynamicTransforms bind groups, POSITION_TEX_COLOR quads), but with the additive GLINT blend so
     * the glint texture glows instead of being a flat ~10% alpha overlay. As of 26.4 GUI draws take
     * a GuiPipeline, which wraps the RenderPipeline and builds it lazily.
     */
    static final GuiPipeline ENCHANT_GLINT_PIPELINE = GuiPipeline.of(() -> RenderPipeline
        .builder(RenderPipelines.GLOBALS_SNIPPET)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withVertexShader("core/position_tex_color")
        .withFragmentShader("core/position_tex_color")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withColorTargetState(new ColorTargetState(BlendFunction.GLINT))
        .withLocation(Identifier.fromNamespaceAndPath("enchantify", "pipeline/enchant_glint"))
        .build());

    public boolean enchanted = false;
    /** Tracks the index of the bucket. */
    public int b_index;
    /** Tracks the index of the bucketgroup. */
    public int bg_index;

    private float glintOffset = 0f;
    private final int flameSeed;
    private long selectedAt;

    public EnchantmentButton(net.minecraft.network.chat.Component message, Consumer<ButtonComponent> onPress, int b_index, int bg_index) {
        super(message, onPress);
        this.flameSeed = message.getString().hashCode();
        this.b_index = b_index;
        this.bg_index = bg_index;
    }

    public void select() {
        enchanted = true;
        selectedAt = Util.getMillis();
    }

    @Override
    protected void drawBackground(GuiGraphicsExtractor context) {
        super.drawBackground(context);
        if (enchanted && LabsConfig.glint == GlintStyle.BLUE_FIRE) {
            BlueFire.draw(context, x(), y(), width(), height(), Util.getMillis() - selectedAt, flameSeed);
        }
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        super.draw(context, mouseX, mouseY, partialTicks, delta);

        if (enchanted && LabsConfig.glint == GlintStyle.PURPLE) {
            PurpleGlint.draw(context, x(), y(), width(), height());
        }
        if (LabsConfig.glint != GlintStyle.DEFAULT) return;
        glintOffset += delta * 0.0025; // Speed multiplier
        if (glintOffset > 16.0f) glintOffset -= 16.0f;

        if (enchanted) {
            drawEnchantmentGlint(context);
        }
    }

    /** Creates the associated enchantment glint. */
    private void drawEnchantmentGlint(GuiGraphicsExtractor context) {
        // Get the button's bounds
        int x = this.x();
        int y = this.y();
        int width = this.width();
        int height = this.height();
        
        // Draw the scrolling enchantment glint overlay. As of 1.21.6 DrawContext#drawTexture
        // takes a pipeline (a GuiPipeline as of 26.4) instead of a RenderLayer function, and RenderSystem shader-color
        // state was removed in favor of the per-call color argument (the render pipeline overhaul).
        // The additive GLINT pipeline makes the texture glow rather than tint the button flat.
        context.blit(
            ENCHANT_GLINT_PIPELINE,
            ItemFeatureRenderer.ENCHANTED_GLINT_ITEM,
            x, y,           // x, y position
            glintOffset, glintOffset,     // u, v texture coordinates (float)
            width, height,  // width, height to draw
            1, 1,         // texture region width, height
            0x1AD4FFFF      // color tint (not sure this does much lol)
        );
    }
}
