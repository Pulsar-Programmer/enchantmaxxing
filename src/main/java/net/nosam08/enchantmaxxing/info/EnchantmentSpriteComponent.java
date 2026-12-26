package net.nosam08.enchantmaxxing.info;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** An enchantment's icon on its own. */
public class EnchantmentSpriteComponent extends UIComponent {

    private final EnchantmentIcon icon;

    public EnchantmentSpriteComponent(Holder<Enchantment> enchantment, int size) {
        super(Sizing.fixed(size), Sizing.fixed(size));
        this.icon = new EnchantmentIcon(enchantment);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.icon.draw(context, this.x, this.y, this.width);
    }
}
