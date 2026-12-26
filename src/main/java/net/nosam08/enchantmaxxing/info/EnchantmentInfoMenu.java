package net.nosam08.enchantmaxxing.info;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * One enchantment's page, in icons: its name at its highest level, what a book of it costs at the
 * anvil, where it comes from, what it clashes with and the items it goes on.
 */
public class EnchantmentInfoMenu extends ViewerScreen {

    private static final int ITEMS_PER_ROW = 16;
    private static final int WIDTH = ITEMS_PER_ROW * 18;
    private static final int GRAY = 0xFFA0A0A0;
    /** The green the anvil shows its cost in. */
    private static final int COST = 0xFF80FF20;

    private final Holder<Enchantment> enchantment;

    public EnchantmentInfoMenu(Holder<Enchantment> enchantment, @Nullable Screen parent) {
        super(enchantment.value().description(), parent);
        this.enchantment = enchantment;
    }

    @Override
    protected void fill(FlowLayout panel) {
        panel.child(header());

        var description = EnchantmentFacts.description(this.enchantment);
        if (description != null) {
            for (var line : this.font.getSplitter().splitLines(description, WIDTH, Style.EMPTY)) {
                panel.child(UIComponents.label(Component.literal(line.getString(Integer.MAX_VALUE))).margins(Insets.bottom(2)));
            }
        }

        var clashes = EnchantmentFacts.incompatible(this.enchantment);
        if (!clashes.isEmpty()) panel.child(clashes(clashes));

        panel.child(items());
    }

    private UIComponent header() {
        var name = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        name.child(UIComponents.label(EnchantmaxMenu.enchantment_text(this.enchantment, this.enchantment.value().getMaxLevel())).shadow(true));
        String mod = EnchantmentFacts.namespace(this.enchantment);
        if (!mod.equals("minecraft")) {
            name.child(UIComponents.label(Component.literal(EnchantmentFacts.modName(mod)))
                .color(Color.ofArgb(GRAY)).margins(Insets.top(2)));
        }
        name.child(facts());
        name.margins(Insets.left(8));

        var row = row();
        row.child(new EnchantmentSpriteComponent(this.enchantment, 32));
        row.child(name);
        row.margins(Insets.bottom(6));
        return row;
    }

    /** The anvil cost, then an icon for each place that gives the enchantment. */
    private UIComponent facts() {
        int cost = EnchantmentFacts.bookCost(this.enchantment);
        var costText = Component.translatable("container.repair.cost", cost);

        var row = row();
        row.child(icon(Items.ANVIL, costText));
        row.child(UIComponents.label(Component.literal(Integer.toString(cost)))
            .color(Color.ofArgb(COST)).shadow(true).tooltip(costText).margins(Insets.of(0, 0, 2, 10)));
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

    /** A barrier, then the enchantments this one can't be combined with, two to a line. */
    private UIComponent clashes(List<Holder<Enchantment>> clashes) {
        int width = (WIDTH - 20) / 2;
        var lines = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        for (int i = 0; i < clashes.size(); i += 2) {
            var line = row();
            for (var other : clashes.subList(i, Math.min(i + 2, clashes.size()))) {
                line.child(new EnchantmentEntry(other, width, () -> this.open(other)));
            }
            lines.child(line);
        }
        var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.child(UIComponents.item(new ItemStack(Items.BARRIER)).margins(Insets.of(2, 0, 0, 4)));
        row.child(lines);
        row.margins(Insets.bottom(6));
        return row;
    }

    private UIComponent items() {
        var items = EnchantmentFacts.items(this.enchantment);
        var grid = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        for (int i = 0; i < items.size(); i += ITEMS_PER_ROW) {
            var row = row();
            for (var item : items.subList(i, Math.min(i + ITEMS_PER_ROW, items.size()))) {
                row.child(UIComponents.item(item).tooltip(item.getHoverName()).margins(Insets.of(1)));
            }
            grid.child(row);
        }
        return grid;
    }

    private static UIComponent icon(Item item, Component tooltip) {
        return UIComponents.item(new ItemStack(item)).tooltip(tooltip).margins(Insets.right(2));
    }

    private static FlowLayout row() {
        var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        return row;
    }
}
