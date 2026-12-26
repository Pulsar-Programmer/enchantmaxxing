package net.nosam08.enchantmaxxing.trims;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;

/** Makes a task: one piece of gear, a trim and a material. */
final class TrimTaskMenu extends TrimScreen {

    private static final int COLUMNS = 10;
    /** Rows of trims before they scroll, for data packs that add many. */
    private static final int MAX_ROWS = 3;

    private final FlowLayout patterns = TrimWidgets.column();
    private final ScrollContainer<FlowLayout> scroller =
        UIContainers.verticalScroll(Sizing.content(), Sizing.fixed(0), this.patterns);
    private TrimPiece piece;
    private String gear;
    @Nullable private String pattern;
    private String material = "minecraft:gold";

    /** Starts from a piece of gear or a trim, if given. */
    TrimTaskMenu(@Nullable String gear, @Nullable String pattern, @Nullable Screen parent) {
        super(parent);
        this.pattern = pattern;
        this.patterns.margins(Insets.right(6));
        this.scroller.scrollbarThiccness(4).scrollbar(ScrollContainer.Scrollbar.vanilla());
        if (gear != null) {
            this.piece = TrimPiece.of(gear);
            this.gear = gear;
        } else {
            boolean tool = pattern != null && TrimCatalog.isTool(pattern);
            this.pick(TrimCatalog.pieces().stream().filter(piece -> piece.tool() == tool).findFirst().orElse(TrimPiece.HELMET));
        }
    }

    /** Switches to a kind of gear: one you carry, or else the last there is. */
    private void pick(TrimPiece piece) {
        if (this.pattern != null && TrimCatalog.isTool(this.pattern) != piece.tool()) this.pattern = null;
        this.piece = piece;
        var gear = TrimCatalog.gear(piece);
        this.gear = gear.stream().filter(TrimCatalog::carries).findFirst().orElse(gear.isEmpty() ? "" : gear.getLast());
    }

    @Override
    protected void fill() {
        this.panel.child(TrimWidgets.grid(TrimCatalog.pieces().stream().filter(piece -> !piece.tool()).map(this::pieceCell).toList(), COLUMNS));
        this.panel.child(TrimWidgets.grid(TrimCatalog.pieces().stream().filter(TrimPiece::tool).map(this::pieceCell).toList(), COLUMNS));
        this.panel.child(TrimWidgets.grid(TrimCatalog.gear(this.piece).stream().map(gear ->
            new TrimCell(TrimCatalog.item(gear)).picked(gear.equals(this.gear)).onLeft(() -> {
                this.gear = gear;
                this.refresh();
            })).toList(), COLUMNS).margins(Insets.top(GAP)));
        var patterns = TrimCatalog.patterns(this.piece.tool());
        this.patterns.clearChildren();
        this.scroller.verticalSizing(Sizing.fixed(Math.min(MAX_ROWS, Math.ceilDiv(patterns.size(), COLUMNS)) * TrimCell.SIZE));
        this.panel.child(this.scroller.margins(Insets.top(GAP)));
        this.patterns.child(TrimWidgets.grid(patterns.stream().map(pattern ->
            new TrimCell(TrimCatalog.template(pattern), TrimCatalog.patternTooltip(pattern))
                .picked(pattern.equals(this.pattern))
                .done(this.plan.isFound(pattern))
                .onLeft(() -> {
                    this.pattern = pattern;
                    this.refresh();
                })
                .onRight(() -> this.open(new TrimPageMenu(pattern, this)))).toList(), COLUMNS));
        this.panel.child(TrimWidgets.materials(this.material, material -> {
            this.material = material;
            this.refresh();
        }, COLUMNS).margins(Insets.top(GAP)));
        this.panel.child(this.footer().margins(Insets.top(GAP)));
    }

    private TrimCell pieceCell(TrimPiece piece) {
        var gear = TrimCatalog.gear(piece);
        return new TrimCell(piece == this.piece ? TrimCatalog.item(this.gear) : TrimCatalog.item(gear.getLast()))
            .picked(piece == this.piece).onLeft(() -> {
                this.pick(piece);
                this.refresh();
            });
    }

    private UIComponent footer() {
        var row = TrimWidgets.row();
        ItemStack result = this.pattern == null ? TrimCatalog.item(this.gear)
            : TrimCatalog.trimmed(this.gear, this.pattern, this.material);
        row.child(new TrimCell(result));
        row.child(UIComponents.button(CommonComponents.GUI_DONE, button -> {
            this.plan.add(new Task(this.gear, this.pattern, this.material));
            TrimStore.save();
            this.open(this.parent instanceof TrimMenu ? this.parent : new TrimMenu(this.parent));
        }).active(this.pattern != null && !this.gear.isEmpty()).margins(Insets.left(GAP)));
        return row;
    }
}
