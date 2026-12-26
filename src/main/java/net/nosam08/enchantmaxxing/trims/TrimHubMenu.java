package net.nosam08.enchantmaxxing.trims;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Loadout;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Slot;
import net.nosam08.enchantmaxxing.trims.TrimPlan.TodoRow;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** Trim Maxxing's start: the to-do list, every trim there is, and your loadouts. */
final class TrimHubMenu extends TrimScreen {

    private enum Tab { TODO, ALL, LOADOUTS }

    private static final int SCROLLBAR = 4;

    private Tab tab = Tab.TODO;
    /** The loadout whose ✕ was clicked once, waiting for the second click. */
    @Nullable private Loadout deleting;
    private final FlowLayout header = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
    private final FlowLayout list = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
    private final ScrollContainer<FlowLayout> scroller =
        UIContainers.verticalScroll(Sizing.fill(), Sizing.expand(), this.list);

    TrimHubMenu(@Nullable Screen parent) {
        super(parent);
        this.header.verticalAlignment(VerticalAlignment.CENTER);
        this.header.margins(Insets.bottom(GAP));
        this.list.padding(Insets.right(SCROLLBAR + 2));
        this.scroller.scrollbarThiccness(SCROLLBAR).scrollbar(ScrollContainer.Scrollbar.vanilla());
    }

    @Override
    protected void fill() {
        this.panel.sizing(Sizing.fixed(this.panelWidth()), Sizing.fill(85));
        this.header.clearChildren();
        this.list.clearChildren();
        this.panel.child(this.header);
        this.panel.child(this.scroller);

        this.header.child(this.tabLink(Tab.TODO, "enchantify.trims.todo"));
        this.header.child(this.tabLink(Tab.ALL, "enchantify.trims.all"));
        this.header.child(this.tabLink(Tab.LOADOUTS, "enchantify.trims.loadouts"));
        this.header.child(TrimWidgets.spacer());
        switch (this.tab) {
            case TODO -> this.fillTodo();
            case ALL -> this.fillAll();
            case LOADOUTS -> this.fillLoadouts();
        }
    }

    private int panelWidth() {
        return Math.min(360, this.width - 2 * GAP);
    }

    private UIComponent tabLink(Tab tab, String key) {
        var name = Component.translatable(key);
        if (tab == this.tab) name.withStyle(ChatFormatting.UNDERLINE);
        return TrimWidgets.link(name, tab == this.tab ? TrimWidgets.GOLD : TrimWidgets.WHITE, () -> {
            this.tab = tab;
            this.deleting = null;
            this.scroller.scrollTo(0);
            this.refresh();
        }).margins(Insets.right(12));
    }

    // ---------------------------------------------------------------- to-do

    private void fillTodo() {
        this.header.child(TrimWidgets.toggle("enchantify.trims.found", !this.plan.hideFound,
            () -> this.change(() -> this.plan.hideFound = !this.plan.hideFound)));
        for (var row : this.plan.todo()) this.list.child(this.todoRow(row));
    }

    /** The template and materials to tick, the trim's name and where it is found. */
    private UIComponent todoRow(TodoRow row) {
        var pattern = row.pattern();
        Runnable tick = () -> this.change(() -> this.plan.toggleFound(pattern));
        Runnable page = () -> this.open(new TrimPageMenu(pattern, this));
        var tooltip = this.patternTooltip(pattern);

        var flow = this.listRow();
        TrimWidgets.onClick(flow, tick, page);
        flow.child(new TrimCell(TrimCatalog.template(pattern), tooltip).done(() -> this.plan.isFound(pattern))
            .onLeft(tick).onRight(page));
        this.plan.materialsFor(pattern).forEach((material, count) -> flow.child(this.materialCell(pattern, material, count)));

        var name = TrimWidgets.label(TrimCatalog.patternName(pattern), row.found() ? TrimWidgets.MUTED : TrimWidgets.WHITE);
        name.tooltip(tooltip);
        flow.child(name.margins(Insets.left(5)));
        flow.child(TrimWidgets.spacer());

        var sources = TrimCatalog.sources(pattern);
        if (!sources.isEmpty()) {
            var icon = UIComponents.item(TrimCatalog.structureIcon(sources.getFirst().structure()));
            icon.tooltip(TrimCatalog.structureTooltip(sources.getFirst()));
            flow.child(icon);
        }
        // Trims that a loadout uses stay on the list for as long as it does.
        if (row.byHand()) {
            flow.child(TrimWidgets.link(Component.literal("✕"), TrimWidgets.RED,
                () -> this.change(() -> this.plan.setWanted(pattern, false))).margins(Insets.left(6)));
        }
        return flow;
    }

