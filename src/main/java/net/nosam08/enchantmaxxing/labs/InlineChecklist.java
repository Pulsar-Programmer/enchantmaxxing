package net.nosam08.enchantmaxxing.labs;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.checklist.CheckBox;
import net.nosam08.enchantmaxxing.checklist.Checklist;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ItemComponent;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.Positioning;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** Labs "Inline": wraps a task's anvil order and floats each book's checklist box right above it. */
public final class InlineChecklist extends FlowLayout {

    private static final int GAP = 1;

    private final EnchantmaxProfile profile;
    /** Each box and the book it floats above. */
    private final Map<CheckBox, ItemComponent> boxes = new LinkedHashMap<>();
    private final Map<String, CheckBox> by_id = new HashMap<>();

    public InlineChecklist(UIComponent order, ItemStack subject, EnchantmaxProfile profile) {
        super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
        this.profile = profile;
        // The same room below keeps the order level with the buttons beside it.
        this.padding(Insets.vertical(CheckBox.SIZE + GAP));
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
                CheckBox box = new CheckBox(entry.row().status());
                box.positioning(Positioning.absolute(0, 0));
                CheckBox.clickable(box, this.profile, entry.row(), this::refresh);
                this.boxes.put(box, book);
                this.by_id.put(entry.row().need().id(), box);
                this.child(box);
            }
        }
    }

    private void refresh() {
        for (Entry entry : Checklist.entries(this.profile)) {
            CheckBox box = this.by_id.get(entry.row().need().id());
            if (box != null) box.status(entry.row().status());
        }
    }

    @Override
    protected void positionChildren() {
        super.positionChildren();
        this.boxes.forEach((box, book) ->
            box.moveTo(book.x() + (book.width() - CheckBox.SIZE) / 2, this.y));
    }
}
