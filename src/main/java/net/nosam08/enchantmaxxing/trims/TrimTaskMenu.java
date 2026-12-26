package net.nosam08.enchantmaxxing.trims;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;

/** Makes a task: one piece of gear, a trim and a material, tried on an armor stand. */
final class TrimTaskMenu extends TrimScreen {

    private static final int COLUMNS = 10;
    /** Rows of trims before they scroll, for data packs that add many. */
    private static final int MAX_ROWS = 3;

    private final FlowLayout patterns = TrimWidgets.column();
    private final ScrollContainer<FlowLayout> scroller =
        UIContainers.verticalScroll(Sizing.content(), Sizing.fixed(0), this.patterns);
    private final ArmorStandComponent stand = new ArmorStandComponent(this::shown);
    private TrimPiece piece;
    private String gear;
    @Nullable private String pattern;
    private String material = "minecraft:gold";

    /** The trim and material under the mouse, shown before they are picked. */
    private final Pointed pointedPattern = new Pointed();
    private final Pointed pointedMaterial = new Pointed();

    TrimTaskMenu(@Nullable Screen parent) {
        super(parent);
        this.patterns.margins(Insets.right(6));
        this.scroller.scrollbarThiccness(4).scrollbar(ScrollContainer.Scrollbar.vanilla());
        this.pick(TrimPiece.HELMET);
    }

    /** Starts with a trim. */
    TrimTaskMenu(String pattern, @Nullable Screen parent) {
        this(parent);
        this.pattern = pattern;
        boolean tool = TrimCatalog.isTool(pattern);
        TrimCatalog.pieces().stream().filter(piece -> piece.tool() == tool).findFirst().ifPresent(this::pick);
    }

    /** Starts with a piece of gear, and the trim it has if any. */
    TrimTaskMenu(ItemStack gear, @Nullable Screen parent) {
        this(parent);
        this.gear = TrimCatalog.gearId(gear);
        this.piece = TrimPiece.of(this.gear);
        var trim = gear.get(DataComponents.TRIM);
        if (trim == null) return;
        this.pattern = trim.pattern().getRegisteredName();
        this.material = trim.material().getRegisteredName();
    }

    /** Switches to a kind of gear: one you carry, or else the last there is. */
    private void pick(TrimPiece piece) {
        if (this.pattern != null && TrimCatalog.isTool(this.pattern) != piece.tool()) this.pattern = null;
        this.piece = piece;
        var gear = TrimCatalog.gear(piece);
        var carried = TrimSightings.carried(this.plan).getOrDefault(Step.GEAR, Map.of());
        this.gear = gear.stream().filter(carried::containsKey).findFirst().orElse(gear.getLast());
    }

    @Override
    protected void fill() {
        this.pointedPattern.clear();
        this.pointedMaterial.clear();
        var choices = TrimWidgets.column();
        this.fillChoices(choices);
        this.stand.sizing(Sizing.fixed(110), Sizing.fixed(180));
        var row = TrimWidgets.row();
        row.child(choices);
        row.child(this.stand.margins(Insets.left(GAP)));
        this.panel.child(row);
    }

    private ItemStack shown(EquipmentSlot place) {
        return TrimCatalog.worn(place, this.gear, this.pointedPattern.or(this.pattern), this.pointedMaterial.or(this.material));
    }

    private void fillChoices(FlowLayout choices) {
        choices.child(TrimWidgets.grid(TrimCatalog.pieces().stream().filter(piece -> !piece.tool()).map(this::pieceCell).toList(), COLUMNS));
        choices.child(TrimWidgets.grid(TrimCatalog.pieces().stream().filter(TrimPiece::tool).map(this::pieceCell).toList(), COLUMNS));
        choices.child(TrimWidgets.grid(TrimCatalog.gear(this.piece).stream().map(gear ->
            new TrimCell(TrimCatalog.item(gear)).picked(gear.equals(this.gear)).onLeft(() -> {
                this.gear = gear;
                this.refresh();
            })).toList(), COLUMNS).margins(Insets.top(GAP)));
        var patterns = TrimCatalog.patterns(this.piece.tool());
        this.patterns.clearChildren();
        this.scroller.verticalSizing(Sizing.fixed(Math.min(MAX_ROWS, Math.ceilDiv(patterns.size(), COLUMNS)) * TrimCell.SIZE));
        choices.child(this.scroller.margins(Insets.top(GAP)));
        this.patterns.child(TrimWidgets.grid(patterns.stream().map(pattern ->
            new TrimCell(TrimCatalog.template(pattern), TrimCatalog.patternTooltip(pattern))
                .picked(pattern.equals(this.pattern))
                .done(this.plan.isFound(pattern))
                .onLeft(() -> {
                    this.pattern = pattern;
                    this.refresh();
                })
                .pointing(this.pointedPattern, pattern)
                .onRight(() -> this.open(new TrimPageMenu(pattern, this)))).toList(), COLUMNS));
        choices.child(TrimWidgets.materials(this.material, material -> {
            this.material = material;
            this.refresh();
        }, this.pointedMaterial, COLUMNS).margins(Insets.top(GAP)));
        choices.child(UIComponents.button(CommonComponents.GUI_DONE, button -> {
            var task = new Task(this.gear, this.pattern, this.material);
            TrimStand.add(this.plan, task);
            this.plan.add(task);
            TrimStore.save();
            this.open(this.parent instanceof TrimMenu ? this.parent : new TrimMenu(this.parent));
        }).active(this.pattern != null).margins(Insets.top(GAP)));
    }

    private TrimCell pieceCell(TrimPiece piece) {
        var gear = TrimCatalog.gear(piece);
        return new TrimCell(piece == this.piece ? TrimCatalog.item(this.gear) : TrimCatalog.item(gear.getLast()))
            .picked(piece == this.piece).onLeft(() -> {
                this.pick(piece);
                this.refresh();
            });
    }
}
