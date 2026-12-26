package net.nosam08.enchantmaxxing.trims;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** An armor stand to dress up in your tasks: click a piece to put it on or take it off. */
final class TrimStandMenu extends TrimScreen {

    private static final int COLUMNS = 4;

    private final ArmorStandComponent stand = new ArmorStandComponent(place -> TrimStand.shown(this.plan, place));
    private final FlowLayout pieces = TrimWidgets.column();
    private final ScrollContainer<FlowLayout> scroller =
        UIContainers.verticalScroll(Sizing.content(), Sizing.fixed(0), this.pieces);

    TrimStandMenu(@Nullable Screen parent) {
        super(parent);
        this.pieces.margins(Insets.right(6));
        this.scroller.scrollbarThiccness(4).scrollbar(ScrollContainer.Scrollbar.vanilla());
        this.scroller.verticalAlignment(VerticalAlignment.CENTER);
        this.scroller.margins(Insets.right(GAP));
    }

    @Override
    protected void fill() {
        this.pieces.clearChildren();
        this.pieces.child(TrimWidgets.grid(this.plan.tasks().stream().map(task ->
            new TrimCell(TrimCatalog.trimmed(task), TrimCatalog.trimmedTooltip(task))
                .picked(task.onStand()).done(task.onStand())
                .onLeft(() -> this.change(() -> TrimStand.toggle(this.plan, task)))).toList(), COLUMNS));
        var height = Sizing.fixed(Math.clamp(this.height - 4 * GAP, 100, 280));
        this.scroller.verticalSizing(height);
        this.stand.sizing(Sizing.fixed(Math.clamp(this.width / 2, 100, 220)), height);
        var row = TrimWidgets.row();
        row.child(this.scroller);
        row.child(this.stand);
        this.panel.child(row);
    }
}
