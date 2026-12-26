package net.nosam08.enchantmaxxing.labs;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.checklist.CheckBox;
import net.nosam08.enchantmaxxing.checklist.Checklist;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.ItemComponent;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * Labs "Inline": wraps a task's anvil order and draws each book's checklist box on the book. A
 * finished book's cell turns gray, and a group whose books are all finished turns gray as a whole, so
 * what stays light is what is left to do.
 */
public final class InlineChecklist extends FlowLayout {

    /** Laid over a finished book. The same gray as its cell, so only the book fades. */
    private static final int FADE = Surface.GRAY & 0xFFFFFF | 0xB0000000;

    private final EnchantmaxProfile profile;
    private final UIComponent row;
    private final String order;
    /** Each book's box. Only drawn, so the book keeps its own tooltip and takes the clicks. */
    private final Map<UIComponent, CheckBox> boxes = new LinkedHashMap<>();
    private final Map<String, CheckBox> by_id = new HashMap<>();

    public InlineChecklist(UIComponent row, OrderString order, EnchantmaxProfile profile) {
        super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
        this.profile = profile;
        this.row = row;
        this.order = order.ordering;
        this.child(row);

        Map<String, Entry> entries = new HashMap<>();
        for (Entry entry : Checklist.entries(profile, this.order)) entries.put(entry.row().need().id(), entry);
        this.add_boxes(row, order.object, entries);
    }

    private void add_boxes(UIComponent component, ItemStack subject, Map<String, Entry> entries) {
        if (component instanceof ParentUIComponent parent) {
            parent.surface((context, c) -> this.draw_group(context, parent));
            for (UIComponent child : parent.children()) this.add_boxes(child, subject, entries);
        } else if (component instanceof ItemComponent book
            && book.stack() != subject && book.stack().getItem() == Items.ENCHANTED_BOOK) {
            for (var enchantment : Enchantips.effective_enchantments(book.stack()).keySet()) {
                Entry entry = entries.get(enchantment.getRegisteredName());
                if (entry == null) continue;
                CheckBox box = new CheckBox(entry);
                this.boxes.put(book, box);
                this.by_id.put(entry.row().need().id(), box);
                CheckBox.clickable(book, this.profile, entry.row(), this::refresh);
            }
        }
    }

    private void refresh() {
        for (Entry entry : Checklist.entries(this.profile, this.order)) {
            CheckBox box = this.by_id.get(entry.row().need().id());
            if (box != null) box.entry(entry);
        }
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        super.draw(context, mouseX, mouseY, partialTicks, delta);
        this.fade(context, this.row, false);
        this.boxes.forEach((book, box) -> {
            box.moveTo(book.x() + (book.width() - CheckBox.SIZE + 1) / 2, book.y() + (book.height() - CheckBox.SIZE + 1) / 2);
            box.draw(context, mouseX, mouseY, partialTicks, delta);
        });
    }

    /** The group's well: gray when finished, otherwise light with a gray cell under each finished book. */
    private void draw_group(GuiGraphicsExtractor context, ParentUIComponent group) {
        if (this.done(group)) {
            Surface.PANEL_INSET_GRAY.draw(context, group);
            return;
        }
        Surface.PANEL_INSET.draw(context, group);
        for (UIComponent child : group.children()) {
            if (child instanceof ParentUIComponent || !this.done(child)) continue;
            // The full height of the group, one pixel past the book on each side.
            context.fill(
                Math.max(child.x() - 1, group.x() + 1), group.y() + 1,
                Math.min(child.x() + child.width() + 1, group.x() + group.width() - 1), group.y() + group.height() - 1,
                Surface.GRAY);
        }
    }

    /** Fades the finished books, and everything in a finished group. */
    private void fade(GuiGraphicsExtractor context, UIComponent component, boolean finished) {
        finished |= this.done(component);
        if (component instanceof ParentUIComponent group) {
            for (UIComponent child : group.children()) this.fade(context, child, finished);
        } else if (finished) {
            context.fill(component.x(), component.y(), component.x() + component.width(), component.y() + component.height(), FADE);
        }
    }

    /** A book is done once checked off; a group once all its books are, if it has at least two. */
    private boolean done(UIComponent component) {
        var books = this.boxes.entrySet().stream().filter(e -> inside(e.getKey(), component)).toList();
        int least = component instanceof ParentUIComponent ? 2 : 1;
        return books.size() >= least && books.stream().allMatch(e -> e.getValue().done());
    }

    private static boolean inside(UIComponent book, UIComponent component) {
        return book == component
            || component instanceof ParentUIComponent group && group.children().stream().anyMatch(c -> inside(book, c));
    }
}
