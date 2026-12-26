package net.nosam08.enchantmaxxing.trims;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Pick;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** Plans the trims for a set of armor: templates and materials on the left, an armor stand wearing them on the right. */
final class TrimMenu extends BaseUIScreen<FlowLayout> {

    private static final int COLUMNS = 6;
    private static final int GAP = 8;
    private static final int SCROLLBAR = 4;

    private final TrimPlan plan = TrimStore.PLAN;
    private final ArmorStandComponent stand = new ArmorStandComponent(this::armor);
    private ScrollContainer<FlowLayout> choices;
    /** The piece being worked on, or null for the whole set. */
    @Nullable private EquipmentSlot piece;
    /** The material given to pieces that have none yet. */
    private String material = "minecraft:gold";

    TrimMenu() {
        super(Component.translatable("key.enchantify.trims"));
    }

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void init() {
        int left = COLUMNS * TrimCell.SIZE + SCROLLBAR + GAP;
        int right = GAP + TrimCell.SIZE;
        var height = Sizing.fixed(Math.clamp(this.height - 4 * GAP, 100, 260));
        if (this.choices == null) this.choices = this.choices();
        this.choices.verticalSizing(height);
        this.stand.sizing(Sizing.fixed(Math.clamp(this.width - left - right - 4 * GAP, 60, 180)), height);
        super.init();
    }

    @Override
    protected void build(FlowLayout root) {
        root.surface(Surface.VANILLA_TRANSLUCENT);
        root.horizontalAlignment(HorizontalAlignment.CENTER);
        root.verticalAlignment(VerticalAlignment.CENTER);

        var pieces = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        TrimPlan.PIECES.forEach(piece -> pieces.child(this.pieceCell(piece)));
        pieces.margins(Insets.left(GAP));

        var panel = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        panel.surface(Surface.DARK_PANEL);
        panel.padding(Insets.of(GAP));
        panel.verticalAlignment(VerticalAlignment.CENTER);
        panel.child(this.choices);
        panel.child(this.stand);
        panel.child(pieces);
        root.child(panel);
    }

    /** The templates over the materials. Only scrolls when mods or data packs add a lot of them. */
    private ScrollContainer<FlowLayout> choices() {
        var templates = Trims.patterns().stream().map(pattern -> this.patternCell(pattern.getRegisteredName(),
            pattern.value().description())).toList();
        var materials = Trims.materials().entrySet().stream()
            .map(entry -> this.materialCell(entry.getKey(), new ItemStack(entry.getValue()))).toList();

        var column = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        column.child(grid(templates));
        column.child(grid(materials).margins(Insets.top(GAP)));
        column.margins(Insets.right(SCROLLBAR));

        var scroller = UIContainers.verticalScroll(Sizing.content(), Sizing.content(), column)
            .scrollbarThiccness(SCROLLBAR)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroller.verticalAlignment(VerticalAlignment.CENTER);
        scroller.margins(Insets.right(GAP));
        return scroller;
    }

    private static FlowLayout grid(List<TrimCell> cells) {
        var grid = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        for (int i = 0; i < cells.size(); i += COLUMNS) {
            var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            row.children(cells.subList(i, Math.min(i + COLUMNS, cells.size())));
            grid.child(row);
        }
        return grid;
    }

    // ---------------------------------------------------------------- cells

    private TrimCell patternCell(String pattern, Component name) {
        var icon = Trims.template(pattern);
        var tooltip = new ArrayList<Component>();
        tooltip.add(name);
        tooltip.addAll(Trims.sources(pattern));
        return new TrimCell(() -> icon, () -> tooltip,
            () -> this.pieces().stream().anyMatch(piece -> this.plan.hasPattern(piece, pattern)),
            () -> this.plan.isFound(pattern),
            () -> this.change(() -> this.plan.togglePattern(this.pieces(), pattern, this.material)),
            () -> this.change(() -> this.plan.toggleFound(pattern)));
    }

    private TrimCell materialCell(String material, ItemStack icon) {
        Runnable pick = () -> this.change(() -> {
            this.material = material;
            this.plan.setMaterial(this.pieces(), material);
        });
        return new TrimCell(() -> icon, () -> List.of(icon.getHoverName()),
            () -> this.materials().contains(material), () -> false, pick, pick);
    }

    private TrimCell pieceCell(EquipmentSlot piece) {
        Runnable focus = () -> {
            this.piece = this.piece == piece ? null : piece;
            if (this.plan.pick(piece) != null) this.material = this.plan.pick(piece).material();
        };
        return new TrimCell(() -> this.armor(piece), () -> this.pieceTooltip(piece),
            () -> this.pieces().contains(piece),
            () -> Trims.isDone(piece, this.plan.pick(piece)),
            focus, focus);
    }

    private List<Component> pieceTooltip(EquipmentSlot piece) {
        var lines = new ArrayList<Component>();
        lines.add(this.armor(piece).getHoverName());
        var pick = this.plan.pick(piece);
        var trim = Trims.trim(pick);
        if (trim != null) {
            lines.add(trim.pattern().value().copyWithStyle(trim.material()));
            lines.add(trim.material().value().description());
            if (!this.plan.isFound(pick.pattern())) lines.addAll(Trims.sources(pick.pattern()));
        }
        return lines;
    }

    // ---------------------------------------------------------------- state

    private ItemStack armor(EquipmentSlot piece) {
        return Trims.armor(piece, this.plan.pick(piece));
    }

    /** The pieces a click changes. */
    private List<EquipmentSlot> pieces() {
        return this.piece == null ? TrimPlan.PIECES : List.of(this.piece);
    }

    /** The materials on those pieces, or the one the next template gets. */
    private List<String> materials() {
        var used = this.pieces().stream().map(this.plan::pick).filter(Objects::nonNull).map(Pick::material).toList();
        return used.isEmpty() ? List.of(this.material) : used;
    }

    private void change(Runnable change) {
        change.run();
        TrimStore.save();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (FttControls.trims().matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
