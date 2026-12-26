package net.nosam08.enchantmaxxing.emm.diamond;

import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenuAfterfuse;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseCell;
import net.nosam08.enchantmaxxing.emm.component_data.AfterfuseButton;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** The Afterfuse menu with diamonds. A ribbon stretches over every column its enchantment belongs to. */
public class DiamondMenuAfterfuse extends EnchantmaxMenuAfterfuse {

    public DiamondMenuAfterfuse(ItemStack item, EnchantmaxBuilder.AfterfusePlan plan) {
        super(item, plan);
    }

    @Override
    protected int row_height() {
        return DiamondArt.SIZE;
    }

    @Override
    protected int open_button_width() {
        return DiamondArt.SIZE;
    }

    @Override
    protected int level_row_padding() {
        return DiamondArt.TAIL;
    }

    @Override
    protected int width_for(Holder<Enchantment> enchantment, int level) {
        return DiamondButton.widthFor(enchantment);
    }

    @Override
    protected SoundEvent apply_sound() {
        return DiamondArt.APPLY_SOUND;
    }

    @Override
    protected EnchantmentButton enchant_button(Component name, Holder<Enchantment> enchantment, int level, Consumer<ButtonComponent> on_press, int b_index, int bg_index) {
        return new DiamondButton(name, enchantment, level, on_press, b_index, bg_index);
    }

    @Override
    protected UIComponent level_choice(Component name, Consumer<ButtonComponent> on_press) {
        return RibbonLevels.level(name, on_press);
    }

    @Override
    public UIComponent enchant_level_select(int level, Holder<Enchantment> enchantment, int b_index, int bg_index) {
        return RibbonLevels.dress(super.enchant_level_select(level, enchantment, b_index, bg_index), enchantment);
    }

    @Override
    protected UIComponent slot_component(Enchantment e, AfterfuseCell<Enchantment> cell, int bg_index, int width, Registry<Enchantment> reg, Map<?, Integer> levels) {
        var box = super.slot_component(e, cell, bg_index, width, reg, levels);
        var head = (ParentUIComponent) ((ParentUIComponent) box).children().get(0);
        ((DiamondButton) (AfterfuseButton) head.children().get(0)).spans(cell.span() > 1 && cell.items().size() == 1);
        return box;
    }
}
