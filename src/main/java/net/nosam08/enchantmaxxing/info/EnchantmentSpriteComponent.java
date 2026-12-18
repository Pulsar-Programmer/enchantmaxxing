package net.nosam08.enchantmaxxing.info;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * Draws an enchantment's sprite (see {@link EnchantmentSprites}) as a square of {@code size} pixels.
 * The sprite is 16x16, so sizes that are multiples of 16 keep the pixels crisp.
 */
public class EnchantmentSpriteComponent extends UIComponent {

    protected final Identifier sprite;
    protected final int size;

    public EnchantmentSpriteComponent(Holder<Enchantment> enchantment, int size) {
        this(EnchantmentSprites.sprite(enchantment), size);
    }

    public EnchantmentSpriteComponent(Identifier sprite, int size) {
        super(Sizing.fixed(size), Sizing.fixed(size));
        this.sprite = sprite;
        this.size = size;
    }

    public Identifier sprite() {
        return this.sprite;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        context.blitSprite(GuiPipeline.TEXTURED, this.sprite, this.x, this.y, this.size, this.size);
    }
}
