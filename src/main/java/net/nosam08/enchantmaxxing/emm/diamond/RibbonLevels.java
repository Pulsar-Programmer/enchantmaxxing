package net.nosam08.enchantmaxxing.emm.diamond;

import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.diamond.DiamondArt.Look;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** The level row of the Diamond menus: the rest of the ribbon, with bare numerals on it. */
final class RibbonLevels {

    private RibbonLevels() {}

    /** One numeral. It lights up under the mouse. */
    static UIComponent level(Component name, Consumer<ButtonComponent> onPress) {
        return new ButtonComponent(name, onPress) {
            @Override
            protected void drawBackground(GuiGraphicsExtractor context) {
                if (highlighted()) context.fill(this.x, this.y + 1, this.x + this.width, this.y + this.height - 1, 0x50FFFFFF);
            }
        }.verticalSizing(Sizing.fixed(DiamondArt.RIBBON_HEIGHT));
    }

    /** Turns the level row of a head made by {@code enchant_level_select} into a ribbon. */
    static UIComponent dress(UIComponent head, Holder<Enchantment> enchantment) {
        var row = (ParentUIComponent) ((ParentUIComponent) head).children().get(1);
        Look look = Look.of(enchantment.is(EnchantmentTags.CURSE), false, true);
        row.padding(Insets.right(DiamondArt.TAIL));
        row.surface((context, c) -> DiamondArt.ribbon(context, c.x(), c.y(), c.width(), look.ribbon, look.edge));
        return head;
    }
}
