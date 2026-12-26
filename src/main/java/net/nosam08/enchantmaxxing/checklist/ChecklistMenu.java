package net.nosam08.enchantmaxxing.checklist;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.aom.AnvilMenu;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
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
 * One item's checklist (issue #106): a row per enchantment it still needs. Opened from the check
 * button on a task row in the {@link AnvilMenu}, and closes back to it.
 */
public class ChecklistMenu extends BaseUIScreen<FlowLayout> {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFF9A9A9A;
    private static final int GREEN = 0xFF55FF55;

    /** Width of the header's progress bar, in pixels. */
    private static final int BAR_WIDTH = 120;

    private final ItemStack item;
    private final EnchantmaxProfile profile;
    private final String order;
    private final FlowLayout header = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
    private final FlowLayout list = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());

    public ChecklistMenu(ItemStack item, EnchantmaxProfile profile, String order) {
        this.item = item;
        this.profile = profile;
        this.order = order;
    }

    /** The button on a task row that opens the item's checklist. */
    public static UIComponent button(ItemStack item, EnchantmaxProfile profile, String order) {
        LabelComponent label = UIComponents.label(Component.literal("☑"));
        label.color(Color.ofArgb(WHITE));
        label.shadow(true);
        label.cursorStyle(CursorStyle.HAND);
        label.margins(Insets.horizontal(2));
        label.tooltip(Component.translatable("gui.enchantify.task.checklist"));
        label.mouseEnter().subscribe(() -> label.color(Color.ofArgb(GREEN)));
        label.mouseLeave().subscribe(() -> label.color(Color.ofArgb(WHITE)));
        label.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
            var minecraft = Minecraft.getInstance();
            minecraft.gui.setScreen(new ChecklistMenu(item, profile, order));
            minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
            return true;
        });
        return label;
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

        var divider = UIComponents.box(Sizing.fill(), Sizing.fixed(1))
            .color(Color.ofArgb(0xFF4A4A4A))
            .margins(Insets.vertical(4));

        this.list.padding(Insets.right(6)); // clear of the scrollbar

        FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(85), Sizing.fill(85));
        panel.child(this.header);
        panel.child(divider);
        panel.child(UIContainers.verticalScroll(Sizing.fill(), Sizing.expand(), this.list)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla()));
        panel.padding(Insets.of(6));
        panel.surface(Surface.DARK_PANEL);
        rootComponent.child(panel);

        this.refresh();
    }

    private void refresh() {
        List<Entry> entries = Checklist.entries(this.profile, this.order);
        int done = (int) entries.stream().filter(e -> e.row().done()).count();

        this.header.clearChildren();
        this.header.child(UIComponents.label(this.item.getHoverName()).color(Color.ofArgb(WHITE)).shadow(true));
        this.header.child(progress_bar(done, entries.size()).margins(Insets.top(3)));

        this.list.clearChildren();
        for (Entry entry : entries) this.list.child(this.row(entry));
    }

    /** A thin bar, filled green in proportion to {@code done / total}. */
    private static FlowLayout progress_bar(int done, int total) {
        FlowLayout bar = UIContainers.horizontalFlow(Sizing.fixed(BAR_WIDTH + 2), Sizing.fixed(5));
        bar.padding(Insets.of(1));
        bar.surface((context, c) ->
            context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF000000));
        bar.child(UIComponents.box(Sizing.fixed(total == 0 ? 0 : BAR_WIDTH * done / total), Sizing.fixed(3))
            .color(Color.ofArgb(GREEN)));
        return bar;
    }

    /** One line: its box, the book, its name, and where the book is or comes from. */
    private UIComponent row(Entry entry) {
        Row row = entry.row();

        FlowLayout flow = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        flow.verticalAlignment(VerticalAlignment.CENTER);
        flow.padding(Insets.both(3, 1));
        flow.surface((context, c) -> {
            if (c.hovered()) context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0x30FFFFFF);
        });

        flow.child(hand(new CheckBox(entry)));
        flow.child(hand(UIComponents.item(Checklist.book(entry.enchantment(), row.need().level()))
            .margins(Insets.horizontal(4))));
        flow.child(hand(UIComponents.label(Enchantment.getFullname(entry.enchantment(), row.need().level()).copy()
                .withColor((row.done() ? GRAY : WHITE) & 0xFFFFFF))
            .shadow(true)));
        flow.child(hand(UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(0x00000000))));
        flow.child(hand(source(row)));

        CheckBox.clickable(flow, this.profile, row, this::refresh);
        return flow;
    }

    /** Where the book was seen, or else where to get one. A line ticked by hand needs neither. */
    private static UIComponent source(Row row) {
        var place = row.source();
        if (place == null && row.status() != Status.READY) {
            place = row.need().table() ? ChecklistPlan.Source.TABLE : ChecklistPlan.Source.VILLAGER;
        }
        if (place == null) return UIComponents.label(Component.empty());
        LabelComponent label = switch (place) {
            case INVENTORY -> UIComponents.label(Component.translatable("container.inventory")).color(Color.ofArgb(0xFF55FFFF));
            case STORAGE -> UIComponents.label(Component.translatable("block.minecraft.chest")).color(Color.ofArgb(0xFFFFAA00));
            case VILLAGER -> UIComponents.label(Component.translatable("entity.minecraft.villager")).color(Color.ofArgb(0xFF41D97B));
            case TABLE -> UIComponents.label(Component.translatable("block.minecraft.enchanting_table")).color(Color.ofArgb(0xFFC58BFF));
        };
        return label.shadow(true);
    }

    /** Gives a row part the hand cursor, so the whole row reads as clickable. */
    private static UIComponent hand(UIComponent component) {
        return component.cursorStyle(CursorStyle.HAND);
    }

    /** Escape returns to the task list rather than the game. */
    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.gui.setScreen(AnvilMenu.start());
    }
}
