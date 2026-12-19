package net.nosam08.enchantmaxxing.emm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseCell;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseGroup;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseSelection;
import net.nosam08.enchantmaxxing.emm.component_data.BucketGroupScroller;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;
import net.nosam08.enchantmaxxing.ui.BoxComponent;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The Enchantmax menu with Afterfuse on (the "Do Afterfuse in Menu" option).
 *
 * <p>Each group of linked enchantments is a grid: one column per bucket, and one button per enchantment that
 * stretches across every bucket it belongs to, so it is shown and picked once. Picks are tracked per
 * enchantment, so moving to another bucket keeps whatever the two buckets share. Enchantments that would
 * replace a current pick are shown greyed, and clicking one swaps it in. The strip above each grid lights the
 * buckets the current picks still fit. See {@link net.nosam08.enchantmaxxing.emm.afterfuse.Afterfuse} for the
 * layout, including the rare groups where a button has to be drawn in two linked pieces.
 *
 * <p>Everything else (level picking, Apply, profiles) is inherited from {@link EnchantmaxMenu}.
 */
public class EnchantmaxMenuAfterfuse extends EnchantmaxMenu {

    /** Space between two columns; a thin line is drawn in the middle of it. */
    private static final int GAP = 5;
    /** Narrowest a column may be. */
    private static final int MIN_COLUMN = 40;
    /** Button margins on each side, as {@link EnchantmaxMenu#enchant_level_select} sets them. */
    private static final int BUTTON_MARGIN = 3;
    private static final int ROW_HEIGHT = 20;

    private static final int GREYED = 0x6E6E6E;
    private static final int LINKED_OUTLINE = 0xFFB088FF;
    private static final int COLUMN_LIT = 0xFF55FF55;
    private static final int COLUMN_FREE = 0xFF707070;
    private static final int COLUMN_OUT = 0xFF3A3A3A;
    private static final int GRID_LINE = 0x40FFFFFF;

    private final EnchantmaxBuilder.AfterfusePlan plan;
    private final AfterfuseSelection<Enchantment> selection;

    /** One per enchantment: its real button, kept so picks, greying and dropping work by enchantment. */
    private final Map<Enchantment, Slot> slots = new HashMap<>();
    /** Extra pieces of a split enchantment's button; each mirrors the real one. */
    private final List<Mirror> mirrors = new ArrayList<>();
    /** The column strips above each grid, per group. */
    private final List<List<BoxComponent>> strips = new ArrayList<>();
    /** The button whose level row is open, collapsed to give the levels its cell's width. */
    private EnchantmentButton open_button;

    private static final class Slot {
        final Holder<Enchantment> holder;
        final EnchantmentButton button;
        final ParentUIComponent level_row;
        final int base_level;
        final int width;
        final List<Component> tooltip;

        Slot(Holder<Enchantment> holder, EnchantmentButton button, ParentUIComponent level_row, int base_level, int width) {
            this.holder = holder;
            this.button = button;
            this.level_row = level_row;
            this.base_level = base_level;
            this.width = width;
            this.tooltip = button.tooltip();
        }
    }

    private record Mirror(ButtonComponent button, Slot of) {}

    public EnchantmaxMenuAfterfuse(ItemStack item, EnchantmaxBuilder.AfterfusePlan plan) {
        super(item, new ArrayList<>());
        this.plan = plan;
        this.selection = new AfterfuseSelection<>(plan.incompatible());
    }

    // ------------------------------------------------------------------ building

