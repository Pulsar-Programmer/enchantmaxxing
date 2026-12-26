package net.nosam08.enchantmaxxing.info;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** An enchantment's icon. The sprite is 16x16, so multiples of 16 keep its pixels crisp. */
public class EnchantmentSpriteComponent extends UIComponent {

    private final Identifier sprite;

    public EnchantmentSpriteComponent(Holder<Enchantment> enchantment, int size) {
        super(Sizing.fixed(size), Sizing.fixed(size));
        this.sprite = EnchantmentSprites.sprite(enchantment);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        context.blitSprite(GuiPipeline.TEXTURED, this.sprite, this.x, this.y, this.width, this.height);
    }
}
