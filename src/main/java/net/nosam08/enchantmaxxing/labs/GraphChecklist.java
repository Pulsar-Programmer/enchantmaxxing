package net.nosam08.enchantmaxxing.labs;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.aom.graph.AnvilPlan;
import net.nosam08.enchantmaxxing.checklist.CheckBox;
import net.nosam08.enchantmaxxing.checklist.Checklist;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;

/**
 * Labs "Inline" on the order graph: the same boxes and graying as {@link InlineChecklist}, on the
 * graph's books. Ticks are stored on the item's profile, so both screens always agree.
 */
public final class GraphChecklist {

    private final AnvilPlan plan;
    private final String order;
    private final EnchantmaxProfile profile;
    private final Map<AnvilPlan.Node, Entry> entries = new LinkedHashMap<>();
    private Set<AnvilPlan.Node> finished = Set.of();

    public GraphChecklist(AnvilPlan plan, OrderString order, EnchantmaxProfile profile) {
        this.plan = plan;
        this.order = order.ordering;
        this.profile = profile;
        this.refresh();
    }

    private void refresh() {
        this.entries.clear();
        for (Entry entry : Checklist.entries(this.profile, this.order)) {
            for (AnvilPlan.Node leaf : this.plan.leaves) {
                if (leaf.token.split(";")[0].equals(entry.row().need().id())) this.entries.put(leaf, entry);
            }
        }
        Set<AnvilPlan.Node> done = new HashSet<>();
        this.entries.forEach((leaf, entry) -> {
            if (entry.row().done()) done.add(leaf);
        });
        this.finished = finished(this.plan.root, this.entries.keySet(), done);
    }

    /** Everything in a group whose books are all done. A group needs at least two books, or to be inside one that is finished. */
    public static Set<AnvilPlan.Node> finished(AnvilPlan.Node root, Set<AnvilPlan.Node> books, Set<AnvilPlan.Node> done) {
        Set<AnvilPlan.Node> out = new HashSet<>();
        collect(root, books, done, false, out);
        return out;
    }

    private static void collect(AnvilPlan.Node node, Set<AnvilPlan.Node> books, Set<AnvilPlan.Node> done,
                                boolean outer, Set<AnvilPlan.Node> out) {
        if (!node.is_leaf() && !outer) {
            List<AnvilPlan.Node> inside = node.leaves().stream().filter(books::contains).toList();
            outer = inside.size() >= 2 && done.containsAll(inside);
        }
        if (outer) out.add(node);
        if (node.is_leaf()) return;
        collect(node.target, books, done, outer, out);
        collect(node.sacrifice, books, done, outer, out);
    }

    /** Whether this node belongs to a finished group. */
    public boolean finished(AnvilPlan.Node node) {
        return this.finished.contains(node);
    }

    /** Whether clicking this node ticks a box. */
    public boolean has_box(AnvilPlan.Node node) {
        return this.entries.containsKey(node);
    }

    public boolean click(AnvilPlan.Node node, MouseButtonEvent click) {
        Entry entry = this.entries.get(node);
        return entry != null && CheckBox.click(click, this.profile, entry.row(), this::refresh);
    }

    /** Grays a node's slot if it is done and draws its box. {@code x, y} is the slot's corner. */
    public void draw(GuiGraphicsExtractor context, AnvilPlan.Node node, int x, int y, int size) {
        Entry entry = this.entries.get(node);
        if (this.finished(node)) {
            context.fill(x, y, x + size, y + size, InlineChecklist.FADE);
        } else if (entry != null && entry.row().done()) {
            InlineChecklist.tint_book(context, x + (size - 16) / 2, y + (size - 16) / 2);
        }
        if (entry == null) return;
        CheckBox box = new CheckBox(entry);
        box.moveTo(x + (size - CheckBox.SIZE + 1) / 2, y + (size - CheckBox.SIZE + 1) / 2);
        box.draw(context, 0, 0, 0, 0);
    }
}
