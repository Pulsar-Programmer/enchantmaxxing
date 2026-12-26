package net.nosam08.enchantmaxxing.emm.diamond;

import java.util.ArrayList;
import java.util.function.Consumer;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;
import net.nosam08.enchantmaxxing.emm.ds.BucketGroup;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** The classic menu with a diamond for each enchantment. Only the looks differ. */
public class DiamondMenu extends EnchantmaxMenu {

    public DiamondMenu(ItemStack item, ArrayList<BucketGroup> original) {
        super(item, original);
    }

    @Override
    protected int line_height() {
        return DiamondArt.SIZE + 2;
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
        var head = RibbonLevels.dress(super.enchant_level_select(level, enchantment, b_index, bg_index), enchantment);
        ((ParentUIComponent) head).children().get(0).margins(Insets.both(3, 1));
        return head;
    }
}
