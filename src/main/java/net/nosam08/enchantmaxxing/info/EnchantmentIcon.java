package net.nosam08.enchantmaxxing.info;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.labs.LabsConfig;

/** Draws an enchantment's icon, or a plain enchanted book if nothing provides one. */
public final class EnchantmentIcon {

    private static final int SIZE = 16;

    @Nullable private final Identifier sprite;
    private final List<ItemIconLayer> layers;

    public EnchantmentIcon(Holder<Enchantment> enchantment) {
        this.sprite = EnchantmentSprites.sprite(enchantment);
        if (this.sprite != null) {
            this.layers = List.of();
            return;
        }
        List<ItemIconLayer> items = LabsConfig.icon_set == IconSet.ICON_SET_3
            ? ItemIconLayer.forEnchantment(enchantment.getRegisteredName()) : List.of();
        this.layers = items.isEmpty() ? ItemIconLayer.single(Items.ENCHANTED_BOOK) : items;
    }

    /** Whether anything provides an icon, so {@link #draw} would show more than a plain book. */
    public static boolean exists(Holder<Enchantment> enchantment) {
        return EnchantmentSprites.sprite(enchantment) != null
            || LabsConfig.icon_set == IconSet.ICON_SET_3 && !ItemIconLayer.forEnchantment(enchantment.getRegisteredName()).isEmpty();
    }

    /** Both kinds are 16x16, so multiples of 16 keep their pixels crisp. */
    public void draw(GuiGraphicsExtractor context, int x, int y, int size) {
        if (this.sprite != null) {
            context.blitSprite(GuiPipeline.TEXTURED, this.sprite, x, y, size, size);
            return;
        }
        float scale = size / (float) SIZE;
        context.pose().pushMatrix();
        context.pose().translate(x, y);
        context.pose().scale(scale, scale);
        for (var layer : this.layers) layer.draw(context);
        context.pose().popMatrix();
    }
}
