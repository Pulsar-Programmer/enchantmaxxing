package net.nosam08.enchantmaxxing.info;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.UIComponents;

/** The enchantments on one item, to pick whose page to open. */
public class EnchantmentPickerMenu extends ViewerScreen {

    private final ItemEnchantments enchantments;

    public EnchantmentPickerMenu(Component item, ItemEnchantments enchantments, @Nullable Screen parent) {
        super(item, parent);
        this.enchantments = enchantments;
    }

    @Override
    protected void fill(FlowLayout panel, int room) {
        panel.child(UIComponents.label(this.title).color(Color.ofArgb(HEADING)).shadow(true).margins(Insets.of(4, 3, 2, 0)));

        var entries = this.enchantments.entrySet();
        int width = entries.stream().mapToInt(e -> EnchantmentEntry.widthFor(e.getKey(), e.getIntValue())).max().orElse(1);
        for (var entry : entries) {
            var enchantment = entry.getKey();
            panel.child(new EnchantmentEntry(enchantment, entry.getIntValue(), width, () -> this.open(enchantment)));
        }
    }
}
