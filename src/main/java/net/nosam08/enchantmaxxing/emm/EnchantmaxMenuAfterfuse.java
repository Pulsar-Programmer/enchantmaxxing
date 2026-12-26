package net.nosam08.enchantmaxxing.emm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.config.CurseOrderOptions;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseCell;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseGroup;
import net.nosam08.enchantmaxxing.emm.afterfuse.AfterfuseSelection;
import net.nosam08.enchantmaxxing.emm.component_data.AfterfuseButton;
import net.nosam08.enchantmaxxing.emm.component_data.BucketGroupScroller;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;
import net.nosam08.enchantmaxxing.ui.BoxComponent;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The Enchantmax menu with Afterfuse on (the "Do Afterfuse in Menu" option).
 *
 * <p>Each group of linked enchantments is a grid: one column per bucket, and one button per enchantment that
 * stretches across every bucket it belongs to, so it is shown and picked once. Picks are tracked per
 * enchantment, so moving to another bucket keeps whatever the two buckets share. Enchantments that would
 * replace a current pick are dimmed, and clicking one swaps it in. The strip above each grid lights the
 * buckets the current picks still fit. Interchangeable enchantments, of which only one can be picked, share
 * one box. Everything in one group sits together in a well; the enchantments
 * below the wells conflict with nothing. See {@link net.nosam08.enchantmaxxing.emm.afterfuse.Afterfuse} for
 * the layout, including the rare groups where a button has to be drawn in several linked pieces.
 *
 * <p>Everything else (level picking, Apply, profiles) is inherited from {@link EnchantmaxMenu}.
 */
public class EnchantmaxMenuAfterfuse extends EnchantmaxMenu {

    /** Space between two columns; a thin line is drawn in the middle of it. */
    private static final int GAP = 5;
    /** Narrowest a column may be. */
    private static final int MIN_COLUMN = 26;
    /** Button margins on each side, as {@link EnchantmaxMenu#enchant_level_select} sets them. */
    private static final int BUTTON_MARGIN = 3;
    private static final int ROW_HEIGHT = 20;

    /** Pixels the wheel moves per notch, a little over one row. */
    private static final int SCROLL_STEP = 30;
    private static final int SCROLLBAR = 4;

    private static final int LINKED_OUTLINE = 0xFFB088FF;
    private static final int COLUMN_LIT = 0xFF55FF55;
    private static final int COLUMN_FREE = 0xFF8A8A8A;
    private static final int COLUMN_OUT = 0xFF202020;
    private static final int GRID_LINE = 0x40FFFFFF;

    /** Space inside the box around a choice, and between its lines. */
    private static final int CHOICE_PADDING = 2;
    /** A choice inside a grid is given room to fit on this many lines. */
    private static final int CHOICE_LINES = 3;
    private static final Surface CHOICE_BOX = Surface.outline(0xFF6A6A6A).and((context, box) -> context.fill(
        box.x() + 1, box.y() + 1, box.x() + box.width() - 1, box.y() + box.height() - 1, 0xFF2A2A2A));

    private final EnchantmaxBuilder.AfterfusePlan plan;
    private final AfterfuseSelection<Enchantment> selection;

    /** One per enchantment, holding every button that stands for it. */
    private final Map<Enchantment, Slot> slots = new HashMap<>();
    /** The column strips above each grid, per group. */
    private final List<List<BoxComponent>> strips = new ArrayList<>();
    /** The enchantment whose level rows are open. */
    private Slot open;

    /** An enchantment and its buttons: one, or several when it is split. The first one holds the pick. */
    private static final class Slot {
        final Holder<Enchantment> holder;
        final int base_level;
        final List<Piece> pieces = new ArrayList<>();

        Slot(Holder<Enchantment> holder, int base_level) {
            this.holder = holder;
            this.base_level = base_level;
        }

        AfterfuseButton button() {
            return pieces.get(0).button;
        }
    }

    /** One button and its level row, which take turns filling {@code width}. */
    private record Piece(AfterfuseButton button, ParentUIComponent level_row, int width) {
        void show_levels(boolean show) {
            button.active(!show);
            button.horizontalSizing(Sizing.fixed(show ? 0 : width));
            button.margins(show ? Insets.none() : Insets.horizontal(BUTTON_MARGIN));
            level_row.horizontalSizing(show ? Sizing.content() : Sizing.fixed(0));
        }
    }

