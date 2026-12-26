package net.nosam08.enchantmaxxing.info;

import java.util.function.Consumer;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;

/** The Labs "Condensed" page: just the essentials, in icons. */
final class CondensedPage extends EnchantmentPage {

    /** The green the anvil shows its cost in. */
    private static final int COST = 0xFF80FF20;

    CondensedPage(Holder<Enchantment> enchantment, Consumer<Holder<Enchantment>> open) {
        super(enchantment, open);
    }

    @Override
    void fill(FlowLayout panel, int room) {
        panel.child(header());
        description(panel);

        var clashes = EnchantmentFacts.incompatible(this.enchantment);
        if (!clashes.isEmpty()) {
            var row = ViewerScreen.row();
            row.child(UIComponents.item(new ItemStack(Items.BARRIER)).margins(Insets.right(4)));
            row.child(entries(clashes, 2, (WIDTH - 20) / 2));
            row.margins(Insets.bottom(6));
            panel.child(row);
        }

        panel.child(items());
    }

    private UIComponent header() {
        var name = ViewerScreen.column();
        name.child(UIComponents.label(EnchantmaxMenu.enchantment_text(this.enchantment, this.enchantment.value().getMaxLevel())).shadow(true));
        String mod = EnchantmentFacts.namespace(this.enchantment);
        if (!mod.equals("minecraft")) {
            name.child(text(EnchantmentFacts.modName(mod), GRAY).margins(Insets.top(2)));
        }
        name.child(facts());
        name.margins(Insets.left(8));

        var row = ViewerScreen.row();
        row.child(new EnchantmentSpriteComponent(this.enchantment, 32)).child(name);
        row.margins(Insets.bottom(6));
        return row;
    }

    /** The anvil cost, then an icon for each place that gives the enchantment. */
    private UIComponent facts() {
        int cost = EnchantmentFacts.bookCost(this.enchantment);
        var costText = Component.translatable("container.repair.cost", cost);

        var row = ViewerScreen.row();
        row.child(icon(Items.ANVIL, costText));
        row.child(text(Integer.toString(cost), COST).shadow(true).tooltip(costText).margins(Insets.of(0, 0, 2, 10)));
        if (this.enchantment.is(EnchantmentTags.IN_ENCHANTING_TABLE)) {
            row.child(icon(Items.ENCHANTING_TABLE, Component.translatable("block.minecraft.enchanting_table")));
        }
        if (this.enchantment.is(EnchantmentTags.TRADEABLE)) {
            row.child(icon(Items.EMERALD, Component.translatable("entity.minecraft.villager")));
        }
        if (this.enchantment.is(EnchantmentTags.ON_RANDOM_LOOT)) {
            row.child(icon(Items.CHEST, Component.translatable("block.minecraft.chest")));
        }
        row.margins(Insets.top(2));
        return row;
    }

    private static UIComponent icon(Item item, Component tooltip) {
        return UIComponents.item(new ItemStack(item)).tooltip(tooltip).margins(Insets.right(2));
    }
}