    private TrimCell materialCell(String pattern, String material, int count) {
        var icon = TrimCatalog.materialItem(material).copyWithCount(count);
        return new TrimCell(icon, List.of(icon.getHoverName()))
            .done(() -> this.plan.hasMaterial(pattern, material, TrimCatalog.carries(material, count)))
            .onLeft(() -> this.change(() -> {
                boolean carried = TrimCatalog.carries(material, count);
                this.plan.setMaterial(pattern, material, !this.plan.hasMaterial(pattern, material, carried), carried);
            }));
    }

    /** The trim, where it is found and the loadouts that use it. */
    private List<Component> patternTooltip(String pattern) {
        var lines = new ArrayList<Component>();
        lines.add(TrimCatalog.patternName(pattern));
        for (var source : TrimCatalog.sources(pattern)) {
            var odds = TrimCatalog.odds(source);
            lines.add(Component.literal(source.structure().name() + (odds.isEmpty() ? "" : ", " + odds))
                .withColor(TrimCatalog.dimensionColor(source.structure()) & 0xFFFFFF));
        }
        for (var loadout : this.plan.loadoutsUsing(pattern)) {
            lines.add(Component.literal(loadout).withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }

    // ---------------------------------------------------------------- every trim

    private void fillAll() {
        var patterns = TrimCatalog.patterns();
        int found = this.plan.foundCount(patterns);
        this.header.child(TrimWidgets.progress(found, patterns.size(), 60));

        var cells = patterns.stream().map(pattern -> new TrimCell(TrimCatalog.template(pattern), this.patternTooltip(pattern))
            .done(() -> this.plan.isFound(pattern))
            .starred(() -> this.plan.onTodo(pattern))
            .onLeft(() -> this.open(new TrimPageMenu(pattern, this)))
            .onRight(() -> this.change(() -> this.plan.toggleWanted(pattern)))).toList();
        this.list.child(TrimWidgets.grid(cells, (this.panelWidth() - 2 * GAP - SCROLLBAR - 2) / TrimCell.SIZE));
    }

    // ---------------------------------------------------------------- loadouts

    private void fillLoadouts() {
        this.header.child(TrimWidgets.link(Component.literal("+"), TrimWidgets.GREEN, () -> {
            var loadout = this.plan.newLoadout();
            TrimStore.save();
            this.open(new LoadoutMenu(loadout, this));
        }));
        for (var loadout : this.plan.loadouts()) this.list.child(this.loadoutRow(loadout));
    }

    private UIComponent loadoutRow(Loadout loadout) {
        Runnable edit = () -> this.open(new LoadoutMenu(loadout, this));
        var flow = this.listRow();
        TrimWidgets.onClick(flow, edit, null);

        int done = 0;
        var slots = loadout.trimmedSlots().stream().filter(slot -> !slot.tool || TrimCatalog.toolTrimsLoaded()).toList();
        for (Slot slot : slots) {
            var pick = loadout.pick(slot);
            if (TrimCatalog.isDone(slot, pick)) done++;
            var piece = TrimCatalog.preview(slot, loadout.base(), pick);
            flow.child(new TrimCell(piece, LoadoutMenu.pieceTooltip(piece))
                .done(() -> TrimCatalog.isDone(slot, pick)).onLeft(edit));
        }
        flow.child(TrimWidgets.label(loadout.name(), TrimWidgets.WHITE).margins(Insets.left(5)));
        flow.child(TrimWidgets.spacer());
        if (!slots.isEmpty()) flow.child(TrimWidgets.progress(done, slots.size(), 40));
        flow.child(TrimWidgets.link(Component.translatable("enchantify.trims.copy"), TrimWidgets.WHITE,
            () -> this.change(() -> this.plan.duplicate(loadout))).margins(Insets.left(GAP)));
        flow.child(this.deleteLink(loadout).margins(Insets.left(GAP)));
        return flow;
    }

    private UIComponent deleteLink(Loadout loadout) {
        if (this.deleting != loadout) {
            return TrimWidgets.link(Component.literal("✕"), TrimWidgets.RED, () -> {
                this.deleting = loadout;
                this.refresh();
            });
        }
        return TrimWidgets.link(Component.translatable("selectWorld.delete"), TrimWidgets.RED, () -> this.change(() -> {
            this.deleting = null;
            this.plan.remove(loadout);
        }));
    }

    private FlowLayout listRow() {
        var row = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.padding(Insets.of(1, 1, 1, 5));
        row.surface((context, c) -> {
            if (c.hovered()) context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0x20FFFFFF);
        });
        return row;
    }
}