    public EnchantmaxMenuAfterfuse(ItemStack item, EnchantmaxBuilder.AfterfusePlan plan) {
        super(item, new ArrayList<>());
        this.plan = plan;
        this.selection = new AfterfuseSelection<>(plan.incompatible());
    }

    // ------------------------------------------------------------------ building

    @Override
    public ArrayList<UIComponent> buttons() {
        slots.clear();
        strips.clear();
        open = null;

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

    /** The width one enchantment needs for its button (at any level) and, when levels are picked by hand, its level row. */
    private static int button_width(Enchantment e, Registry<Enchantment> reg, Map<?, Integer> levels) {
        Font font = Minecraft.getInstance().font;
        var holder = reg.wrapAsHolder(e);
        int base = base_level(reg, levels, e);
        int need = 0;
        int row = 0;
        ///The level on the item can be above the usual max, and its button still has to fit.
        for (int lvl = base; lvl <= Math.max(base, holder.value().getMaxLevel()); lvl++) {
            need = Math.max(need, EnchantmentButton.widthFor(holder, lvl));
            row += font.width(Component.translatable("enchantment.level." + lvl)) + 8;
        }
        if (EnchantifyClient.CONFIG.toggle_max_level) row = 0;
        return Math.max(need, row) + 2 * BUTTON_MARGIN;
    }

    /** The widest button in a cell; a choice gives all of its buttons this much. */
    private static int unit_width(AfterfuseCell<Enchantment> cell, Registry<Enchantment> reg, Map<?, Integer> levels) {
        return cell.items().stream().mapToInt(e -> button_width(e, reg, levels)).max().orElse(MIN_COLUMN);
    }

    /**
     * The narrowest column that fits every cell, widened where there is room on screen so that choices take
     * a few short lines instead of one tall stack.
     */
    private int column_width(AfterfuseGroup<Enchantment> group, Registry<Enchantment> reg, Map<?, Integer> levels) {
        int k = group.columnCount();
        int least = MIN_COLUMN;
        int roomy = MIN_COLUMN;
        for (var cell : group.cells()) {
            int unit = unit_width(cell, reg, levels);
            int count = cell.items().size();
            int per_line = k == 1 && !group.overflow() ? count : Math.ceilDiv(count, CHOICE_LINES);
            int padding = cell.choice() ? 2 * CHOICE_PADDING : 0;
            least = Math.max(least, per_column(unit + padding, cell.span()));
            roomy = Math.max(roomy, per_column(unit * per_line + padding, cell.span()));
        }
        int on_screen = ((int) (0.85 * width) - 5 - GAP * (k - 1)) / k;
        return Math.max(least, Math.min(roomy, on_screen));
    }

    private static int per_column(int width, int span) {
        return Math.ceilDiv(width - GAP * (span - 1), span);
    }

    private static int base_level(Registry<Enchantment> reg, Map<?, Integer> levels, Enchantment e) {
        Integer level = levels.get(reg.getKey(e));
        return level == null ? 0 : level;
    }

    private static int cell_width(int column_width, int span) {
        return span * column_width + (span - 1) * GAP;
    }

    /** One group's grid, in the same horizontal scroller the direct menu uses; linked groups sit in a well. */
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

        Map<AfterfuseCell<Enchantment>, UIComponent> built = new HashMap<>();
        for (var cell : group.cells()) {
            built.put(cell, cell_component(cell, k > 1 || group.overflow(), bg_index, width, reg, levels));
        }

        for (int r : row_order(group, reg)) {
            List<AfterfuseCell<Enchantment>> in_row = new ArrayList<>();
            for (var cell : group.cells()) if (cell.row() == r) in_row.add(cell);
            in_row.sort((a, b) -> Integer.compare(a.start(), b.start()));

            var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            row.verticalAlignment(VerticalAlignment.CENTER);
            int height = in_row.stream().mapToInt(cell -> cell_height(cell, width, reg, levels)).max().orElse(ROW_HEIGHT);
            int col = 0;
            int next = 0;
            while (col < k) {
                if (next < in_row.size() && in_row.get(next).start() == col) {
                    var cell = in_row.get(next++);
                    row.child(built.get(cell));
                    col = cell.end() + 1;
                } else {
                    row.child(new BoxComponent(Sizing.fixed(width), Sizing.fixed(height)).color(Color.ofArgb(0)));
                    col++;
                }
                if (col < k) row.child(grid_line(height));
            }
            row.margins(Insets.bottom(2));
            grid.child(row);
        }

        var h_scroll = BucketGroupScroller.<UIComponent>bucket_group_scroller(grid);
        horizontal_scrollers.add(h_scroll);

        h_scroll
            .verticalAlignment(VerticalAlignment.CENTER)
            .horizontalAlignment(HorizontalAlignment.CENTER);
        if (group.single()) {
            return h_scroll.scrollbarThiccness(0).margins(Insets.bottom(2));
        }

        ///Leave the scrollbar its own strip below the last row.
        grid.margins(Insets.bottom(SCROLLBAR));
        h_scroll.scrollbar(ScrollContainer.Scrollbar.vanilla()).scrollbarThiccness(SCROLLBAR);
        return UIContainers.verticalFlow(Sizing.content(), Sizing.content())
            .child(h_scroll)
            .surface(Surface.PANEL_INSET_GRAY)
            .padding(Insets.of(4))
            .margins(Insets.of(0, 6, 2, 2));
    }

