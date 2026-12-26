package net.nosam08.enchantmaxxing.trims;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** One trim task's checklist, for when Labs "Inline" is off. Laid out like an item's checklist. */
final class TrimChecklistMenu extends TrimScreen {

    private static final int BAR_WIDTH = 120;

    private final Task task;

    TrimChecklistMenu(Task task, @Nullable Screen parent) {
        super(parent);
        this.task = task;
        this.panel.sizing(Sizing.fill(85), Sizing.fill(85));
    }

    @Override
    protected void fill() {
        var needs = TrimNeed.of(this, this.task);
        int checked = (int) needs.stream().filter(need -> need.row.done()).count();

        this.panel.child(TrimWidgets.label(TrimCatalog.item(this.task.gear()).getHoverName(), TrimWidgets.WHITE));
        var bar = UIContainers.horizontalFlow(Sizing.fixed(BAR_WIDTH + 2), Sizing.fixed(5));
        bar.padding(Insets.of(1));
        bar.surface((context, c) -> context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF000000));
        bar.child(UIComponents.box(Sizing.fixed(BAR_WIDTH * checked / needs.size()), Sizing.fixed(3)).color(Color.ofArgb(0xFF55FF55)));
        this.panel.child(bar.margins(Insets.top(3)));
        this.panel.child(UIComponents.box(Sizing.fill(), Sizing.fixed(1)).color(Color.ofArgb(0xFF4A4A4A)).margins(Insets.vertical(4)));
        for (var need : needs) this.panel.child(this.row(need));
    }

    /** Its box, the item, its name and where it is, or else where to find it. */
    private UIComponent row(TrimNeed need) {
        var row = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.padding(Insets.both(3, 1));
        row.surface((context, c) -> {
            if (c.hovered()) context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0x30FFFFFF);
        });
        row.child(new TrimCheck(need.row.status(), () -> need.toggle(Status.READY)));
        var item = UIComponents.item(need.icon);
        item.tooltip(need.tooltip);
        row.child(item.margins(Insets.horizontal(4)));
        row.child(TrimWidgets.label(need.name(), need.row.done() ? TrimWidgets.MUTED : TrimWidgets.WHITE));
        row.child(UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(0)));
        row.child(place(need));
        return need.clickable(row);
    }

    private static UIComponent place(TrimNeed need) {
        if (need.row.source() == Source.INVENTORY) return TrimWidgets.label(Component.translatable("container.inventory"), 0xFF55FFFF);
        if (need.row.source() == Source.STORAGE) return TrimWidgets.label(Component.translatable("block.minecraft.chest"), 0xFFFFAA00);
        var sources = need.pattern == null || need.row.done() ? List.<TrimFacts.Source>of() : TrimCatalog.sources(need.pattern);
        if (sources.isEmpty()) return TrimWidgets.label("", TrimWidgets.WHITE);
        var structure = sources.getFirst().structure();
        return TrimWidgets.label(structure.name(), TrimCatalog.dimensionColor(structure));
    }
}
