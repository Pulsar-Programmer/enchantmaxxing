package net.nosam08.enchantmaxxing.emm.component_data;

import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

import net.minecraft.util.Util;
import net.nosam08.enchantmaxxing.labs.GlintStyle;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.info.EnchantmentIcon;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.TooltipIcon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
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

    /** Space around the sprite inside an icon button: (20 - 16) / 2, so a level-less icon button is square. */
    private static final int ICON_PADDING = 2;
    /** Gap between the sprite and the level numeral in an icon button. */
    private static final int ICON_LEVEL_GAP = 2;

    public boolean enchanted = false;
    /** Tracks the index of the bucket. */
    public int b_index;
    /** Tracks the index of the bucketgroup. */
    public int bg_index;

    /** The enchantment this button selects. */
    public final Holder<Enchantment> enchantment;
    /** The level the button shows right now: the item's level, or the one picked in the level row. */
    public int level;

    /** Looked up once, since it reads the resource packs. */
    private final boolean hasIcon;
    private float glintOffset = 0f;
    private final int flameSeed;
    private long selectedAt;

    public EnchantmentButton(Component message, Holder<Enchantment> enchantment, int level, Consumer<ButtonComponent> onPress, int b_index, int bg_index) {
        super(message, onPress);
        this.flameSeed = message.getString().hashCode();
        this.enchantment = enchantment;
        this.hasIcon = LabsConfig.icon_buttons && EnchantmentIcon.exists(enchantment);
        this.level = level;
        this.b_index = b_index;
        this.bg_index = bg_index;
    }

    public void select() {
        enchanted = true;
        selectedAt = Util.getMillis();
    }

    /** Whether this button shows a sprite instead of its name, which then moves to the tooltip. */
    protected boolean iconMode() {
        return LabsConfig.icon_buttons && this.hasIcon;
    }

    /** With Icon Buttons on, every enchantment that has an icon of its own. The rest keep their names, since a row of identical books says nothing. */
    private static boolean showsIcon(Holder<Enchantment> enchantment) {
        return LabsConfig.icon_buttons && EnchantmentIcon.exists(enchantment);
    }

    /** The numeral shown after the sprite in an icon button, or null at level 0. */
    @Nullable
    private Component levelText() {
        return this.level > 0 ? Component.translatable("enchantment.level." + this.level) : null;
    }

    @Override
    protected int determineHorizontalContentSize() {
        return iconMode() ? iconWidth(this.level) : super.determineHorizontalContentSize();
    }

    /** Width of an icon button showing {@code level}. */
    private static int iconWidth(int level) {
        int width = ICON_PADDING + TooltipIcon.SIZE + ICON_PADDING;
        if (level > 0) width += ICON_LEVEL_GAP + Minecraft.getInstance().font.width(Component.translatable("enchantment.level." + level));
        return width;
    }

    /** Width a button for this enchantment needs to show {@code level} on one line, as an icon or by name. */
    public static int widthFor(Holder<Enchantment> enchantment, int level) {
        return showsIcon(enchantment) ? iconWidth(level)
            : Minecraft.getInstance().font.width(EnchantmaxMenu.enchantment_text(enchantment, level)) + 8;
    }

    @Override
    protected int determineVerticalContentSize() {
        // Icon buttons never wrap their (hidden) name onto more lines; they stay one row tall.
        return iconMode() ? 20 : super.determineVerticalContentSize();
    }

    @Override
    @Nullable
    public List<Component> tooltip() {
        EnchantifyConfig cfg = EnchantifyClient.CONFIG;
        if (!cfg.enchant_tooltips) return null;
        List<Component> lines = EnchantmentTooltips.lines(cfg, this.enchantment, this.level, iconMode());
        return lines.isEmpty() ? null : lines;
    }

    @Override
    @Nullable
    public TooltipIcon tooltipIcon() {
        EnchantifyConfig cfg = EnchantifyClient.CONFIG;
        if (!cfg.enchant_tooltips || !cfg.tooltip_icon) return null;
        return (context, x, y) -> drawEnchantmentSprite(context, this.enchantment, x, y);
    }

    /** Draws the enchantment's 16x16 icon from the picked set with its top-left corner at (x, y). */
    public static void drawEnchantmentSprite(GuiGraphicsExtractor context, Holder<Enchantment> enchantment, int x, int y) {
        new EnchantmentIcon(enchantment).draw(context, x, y, TooltipIcon.SIZE);
    }

    // @Override
    // public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        
    //     // Auto-generated method stub
    //     super.renderWidget(context, mouseX, mouseY, delta);
    // }

    @Override
    protected void drawBackground(GuiGraphicsExtractor context) {
        super.drawBackground(context);
        drawFire(context, x(), y(), width(), height());
    }

    /** Blue Fire, which burns behind the content of a selected button. */
    protected void drawFire(GuiGraphicsExtractor context, int x, int y, int width, int height) {
        if (enchanted && LabsConfig.glint == GlintStyle.BLUE_FIRE) {
            BlueFire.draw(context, x, y, width, height, Util.getMillis() - selectedAt, flameSeed);
        }
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (iconMode()) {
            this.drawIconButton(context);
        } else {
            super.draw(context, mouseX, mouseY, partialTicks, delta);
        }

        advanceGlint(delta);
        drawGlint(context, x(), y(), width(), height());
    }

    /** Scrolls the default glint; call once a frame. */
    protected void advanceGlint(float delta) {
        if (LabsConfig.glint != GlintStyle.DEFAULT) return;
        glintOffset += delta * 0.0025; // Speed multiplier
        if (glintOffset > 16.0f) glintOffset -= 16.0f;
    }

    /** The Default or Purple glint, which goes over the content of a selected button. */
    protected void drawGlint(GuiGraphicsExtractor context, int x, int y, int width, int height) {
        if (!enchanted) return;
        if (LabsConfig.glint == GlintStyle.PURPLE) PurpleGlint.draw(context, x, y, width, height);
        if (LabsConfig.glint == GlintStyle.DEFAULT) drawEnchantmentGlint(context, x, y, width, height);
    }

    /** Draws the vanilla button background with the enchantment's sprite, plus the level numeral if any. */
    private void drawIconButton(GuiGraphicsExtractor context) {
        this.drawBackground(context);

        Font font = Minecraft.getInstance().font;
        Component levelText = this.levelText();
        int contentWidth = TooltipIcon.SIZE + (levelText == null ? 0 : ICON_LEVEL_GAP + font.width(levelText));
        int iconX = this.x + (this.width - contentWidth) / 2;
        int iconY = this.y + (this.height - TooltipIcon.SIZE) / 2;
        drawEnchantmentSprite(context, this.enchantment, iconX, iconY);

        if (levelText != null) {
            int textX = iconX + TooltipIcon.SIZE + ICON_LEVEL_GAP;
            int textY = this.y + (this.height - font.lineHeight) / 2 + 1;
            // Curses keep their red so they stand out the same way the named buttons do.
            int color = !this.active ? 0xFFA0A0A0 : this.enchantment.is(EnchantmentTags.CURSE) ? 0xFFFA655D : 0xFFFFFFFF;
            context.text(font, levelText, textX, textY, color, true);
        }
    }

    /** Creates the associated enchantment glint. */
    private void drawEnchantmentGlint(GuiGraphicsExtractor context, int x, int y, int width, int height) {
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