    /** Top to bottom, with rows holding a curse at the end Curse Order asks for. */
    private static List<Integer> row_order(AfterfuseGroup<Enchantment> group, Registry<Enchantment> reg) {
        List<Integer> rows = new ArrayList<>();
        for (int r = 0; r < group.rowCount(); r++) rows.add(r);
        var order = EnchantifyClient.CONFIG.curse_order;
        if (order != CurseOrderOptions.TOP && order != CurseOrderOptions.BOTTOM) return rows;

        Set<Integer> cursed = new HashSet<>();
        for (var cell : group.cells()) {
            if (cell.items().stream().allMatch(e -> reg.wrapAsHolder(e).is(EnchantmentTags.CURSE))) cursed.add(cell.row());
        }
        rows.sort(Comparator.comparing(r -> cursed.contains(r) == (order == CurseOrderOptions.BOTTOM)));
        return rows;
    }

    private static UIComponent grid_line(int height) {
        int left = (GAP - 1) / 2;
        return new BoxComponent(Sizing.fixed(1), Sizing.fixed(height))
            .color(Color.ofArgb(GRID_LINE))
            .margins(Insets.of(0, 0, left, GAP - 1 - left));
    }

    /** How many of a choice's buttons fit on a line. */
    private static int per_line(AfterfuseCell<Enchantment> cell, int column_width, Registry<Enchantment> reg, Map<?, Integer> levels) {
        int room = cell_width(column_width, cell.span()) - 2 * CHOICE_PADDING;
        return Math.clamp(room / unit_width(cell, reg, levels), 1, cell.items().size());
    }

    private static int cell_height(AfterfuseCell<Enchantment> cell, int column_width, Registry<Enchantment> reg, Map<?, Integer> levels) {
        if (!cell.choice()) return ROW_HEIGHT;
        int lines = Math.ceilDiv(cell.items().size(), per_line(cell, column_width, reg, levels));
        return lines * (ROW_HEIGHT + CHOICE_PADDING) + CHOICE_PADDING;
    }

    /**
     * A cell: a button for its enchantment, or lines of buttons for a choice, outlined when the cell is
     * split. {@code boxed} draws a box around a choice; a choice that fills its whole well needs none.
     */
    private UIComponent cell_component(AfterfuseCell<Enchantment> cell, boolean boxed, int bg_index, int column_width, Registry<Enchantment> reg, Map<?, Integer> levels) {
        int width = cell_width(column_width, cell.span());
        var box = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fixed(cell_height(cell, column_width, reg, levels)));
        box.horizontalAlignment(HorizontalAlignment.CENTER);
        box.verticalAlignment(VerticalAlignment.CENTER);
        Surface surface = cell.choice() && boxed ? CHOICE_BOX : Surface.BLANK;
        box.surface(cell.split() ? surface.and(Surface.outline(LINKED_OUTLINE)) : surface);

