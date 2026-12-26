package net.nosam08.enchantmaxxing.labs;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.checklist.CheckBox;
import net.nosam08.enchantmaxxing.checklist.Checklist;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.ItemComponent;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * Labs "Inline": wraps a task's anvil order and draws each book's checklist box on the book. Finished
 * books and groups go dark, so what stays light is what is left to do.
 */
public final class InlineChecklist extends FlowLayout {

    private static final int DARK = 0xC0202020;

    private final EnchantmaxProfile profile;
    private final UIComponent order;
    /** Each book's box. Only drawn, so the book keeps its own tooltip and takes the clicks. */
    private final Map<UIComponent, CheckBox> boxes = new LinkedHashMap<>();
    private final Map<String, CheckBox> by_id = new HashMap<>();

    public InlineChecklist(UIComponent order, ItemStack subject, EnchantmaxProfile profile) {
        super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
        this.profile = profile;
        this.order = order;
        this.child(order);

        Map<String, Entry> entries = new HashMap<>();
        for (Entry entry : Checklist.entries(profile)) entries.put(entry.row().need().id(), entry);
        this.add_boxes(order, subject, entries);
    }

    private void add_boxes(UIComponent component, ItemStack subject, Map<String, Entry> entries) {
        if (component instanceof ParentUIComponent parent) {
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
        for (Entry entry : Checklist.entries(this.profile)) {
            CheckBox box = this.by_id.get(entry.row().need().id());
            if (box != null) box.entry(entry);
        }
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        super.draw(context, mouseX, mouseY, partialTicks, delta);
        this.darken(context, this.order);
        this.boxes.forEach((book, box) -> {
            box.moveTo(book.x() + (book.width() - CheckBox.SIZE + 1) / 2, book.y() + (book.height() - CheckBox.SIZE + 1) / 2);
            box.draw(context, mouseX, mouseY, partialTicks, delta);
        });
    }

    /** Darkens the largest finished groups, and finished books in groups that still have work. */
    private void darken(GuiGraphicsExtractor context, UIComponent component) {
        if (this.done(component)) {
            context.fill(component.x(), component.y(), component.x() + component.width(), component.y() + component.height(), DARK);
        } else if (component instanceof ParentUIComponent group) {
            for (UIComponent child : group.children()) this.darken(context, child);
        }
    }

    /** Whether everything in this part of the order is checked off. The item itself never is. */
    private boolean done(UIComponent component) {
        if (component instanceof ParentUIComponent group) return group.children().stream().allMatch(this::done);
        CheckBox box = this.boxes.get(component);
        return box != null && box.done();
    }
}
