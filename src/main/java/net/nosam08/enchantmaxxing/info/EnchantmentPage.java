package net.nosam08.enchantmaxxing.info;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;

/** The contents of one enchantment's page, and the parts its two layouts share. */
abstract class EnchantmentPage {

    private static final int ITEMS_PER_ROW = 16;
    protected static final int WIDTH = ITEMS_PER_ROW * 18;
    protected static final int GRAY = 0xFFA0A0A0;

    protected final Holder<Enchantment> enchantment;
    private final Consumer<Holder<Enchantment>> open;

    /** @param open shows another enchantment's page */
    protected EnchantmentPage(Holder<Enchantment> enchantment, Consumer<Holder<Enchantment>> open) {
        this.enchantment = enchantment;
        this.open = open;
    }

    /** Adds the page to {@code panel}, which has {@code room} pixels across. */
    abstract void fill(FlowLayout panel, int room);

    protected static LabelComponent text(String text, int color) {
        return UIComponents.label(Component.literal(text)).color(Color.ofArgb(color));
    }

    /** The enchantment's description, wrapped, if anything provides one. */
    protected void description(FlowLayout panel) {
        var description = EnchantmentFacts.description(this.enchantment);
        if (description != null) paragraph(panel, description);
    }

    protected static void paragraph(FlowLayout panel, Component text) {
        for (var line : Minecraft.getInstance().font.getSplitter().splitLines(text, WIDTH, Style.EMPTY)) {
            panel.child(text(line.getString(Integer.MAX_VALUE), 0xFFFFFFFF).margins(Insets.bottom(2)));
        }
    }

    /** Clickable enchantments, {@code columns} to a line. */
    protected FlowLayout entries(List<Holder<Enchantment>> enchantments, int columns, int width) {
        var lines = ViewerScreen.column();
        for (int i = 0; i < enchantments.size(); i += columns) {
            var line = ViewerScreen.row();
            for (var other : enchantments.subList(i, Math.min(i + columns, enchantments.size()))) {
                line.child(new EnchantmentEntry(other, width, () -> this.open.accept(other)));
            }
            lines.child(line);
        }
        return lines;
    }

    /** Everything the enchantment goes on. */
    protected UIComponent items() {
        var items = EnchantmentFacts.items(this.enchantment);
        var grid = ViewerScreen.column();
        for (int i = 0; i < items.size(); i += ITEMS_PER_ROW) {
            var row = ViewerScreen.row();
            for (var item : items.subList(i, Math.min(i + ITEMS_PER_ROW, items.size()))) {
                row.child(UIComponents.item(item).tooltip(item.getHoverName()).margins(Insets.of(1)));
            }
            grid.child(row);
        }
        return grid;
    }
}
