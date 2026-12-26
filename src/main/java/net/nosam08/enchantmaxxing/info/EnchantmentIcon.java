package net.nosam08.enchantmaxxing.info;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

/** Draws an enchantment's icon, or a plain enchanted book if nothing provides one. */
final class EnchantmentIcon {

    private static final int SIZE = 16;

    @Nullable private final Identifier sprite;
    private final ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);

    EnchantmentIcon(Holder<Enchantment> enchantment) {
        this.sprite = EnchantmentSprites.sprite(enchantment);
    }

    /** Both kinds are 16x16, so multiples of 16 keep their pixels crisp. */
    void draw(GuiGraphicsExtractor context, int x, int y, int size) {
        if (this.sprite != null) {
            context.blitSprite(GuiPipeline.TEXTURED, this.sprite, x, y, size, size);
            return;
        }
        float scale = size / (float) SIZE;
        context.pose().pushMatrix();
        context.pose().translate(x, y);
        context.pose().scale(scale, scale);
        context.item(this.book, 0, 0);
        context.pose().popMatrix();
    }
}
