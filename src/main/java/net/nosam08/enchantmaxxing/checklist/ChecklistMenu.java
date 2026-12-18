package net.nosam08.enchantmaxxing.checklist;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.ChatFormatting;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.aom.AnvilMenu;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The Enchantment Checklist screen (issue #106, key P): one row per enchantment the active tasks
 * still need, with the next thing to get from the enchanting table starred on top.
 *
 * Left-click a row (or Space / Enter) to tick "I have it", right-click (or V) for "a villager sells
 * it". Books in the inventory, chests and villager trades tick themselves off. The panel is rebuilt
 * in place after every change, so the scroll position and keyboard selection survive.
 */
public class ChecklistMenu extends BaseUIScreen<FlowLayout> {

    // Palette, matching the rest of the mod's screens.
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8A8A8A;
    private static final int DONE_GRAY = 0xFF9A9A9A;
    private static final int GREEN = 0xFF55FF55;
    private static final int YELLOW = 0xFFFFFF55;
    private static final int GOLD = 0xFFFFAA00;
    private static final int RED = 0xFFFF5555;
    private static final int LINK_HOVER = 0xFF40FF40;

    /** How many gear icons a row shows before collapsing the rest into "+N". */
    private static final int MAX_ITEMS = 4;
    /** Width of the header's progress bar, in pixels. */
    private static final int BAR_WIDTH = 120;
    /** Ticks between checks for books that arrived or left while the screen is open. */
    private static final int REFRESH_TICKS = 20;

    /** Header contents (title, progress, toggles); rebuilt on every refresh. */
    private FlowLayout header;
    /** The scrolled list of rows; its children are rebuilt on every refresh, the scroller is kept. */
    private FlowLayout list;
    private ScrollContainer<FlowLayout> scroller;

    /** The rows currently shown (done rows dropped when hiding them), in screen order. */
    private final List<Entry> visible = new ArrayList<>();
    /** The row components, parallel to {@link #visible}. */
    private final List<UIComponent> row_components = new ArrayList<>();
    /** Index into {@link #visible} of the keyboard-selected row, or -1. Follows the mouse too. */
    private int selected = -1;

    /** Whether "Reset" was clicked once and is waiting for the confirming second click. */
    private boolean reset_armed = false;
    /** What the list looked like at the last rebuild, to skip rebuilding when nothing changed. */
    private String signature = "";
    private int ticks = 0;

    /** Creates the screen; the caller opens it with {@code setScreen}. */
    public static ChecklistMenu open() {
        return new ChecklistMenu();
    }

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void build(FlowLayout rootComponent) {
        rootComponent
            .surface(Surface.VANILLA_TRANSLUCENT)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .verticalAlignment(VerticalAlignment.CENTER);

        this.header = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        this.header.verticalAlignment(VerticalAlignment.CENTER);

        var divider = UIComponents.box(Sizing.fill(), Sizing.fixed(1))
            .color(Color.ofArgb(0xFF4A4A4A))
            .margins(Insets.vertical(4));

        // Right padding keeps the rows clear of the scrollbar.
        this.list = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        this.list.padding(Insets.right(6));

        this.scroller = UIContainers.verticalScroll(Sizing.fill(), Sizing.expand(), this.list)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());

        FlowLayout footer = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        footer.horizontalAlignment(HorizontalAlignment.CENTER);
        footer.child(muted("Books in your inventory, chests and villager trades tick themselves off."));
        footer.child(muted("↑↓ select  ·  Space: I have it  ·  V: villager  ·  H: hide done  ·  Esc: close")
            .margins(Insets.top(2)));
        footer.margins(Insets.top(4));

        FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(85), Sizing.fill(85));
        panel.child(this.header);
        panel.child(divider);
        panel.child(this.scroller);
        panel.child(footer);
        panel.padding(Insets.of(6));
        panel.surface(Surface.DARK_PANEL);
        panel.horizontalAlignment(HorizontalAlignment.CENTER);
        panel.verticalAlignment(VerticalAlignment.TOP);

        rootComponent.child(panel);

        this.refresh(Checklist.entries());
    }

    // ---------------------------------------------------------------- refreshing

    /** Rebuilds the header and the rows from {@code entries}, keeping the scroll position and the selected row. */
    private void refresh(List<Entry> entries) {
        String selected_id = this.selected >= 0 && this.selected < this.visible.size()
            ? this.visible.get(this.selected).id() : null;

        this.visible.clear();
        for (Entry entry : entries) {
            if (Checklist.hide_done && entry.row().done()) continue;
            this.visible.add(entry);
        }

        // Keep the selection on the same enchantment when it is still shown, else on the same slot.
        int next = -1;
        if (selected_id != null) {
            for (int i = 0; i < this.visible.size(); i++) {
                if (this.visible.get(i).id().equals(selected_id)) next = i;
            }
            if (next < 0) next = Math.min(this.selected, this.visible.size() - 1);
        }
        this.selected = next;

        this.build_header(entries);

        this.list.clearChildren();
        this.row_components.clear();
        if (entries.isEmpty()) {
            this.list.child(this.empty_state("No active tasks yet.",
                "Hover gear and press X to plan a build; its enchantments land here."));
        } else if (this.visible.isEmpty()) {
            this.list.child(this.empty_state("All " + entries.size() + " enchantments are ready.",
                "Done rows are hidden. Press H or click \"Show done\" to see them."));
        } else {
            for (int i = 0; i < this.visible.size(); i++) {
                UIComponent row = this.row(this.visible.get(i), i);
                this.row_components.add(row);
                this.list.child(row);
            }
        }

        this.signature = signature(entries);
    }

    /** Refreshes from a fresh read of the checklist. */
    private void refresh() {
        this.refresh(Checklist.entries());
    }

    /** A cheap fingerprint of what the screen shows, so the periodic check only rebuilds on a change. */
    private static String signature(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append(Checklist.hide_done).append('|');
        for (Entry e : entries) {
            Row r = e.row();
            sb.append(e.id()).append(':').append(r.need().level()).append(':').append(r.status())
                .append(':').append(r.source()).append(':').append(r.haveLevel())
                .append(':').append(r.nextUp()).append(':').append(e.items().size()).append(';');
        }
        return sb.toString();
    }

    /** Picks up books that arrive or leave the inventory while the screen is open, without fighting the user. */
    @Override
    public void tick() {
        super.tick();
        if (++this.ticks < REFRESH_TICKS) return;
        this.ticks = 0;
        List<Entry> entries = Checklist.entries();
        if (!signature(entries).equals(this.signature)) {
            this.refresh(entries);
        }
    }

    // ---------------------------------------------------------------- header

    /** Fills the header: title and progress on the left, the toggles on the right. */
    private void build_header(List<Entry> entries) {
        this.header.clearChildren();

        int total = entries.size();
        List<Row> rows = new ArrayList<>(total);
        for (Entry e : entries) rows.add(e.row());
        int done = ChecklistPlan.doneCount(rows);

        FlowLayout title_column = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        title_column.child(UIComponents.label(Component.literal("Enchantment Checklist"))
            .color(Color.ofArgb(WHITE))
            .shadow(true));

        if (total > 0) {
            FlowLayout progress = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            progress.verticalAlignment(VerticalAlignment.CENTER);
            progress.child(UIComponents.label(Component.literal(done + " of " + total + " ready"))
                .color(Color.ofArgb(done == total ? GREEN : 0xFFCCCCCC))
                .shadow(true));
            progress.child(progress_bar(done, total).margins(Insets.left(5)));
            progress.margins(Insets.top(3));
            title_column.child(progress);
        }
        this.header.child(title_column);

        // Pushes the toggles to the right edge.
        this.header.child(UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(0x00000000)));

        FlowLayout toggles = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        toggles.verticalAlignment(VerticalAlignment.CENTER);

        toggles.child(this.link(Checklist.hide_done ? "Show done" : "Hide done",
            Checklist.hide_done ? "Show enchantments that are already covered (H)" : "Hide enchantments that are already covered (H)",
            WHITE, LINK_HOVER, () -> {
                Checklist.toggle_hide_done();
                this.refresh();
            }));

        LabelComponent reset = this.link(this.reset_armed ? "Click again to reset" : "Reset",
            "Clears every tick and every remembered book (chests and villagers)",
            this.reset_armed ? RED : WHITE, RED, () -> {
                if (this.reset_armed) {
                    this.reset_armed = false;
                    Checklist.reset();
                } else {
                    this.reset_armed = true;
                }
                this.refresh();
            });
        // Moving away from an armed Reset disarms it, so a stray click later can't wipe the list.
        reset.mouseLeave().subscribe(() -> {
            if (this.reset_armed) {
                this.reset_armed = false;
                reset.text(Component.literal("Reset"));
                reset.color(Color.ofArgb(WHITE));
            }
        });
        toggles.child(reset.margins(Insets.left(8)));

        toggles.child(this.link("Anvil order (Y)", "Open the Anvil Ordering Menu", WHITE, LINK_HOVER, () -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(AnvilMenu.start());
        }).margins(Insets.left(8)));

        this.header.child(toggles);
    }

    /** A thin bar, filled green in proportion to {@code done / total}. */
    private static FlowLayout progress_bar(int done, int total) {
        int fill = total <= 0 ? 0 : Math.round(BAR_WIDTH * (done / (float) total));
        FlowLayout bar = UIContainers.horizontalFlow(Sizing.fixed(BAR_WIDTH + 2), Sizing.fixed(5));
        bar.padding(Insets.of(1));
        bar.surface((context, c) -> {
            context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF000000);
            context.fill(c.x() + 1, c.y() + 1, c.x() + c.width() - 1, c.y() + c.height() - 1, 0xFF3A3A3A);
        });
        bar.child(UIComponents.box(Sizing.fixed(fill), Sizing.fixed(3))
            .color(Color.ofArgb(done == total ? GREEN : 0xFF40C040)));
        return bar;
    }

    /** A clickable text toggle in the header: hand cursor, hover color, click sound on a left click. */
    private LabelComponent link(String text, String tooltip, int color, int hover, Runnable action) {
        LabelComponent label = UIComponents.label(Component.literal(text));
        label.color(Color.ofArgb(color));
        label.shadow(true);
        label.cursorStyle(CursorStyle.HAND);
        label.tooltip(Component.literal(tooltip));
        label.mouseEnter().subscribe(() -> label.color(Color.ofArgb(hover)));
        label.mouseLeave().subscribe(() -> label.color(Color.ofArgb(color)));
        label.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
            this.click_sound();
            action.run();
            return true;
        });
        return label;
    }

    // ---------------------------------------------------------------- rows

    /** One checklist row: status, book, name, the gear that needs it, and where the book is. */
    private UIComponent row(Entry entry, int index) {
        Row row = entry.row();
        boolean done = row.done();
        List<Component> tooltip = row_tooltip(entry);

        FlowLayout flow = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        flow.verticalAlignment(VerticalAlignment.CENTER);
        flow.padding(Insets.both(3, 1));
        flow.margins(Insets.bottom(1));
        flow.cursorStyle(CursorStyle.HAND);
        flow.tooltip(tooltip);

        // Hover and keyboard selection both light the row; the "next up" row gets a faint gold wash.
        flow.surface((context, c) -> {
            int x0 = c.x(), y0 = c.y(), x1 = c.x() + c.width(), y1 = c.y() + c.height();
            if (row.nextUp()) context.fill(x0, y0, x1, y1, 0x22FFAA00);
            if (c.hovered() || index == this.selected) context.fill(x0, y0, x1, y1, 0x30FFFFFF);
            if (index == this.selected) {
                context.fill(x0, y0, x1, y0 + 1, 0x80FFFFFF);
                context.fill(x0, y1 - 1, x1, y1, 0x80FFFFFF);
            }
        });

        // Star column: always reserves its width so the glyphs line up.
        LabelComponent star = UIComponents.label(Component.literal(row.nextUp() ? "★" : " "));
        star.color(Color.ofArgb(GOLD));
        star.shadow(true);
        star.horizontalSizing(Sizing.fixed(9));
        if (row.nextUp()) {
            List<Component> star_tip = new ArrayList<>();
            star_tip.add(Component.literal("Get this next at the enchanting table").withColor(GOLD & 0xFFFFFF));
            star_tip.addAll(tooltip);
            star.tooltip(star_tip);
        } else {
            star.tooltip(tooltip);
        }
        flow.child(hand(star));

        LabelComponent glyph = UIComponents.label(Component.literal(switch (row.status()) {
            case READY -> "☑";
            case PARTIAL -> "◐";
            case NEEDED -> "☐";
        }));
        glyph.color(Color.ofArgb(switch (row.status()) {
            case READY -> GREEN;
            case PARTIAL -> YELLOW;
            case NEEDED -> WHITE;
        }));
        glyph.shadow(true);
        glyph.horizontalSizing(Sizing.fixed(10));
        glyph.tooltip(tooltip);
        flow.child(hand(glyph));

        flow.child(hand(UIComponents.item(book(entry.enchantment(), row.need().level()))
            .setTooltipFromStack(true)
            .margins(Insets.horizontal(3))));

        MutableComponent name = Component.literal(
            Enchantment.getFullname(entry.enchantment(), row.need().level()).getString());
        if (done) name = name.withStyle(ChatFormatting.STRIKETHROUGH);
        LabelComponent name_label = UIComponents.label(name);
        name_label.color(Color.ofArgb(done ? DONE_GRAY : WHITE));
        name_label.shadow(true);
        name_label.tooltip(tooltip);
        flow.child(hand(name_label));

        // Pushes the gear icons and the source tag to the right edge.
        flow.child(UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(0x00000000)));

        FlowLayout items = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        items.verticalAlignment(VerticalAlignment.CENTER);
        List<ItemStack> gear = entry.items();
        for (int i = 0; i < Math.min(MAX_ITEMS, gear.size()); i++) {
            items.child(hand(UIComponents.item(gear.get(i))
                .setTooltipFromStack(true)
                .margins(Insets.horizontal(1))));
        }
        if (gear.size() > MAX_ITEMS) {
            LabelComponent more = UIComponents.label(Component.literal("+" + (gear.size() - MAX_ITEMS)));
            more.color(Color.ofArgb(MUTED));
            more.shadow(true);
            more.tooltip(tooltip);
            items.child(hand(more.margins(Insets.left(2))));
        }
        flow.child(items.margins(Insets.horizontal(4)));

        LabelComponent source = UIComponents.label(Component.literal(source_tag(row)));
        source.color(Color.ofArgb(row.status() == Status.PARTIAL ? 0xFFB8B860 : MUTED));
        source.shadow(true);
        source.horizontalSizing(Sizing.fixed(Math.max(64, font_width(source_tag(row)))));
        source.tooltip(tooltip);
        flow.child(hand(source));

        flow.mouseEnter().subscribe(() -> this.selected = index);
        flow.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                this.toggle(entry, false);
                return true;
            }
            if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                this.toggle(entry, true);
                return true;
            }
            return false;
        });

        return flow;
    }

    /** Toggles one of the row's hand marks, then rebuilds the panel. */
    private void toggle(Entry entry, boolean villager) {
        this.click_sound();
        if (villager) Checklist.toggle_villager(entry.id());
        else Checklist.toggle_have(entry.id());
        this.refresh();
    }

    /** The short muted tag on the right of a row: where the book is, or where to get one. */
    private static String source_tag(Row row) {
        return switch (row.status()) {
            case READY -> switch (row.source() == null ? Source.MANUAL : row.source()) {
                case INVENTORY -> "in inventory";
                case STORAGE -> "in storage";
                case VILLAGER -> "villager";
                case MANUAL -> "ticked";
            };
            case PARTIAL -> "have " + roman(row.haveLevel());
            case NEEDED -> row.need().table() ? "table" : "villager or loot";
        };
    }

    /** The row's tooltip: what it is, where it stands, which gear needs it, and how to tick it. */
    private static List<Component> row_tooltip(Entry entry) {
        Row row = entry.row();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(Enchantment.getFullname(entry.enchantment(), row.need().level()).getString())
            .withColor(WHITE & 0xFFFFFF));

        String status = switch (row.status()) {
            case READY -> switch (row.source() == null ? Source.MANUAL : row.source()) {
                case INVENTORY -> "Ready: the book is in your inventory";
                case STORAGE -> "Ready: you have the book in storage";
                case VILLAGER -> "Ready: a villager sells it";
                case MANUAL -> "Ready: ticked by hand";
            };
            case PARTIAL -> "Have " + roman(row.haveLevel()) + ", need " + roman(row.need().level())
                + (row.source() == Source.VILLAGER ? " (villager)" : row.source() == Source.STORAGE ? " (in storage)" : "");
            case NEEDED -> row.need().table()
                ? "Not found yet: roll it at the enchanting table"
                : "Not found yet: buy it from a villager or find it as loot";
        };
        int status_color = switch (row.status()) {
            case READY -> GREEN;
            case PARTIAL -> YELLOW;
            case NEEDED -> 0xFFCCCCCC;
        };
        lines.add(Component.literal(status).withColor(status_color & 0xFFFFFF));

        StringBuilder needed_by = new StringBuilder("Needed by: ");
        List<ItemStack> gear = entry.items();
        for (int i = 0; i < gear.size(); i++) {
            if (i > 0) needed_by.append(", ");
            needed_by.append(gear.get(i).getHoverName().getString());
        }
        lines.add(Component.literal(needed_by.toString()).withColor(0xCCCCCC));

        lines.add(Component.literal("Left-click: I have it  ·  Right-click: a villager sells it")
            .withColor(MUTED & 0xFFFFFF));
        return lines;
    }

    /** An enchanted book holding just this enchantment at this level, for the row's icon. */
    private static ItemStack book(Holder<Enchantment> enchantment, int level) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable builder = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        builder.set(enchantment, level);
        book.set(DataComponents.STORED_ENCHANTMENTS, builder.toImmutable());
        return book;
    }

    /** A centered, friendly message shown in place of the rows. */
    private UIComponent empty_state(String title, String hint) {
        FlowLayout box = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        box.horizontalAlignment(HorizontalAlignment.CENTER);
        box.child(UIComponents.label(Component.literal(title)).color(Color.ofArgb(WHITE)).shadow(true));
        box.child(muted(hint).margins(Insets.top(4)));
        box.margins(Insets.top(24));
        return box;
    }

    // ---------------------------------------------------------------- keyboard

    /** Up/Down select, Space/Enter "I have it", V villager, H hide done, the checklist key closes. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (EnchantifyClient.CHECKLIST.matches(event)) {
            this.onClose();
            return true;
        }
        // An if-chain rather than a switch: the key codes only need to be readable, not compile-time constants.
        int key = event.key();
        boolean has_row = this.selected >= 0 && this.selected < this.visible.size();
        if (key == InputConstants.KEY_DOWN) {
            this.move_selection(1);
            return true;
        }
        if (key == InputConstants.KEY_UP) {
            this.move_selection(-1);
            return true;
        }
        if (has_row && (key == InputConstants.KEY_SPACE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) {
            this.toggle(this.visible.get(this.selected), false);
            return true;
        }
        if (has_row && key == InputConstants.KEY_V) {
            this.toggle(this.visible.get(this.selected), true);
            return true;
        }
        if (key == InputConstants.KEY_H) {
            this.click_sound();
            Checklist.toggle_hide_done();
            this.refresh();
            return true;
        }
        return super.keyPressed(event);
    }

    /** Moves the selection by {@code delta} rows, wrapping around, and scrolls it into view. */
    private void move_selection(int delta) {
        int n = this.visible.size();
        if (n == 0) return;
        if (this.selected < 0) this.selected = delta > 0 ? 0 : n - 1;
        else this.selected = Math.floorMod(this.selected + delta, n);
        this.scroll_into_view(this.selected);
    }

    /** Scrolls the list just enough to show row {@code index}. */
    private void scroll_into_view(int index) {
        if (index < 0 || index >= this.row_components.size()) return;
        UIComponent row = this.row_components.get(index);
        int top = row.y() - this.list.y();
        int bottom = top + row.height();
        int view = this.scroller.height();
        int current = this.scroller.y() - this.list.y();
        if (top < current) this.scroller.scrollTo(top);
        else if (bottom > current + view) this.scroller.scrollTo(bottom - view);
    }

    // ---------------------------------------------------------------- helpers

    /** Gives a row part the hand cursor, so the whole row reads as clickable. */
    private static UIComponent hand(UIComponent component) {
        component.cursorStyle(CursorStyle.HAND);
        return component;
    }

    /** A muted, shadowed hint line. */
    private static LabelComponent muted(String text) {
        LabelComponent label = UIComponents.label(Component.literal(text));
        label.color(Color.ofArgb(MUTED));
        label.shadow(true);
        return label;
    }

    private void click_sound() {
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
        }
    }

    private int font_width(String text) {
        return this.font != null ? this.font.width(text) : text.length() * 6;
    }

    /** Roman numeral for an enchantment level (1 → I, 4 → IV); falls back to digits past 3999. */
    static String roman(int n) {
        if (n <= 0 || n >= 4000) return Integer.toString(n);
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] numerals = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            while (n >= values[i]) {
                sb.append(numerals[i]);
                n -= values[i];
            }
        }
        return sb.toString();
    }
}