    @Override
    public ArrayList<UIComponent> buttons() {
        slots.clear();
        mirrors.clear();
        strips.clear();

        var reg = EnchantmaxBuilder.all_enchantments();
        var levels = EnchantmaxBuilder.levels_map(item);
        var groups = plan.groups();

        ///Free enchantments share one column width so they line up under each other.
        int single_width = MIN_COLUMN;
        for (var group : groups) {
            if (group.single()) single_width = Math.max(single_width, column_width(group, reg, levels));
        }

        ArrayList<UIComponent> out = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            var group = groups.get(i);
            int width = group.single() ? single_width : column_width(group, reg, levels);
            out.add(group_component(group, i, width, reg, levels));
        }
        refresh();
        return out;
    }

    /** The narrowest column that fits every cell's name (at any level) and its row of level buttons. */
    private int column_width(AfterfuseGroup<Enchantment> group, Registry<Enchantment> reg, Map<?, Integer> levels) {
        Font font = Minecraft.getInstance().font;
        int width = MIN_COLUMN;
        for (var cell : group.cells()) {
            var holder = reg.wrapAsHolder(cell.item());
            int base = base_level(reg, levels, cell.item());
            int need = 0;
            int row = 0;
            for (int lvl = base; lvl <= holder.value().getMaxLevel(); lvl++) {
                need = Math.max(need, font.width(enchantment_text(holder, lvl)) + 8);
                row += font.width(Component.translatable("enchantment.level." + lvl)) + 8;
            }
            need = Math.max(need, row) + 2 * BUTTON_MARGIN;
            int per_column = (need - GAP * (cell.span() - 1) + cell.span() - 1) / cell.span();
            width = Math.max(width, per_column);
        }
        return width;
    }

    private static int base_level(Registry<Enchantment> reg, Map<?, Integer> levels, Enchantment e) {
        Integer level = levels.get(reg.getKey(e));
        return level == null ? 0 : level;
    }

    private static int cell_width(int column_width, int span) {
        return span * column_width + (span - 1) * GAP;
    }

    /** One group's grid, in the same horizontal scroller the direct menu uses. */
    private UIComponent group_component(AfterfuseGroup<Enchantment> group, int bg_index, int width, Registry<Enchantment> reg, Map<?, Integer> levels) {
        int k = group.columnCount();
        var grid = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        grid.horizontalAlignment(HorizontalAlignment.LEFT);

        ///The strip: one bar per bucket, lit while the current picks fit in it.
        List<BoxComponent> strip = new ArrayList<>();
        if (k > 1 && !group.overflow()) {
            var header = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            for (int c = 0; c < k; c++) {
                var bar = new BoxComponent(Sizing.fixed(width), Sizing.fixed(2));
                bar.color(Color.ofArgb(COLUMN_FREE));
                strip.add(bar);
                header.child(bar);
                if (c < k - 1) header.child(new BoxComponent(Sizing.fixed(GAP), Sizing.fixed(2)).color(Color.ofArgb(0)));
            }
            header.margins(Insets.bottom(3));
            grid.child(header);
        }
        strips.add(strip);

        ///Build every real button before any linked copy: a copy can sit on a higher row than its original.
        Map<AfterfuseCell<Enchantment>, UIComponent> built = new HashMap<>();
        for (var cell : group.cells()) {
            if (cell.primary()) built.put(cell, cell_component(cell, bg_index, width, reg, levels));
        }
        for (var cell : group.cells()) {
            if (!cell.primary()) built.put(cell, cell_component(cell, bg_index, width, reg, levels));
        }

        for (int r = 0; r < group.rowCount(); r++) {
            List<AfterfuseCell<Enchantment>> in_row = new ArrayList<>();
            for (var cell : group.cells()) if (cell.row() == r) in_row.add(cell);
            in_row.sort((a, b) -> Integer.compare(a.start(), b.start()));

            var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            row.verticalAlignment(VerticalAlignment.CENTER);
            int col = 0;
            int next = 0;
            while (col < k) {
                if (next < in_row.size() && in_row.get(next).start() == col) {
                    var cell = in_row.get(next++);
                    row.child(built.get(cell));
                    col = cell.end() + 1;
                } else {
                    row.child(new BoxComponent(Sizing.fixed(width), Sizing.fixed(ROW_HEIGHT)).color(Color.ofArgb(0)));
                    col++;
                }
                if (col < k) row.child(grid_line());
            }
            row.margins(Insets.bottom(2));
            grid.child(row);
        }

        var h_scroll = BucketGroupScroller.<UIComponent>bucket_group_scroller(grid);
        horizontal_scrollers.add(h_scroll);

        return h_scroll
            .scrollbarThiccness(0)
            .verticalAlignment(VerticalAlignment.CENTER)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .margins(Insets.bottom(group.single() ? 2 : 8));
    }

    private static UIComponent grid_line() {
        int left = (GAP - 1) / 2;
        return new BoxComponent(Sizing.fixed(1), Sizing.fixed(ROW_HEIGHT))
            .color(Color.ofArgb(GRID_LINE))
            .margins(Insets.of(0, 0, left, GAP - 1 - left));
    }

    /** A cell: the enchantment's real button (first piece) or a linked copy of it (later pieces). */
    private UIComponent cell_component(AfterfuseCell<Enchantment> cell, int bg_index, int column_width, Registry<Enchantment> reg, Map<?, Integer> levels) {
        int width = cell_width(column_width, cell.span());
        var box = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(ROW_HEIGHT));
        box.horizontalAlignment(HorizontalAlignment.CENTER);
        box.verticalAlignment(VerticalAlignment.CENTER);
        if (cell.split()) {
            box.surface(Surface.outline(LINKED_OUTLINE));
        }

        var e = cell.item();
        if (cell.primary()) {
            var holder = reg.wrapAsHolder(e);
            int base = base_level(reg, levels, e);
            var head = (ParentUIComponent) enchant_level_select(base, holder, cell.start(), bg_index);
            var button = (EnchantmentButton) head.children().get(0);
            var level_row = (ParentUIComponent) head.children().get(1);
            int button_width = width - 2 * BUTTON_MARGIN;
            button.horizontalSizing(Sizing.fixed(button_width));
            if (cell.split()) {
                button.tooltip(Component.translatable("option.enchantify.afterfuse.linked"));
            }
            slots.put(e, new Slot(holder, button, level_row, base, button_width));
            box.child(head);
        } else {
            var slot = slots.get(e);
            var mirror = UIComponents.button(slot.button.getMessage(), b -> on_enchant_click(slot.button, slot.level_row));
            mirror.horizontalSizing(Sizing.fixed(width - 2 * BUTTON_MARGIN));
            mirror.margins(Insets.horizontal(BUTTON_MARGIN));
            mirror.tooltip(Component.translatable("option.enchantify.afterfuse.linked"));
            mirrors.add(new Mirror(mirror, slot));
            box.child(mirror);
        }
        return box;
    }

    // ------------------------------------------------------------------ picking

    @Override
    public void on_enchant_click(ButtonComponent b, UIComponent horizontal) {
        restore_open_button();
        super.on_enchant_click(b, horizontal);
        ///If the level row opened, hand the whole cell to it until a level is chosen.
        if (horizontal.horizontalSizing().isContent() && b instanceof EnchantmentButton button) {
            open_button = button;
            button.horizontalSizing(Sizing.fixed(0));
            button.margins(Insets.none());
        }
    }

    @Override
    public void on_level_select(ButtonComponent lvl_btn, int level, int reg_level, Holder<Enchantment> ench) {
        restore_open_button();
        super.on_level_select(lvl_btn, level, reg_level, ench);
        refresh();
    }

    /** Picks per enchantment: keeps everything that still fits, drops only what conflicts. */
    @Override
    public void register_enchantment(Holder<Enchantment> ench, int level) {
        var button = selected_level_button;
        var dropped = selection.pick(ench.value(), level);
        legacy_put(ench, level, button);

        for (Enchantment conflict : dropped) {
            var slot = slots.get(conflict);
            if (slot == null) continue;
            ///Press its base-level button, exactly as choosing that level by hand would.
            selected_level_button = slot.button;
            ((ButtonComponent) slot.level_row.children().get(0)).onPress();
        }
        selected_level_button = button;
    }

    @Override
    public void unregister_enchantment(Holder<Enchantment> ench, int level) {
        selection.unpick(ench.value());
        for (var group : selected_enchantments.values()) {
            group.getB().remove(ench);
        }
    }

    /**
     * Keeps {@code selected_enchantments} in the shape Apply and the profiles read. Picks are grouped by
     * group index; the bucket index no longer matters, since a pick isn't tied to one bucket.
     */
    private void legacy_put(Holder<Enchantment> ench, int level, EnchantmentButton button) {
        for (var group : selected_enchantments.values()) {
            group.getB().remove(ench);
        }
        var group = selected_enchantments.get(button.bg_index);
        if (group == null) {
            group = new Tuple<>(0, new HashMap<>());
            selected_enchantments.put(button.bg_index, group);
        }
        group.getB().put(ench, new Tuple<>(level, button));
    }

    private void restore_open_button() {
        if (open_button == null) return;
        for (var slot : slots.values()) {
            if (slot.button == open_button) {
                open_button.horizontalSizing(Sizing.fixed(slot.width));
                open_button.margins(Insets.horizontal(BUTTON_MARGIN));
            }
        }
        open_button = null;
    }

    // ------------------------------------------------------------------ showing state

    /** Greys what a pick would replace, syncs linked pieces, and lights the buckets the picks fit. */
    private void refresh() {
        for (var entry : slots.entrySet()) {
            var e = entry.getKey();
            var slot = entry.getValue();
            if (selection.isPicked(e) || slot.button == open_button) continue;
            if (selection.blocked(e)) {
                slot.button.setMessage(enchantment_text(slot.holder, slot.base_level).copy().withColor(GREYED));
                List<Component> tip = new ArrayList<>();
                tip.add(Component.translatable("option.enchantify.afterfuse.replaces"));
                for (var conflict : selection.conflictsWith(e)) {
                    var other = slots.get(conflict);
                    if (other != null) tip.add(enchantment_text(other.holder, selection.picks().get(conflict)));
                }
                slot.button.tooltip(tip);
            } else {
                slot.button.setMessage(enchantment_text(slot.holder, slot.base_level));
                slot.button.tooltip(slot.tooltip);
            }
        }

        for (var mirror : mirrors) {
            mirror.button().setMessage(mirror.of().button.getMessage());
        }

        var picked = selection.picks().keySet();
        var groups = plan.groups();
        for (int i = 0; i < groups.size() && i < strips.size(); i++) {
            var strip = strips.get(i);
            if (strip.isEmpty()) continue;
            var group = groups.get(i);
            boolean any = group.items().stream().anyMatch(picked::contains);
            boolean[] active = group.activeColumns(picked);
            for (int c = 0; c < strip.size(); c++) {
                int color = !any ? COLUMN_FREE : active[c] ? COLUMN_LIT : COLUMN_OUT;
                strip.get(c).color(Color.ofArgb(color));
            }
        }
    }
}