        if (!cell.choice()) {
            box.child(slot_component(cell.items().get(0), cell, bg_index, width, reg, levels));
            return box;
        }
        int per_line = per_line(cell, column_width, reg, levels);
        int each = (width - 2 * CHOICE_PADDING) / per_line;
        for (int from = 0; from < cell.items().size(); from += per_line) {
            var line = UIContainers.horizontalFlow(Sizing.content(), Sizing.fixed(ROW_HEIGHT));
            for (var e : cell.items().subList(from, Math.min(from + per_line, cell.items().size()))) {
                line.child(slot_component(e, cell, bg_index, each, reg, levels));
            }
            line.margins(Insets.vertical(CHOICE_PADDING / 2));
            box.child(line);
        }
        return box;
    }

    /** One enchantment's button and level row, sharing a fixed width. */
    private UIComponent slot_component(Enchantment e, AfterfuseCell<Enchantment> cell, int bg_index, int width, Registry<Enchantment> reg, Map<?, Integer> levels) {
        var box = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(ROW_HEIGHT));
        box.horizontalAlignment(HorizontalAlignment.CENTER);
        box.verticalAlignment(VerticalAlignment.CENTER);
        int base = base_level(reg, levels, e);
        var slot = slots.computeIfAbsent(e, x -> new Slot(reg.wrapAsHolder(x), base));
        var head = (ParentUIComponent) enchant_level_select(base, slot.holder, cell.start(), bg_index);
        var piece = new Piece((AfterfuseButton) head.children().get(0), (ParentUIComponent) head.children().get(1), width - 2 * BUTTON_MARGIN);
        piece.show_levels(false);
        slot.pieces.add(piece);
        box.child(head);
        return box;
    }

    @Override
    protected EnchantmentButton enchant_button(Component name, Holder<Enchantment> enchantment, int level, Consumer<ButtonComponent> on_press, int b_index, int bg_index) {
        return new AfterfuseButton(name, enchantment, level, on_press, b_index, bg_index);
    }

    @Override
    public Holder<Enchantment> hovered_enchantment() {
        for (var slot : slots.values()) {
            for (var piece : slot.pieces) if (piece.button.hovered()) return slot.holder;
        }
        return null;
    }

    // ------------------------------------------------------------------ scrolling

    /**
     * The wheel moves the page from anywhere on the screen. Sideways swipes, Shift and the wheel, or the
     * wheel alone when the whole page already fits, move the group level with the mouse.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        var page = page_scroller();
        if (page == null) return false;
        boolean swipe = Math.abs(horizontalAmount) > Math.abs(verticalAmount);
        double pixels = -(swipe ? horizontalAmount : verticalAmount) * SCROLL_STEP;

        if (!swipe && !EnchantifyClient.hasShiftDown() && page.canScroll()) {
            page.scrollBy(pixels);
            return true;
        }
        if (mouseY < page.y() || mouseY >= page.y() + page.height()) return true;
        for (var group : horizontal_scrollers) {
            if (mouseY >= group.y() && mouseY < group.y() + group.height()) group.scrollBy(pixels);
        }
        return true;
    }

    /** The scroller holding every group. */
    private ScrollContainer<?> page_scroller() {
        if (horizontal_scrollers.isEmpty()) return null;
        for (var p = horizontal_scrollers.get(0).parent(); p != null; p = p.parent()) {
            if (p instanceof ScrollContainer<?> scroller) return scroller;
        }
        return null;
    }

    // ------------------------------------------------------------------ picking

    @Override
    public void on_enchant_click(ButtonComponent b, UIComponent horizontal) {
        if (((ParentUIComponent) horizontal).children().isEmpty()) return; // Already above the max level.
        close_levels();
        super.on_enchant_click(b, horizontal);
        if (EnchantifyClient.CONFIG.toggle_max_level) return;
        ///Every piece hands its cell to the level row until a level is chosen on any of them.
        open = slots.get(((EnchantmentButton) b).enchantment.value());
        for (var piece : open.pieces) piece.show_levels(true);
    }

    @Override
    public void on_level_select(ButtonComponent lvl_btn, int level, int reg_level, Holder<Enchantment> ench) {
        close_levels();
        var slot = slots.get(ench.value());
        selected_level_button = slot.button();
        super.on_level_select(lvl_btn, level, reg_level, ench);
        for (var piece : slot.pieces) {
            if (piece.button != slot.button()) piece.button.copyState(slot.button());
        }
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
            selected_level_button = slot.button();
            ((ButtonComponent) slot.pieces.get(0).level_row.children().get(0)).onPress();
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

    private void close_levels() {
        if (open == null) return;
        for (var piece : open.pieces) piece.show_levels(false);
        open = null;
    }

    // ------------------------------------------------------------------ showing state

    /** Dims what a pick would replace, and lights the buckets the picks fit. */
    private void refresh() {
        for (var entry : slots.entrySet()) {
            List<Component> replaces = new ArrayList<>();
            for (var conflict : selection.conflictsWith(entry.getKey())) {
                var other = slots.get(conflict);
                if (other != null) replaces.add(enchantment_text(other.holder, selection.picks().get(conflict)));
            }
            for (var piece : entry.getValue().pieces) piece.button.replaces(replaces);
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
