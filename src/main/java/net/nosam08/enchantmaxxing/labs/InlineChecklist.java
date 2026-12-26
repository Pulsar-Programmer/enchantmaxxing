package net.nosam08.enchantmaxxing.labs;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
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
 * finished book turns gray, and a group whose books are all finished turns gray as a whole, so
 * what stays light is what is left to do.
 */
public final class InlineChecklist extends FlowLayout {

    private static final Identifier BOOK = Identifier.withDefaultNamespace("textures/item/enchanted_book.png");
    private static final int BOOK_TINT = 0xD0404040;
    /** Laid over the items of a finished group. The same gray as the group, so only the items fade. */
    static final int FADE = Surface.GRAY & 0xFFFFFF | 0xB0000000;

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
        this.add_boxes(row, order.object, entries, () -> false);
    }

    private void add_boxes(UIComponent component, ItemStack subject, Map<String, Entry> entries, BooleanSupplier outer_done) {
        if (component instanceof ParentUIComponent parent) {
            Surface unfinished = parent.surface();
            // A pair inside a finished group is finished too, even with a single book in it.
            BooleanSupplier finished = () -> outer_done.getAsBoolean() || this.done(parent);
            parent.surface((context, c) -> (finished.getAsBoolean() ? Surface.PANEL_INSET_GRAY : unfinished).draw(context, parent));
            for (UIComponent child : parent.children()) this.add_boxes(child, subject, entries, finished);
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

    /** Grays the finished books, and everything in a finished group. */
    private void fade(GuiGraphicsExtractor context, UIComponent component, boolean finished) {
        if (component instanceof ParentUIComponent group) {
            finished |= this.done(group);
            for (UIComponent child : group.children()) this.fade(context, child, finished);
        } else if (finished) {
            context.fill(component.x(), component.y(), component.x() + component.width(), component.y() + component.height(), FADE);
        } else if (this.done(component)) {
            // The book's own shape, so what is behind it stays light.
            tint_book(context, component.x(), component.y());
        }
    }

    static void tint_book(GuiGraphicsExtractor context, int x, int y) {
        context.blit(GuiPipeline.TEXTURED, BOOK, x, y, 0, 0, 16, 16, 16, 16, BOOK_TINT);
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
