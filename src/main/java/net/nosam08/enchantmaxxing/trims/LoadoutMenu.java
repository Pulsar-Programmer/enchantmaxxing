package net.nosam08.enchantmaxxing.trims;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Loadout;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Pick;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Slot;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.TextBoxComponent;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;

/** Edits a loadout: its name, trims, materials and armor on the left, its pieces and what to bring on the right. */
final class LoadoutMenu extends TrimStudio {

    private final Loadout loadout;
    private final TextBoxComponent name = UIComponents.textBox(Sizing.fixed(COLUMNS * TrimCell.SIZE));
    /** The piece being worked on, or null for all of the armor. */
    @Nullable private Slot slot;
    /** The material given to pieces that have no trim yet, or null for any. */
    @Nullable private String material = "minecraft:gold";

    LoadoutMenu(Loadout loadout, @Nullable Screen parent) {
        super(parent);
        this.loadout = loadout;
        this.name.setMaxLength(32);
        this.name.setValue(loadout.name());
    }

    @Override
    protected void fillChoices(FlowLayout choices) {
        choices.child(this.name);
        choices.child(TrimWidgets.grid(TrimCatalog.patterns(this.slot != null && this.slot.tool).stream()
            .map(this::patternCell).toList(), COLUMNS).margins(Insets.top(GAP)));
        choices.child(materialGrid(this.materials()::contains, this::pickMaterial).margins(Insets.top(GAP)));
        choices.child(baseGrid(this.loadout.base()::equals, base -> this.change(() -> this.loadout.base(base)))
            .margins(Insets.top(GAP)));
    }

    @Override
    protected UIComponent side() {
        var pieces = TrimWidgets.row();
        pieces.child(TrimWidgets.grid(Slot.armor().stream().map(this::pieceCell).toList(), 1));
        if (TrimCatalog.toolTrimsLoaded()) {
            pieces.child(TrimWidgets.grid(Slot.tools().stream().map(this::pieceCell).toList(), 1));
        }
        var bring = new ArrayList<TrimCell>();
        this.loadout.materials().forEach((material, count) -> bring.add(this.bringCell(material, count)));

        var side = TrimWidgets.column();
        side.child(pieces);
        side.child(TrimWidgets.grid(bring, 2).margins(Insets.top(GAP)));
        return side;
    }

    // ---------------------------------------------------------------- cells

    private TrimCell patternCell(String pattern) {
        return new TrimCell(TrimCatalog.template(pattern), List.of(TrimCatalog.patternName(pattern)))
            .picked(() -> this.slots().stream().anyMatch(slot -> pattern.equals(this.loadout.pick(slot).pattern())))
            .done(() -> this.plan.isFound(pattern))
            .onLeft(() -> this.change(() -> this.loadout.togglePattern(this.slots(), pattern, this.material)))
            .onRight(() -> this.open(new TrimPageMenu(pattern, this)));
    }

    private TrimCell pieceCell(Slot slot) {
        return new TrimCell(() -> this.piece(slot), () -> pieceTooltip(this.piece(slot)))
            .picked(() -> this.slots().contains(slot))
            .done(() -> TrimCatalog.isDone(slot, this.loadout.pick(slot)))
            .onLeft(() -> {
                this.slot = this.slot == slot ? null : slot;
                if (!this.loadout.pick(slot).isEmpty()) this.material = this.loadout.pick(slot).material();
                this.refresh();
            });
    }

    /** A material to bring to the smithing table. Ticking it ticks it for every trim here that uses it. */
    private TrimCell bringCell(String material, int count) {
        var icon = TrimCatalog.materialItem(material).copyWithCount(count);
        var patterns = this.loadout.patterns().stream()
            .filter(pattern -> this.loadout.trimmedSlots().stream()
                .anyMatch(slot -> this.loadout.pick(slot).equals(new Pick(pattern, material)))).toList();
        return new TrimCell(icon, List.of(icon.getHoverName()))
            .done(() -> this.has(patterns, material, count))
            .onLeft(() -> this.change(() -> {
                boolean has = !this.has(patterns, material, count);
                boolean carried = TrimCatalog.carries(material, count);
                for (var pattern : patterns) this.plan.setMaterial(pattern, material, has, carried);
            }));
    }

    private boolean has(List<String> patterns, String material, int count) {
        boolean carried = TrimCatalog.carries(material, count);
        return patterns.stream().allMatch(pattern -> this.plan.hasMaterial(pattern, material, carried));
    }

    /** A piece's name, trim and material. */
    static List<Component> pieceTooltip(ItemStack piece) {
        var lines = new ArrayList<Component>();
        lines.add(piece.getHoverName());
        var trim = piece.get(DataComponents.TRIM);
        if (trim != null) {
            lines.add(trim.pattern().value().copyWithStyle(trim.material()));
            lines.add(trim.material().value().description());
        }
        return lines;
    }

    // ---------------------------------------------------------------- state

    private ItemStack piece(Slot slot) {
        return TrimCatalog.preview(slot, this.loadout.base(), this.loadout.pick(slot));
    }

    @Override
    protected ItemStack shown(EquipmentSlot place) {
        if (place != EquipmentSlot.MAINHAND) {
            return this.piece(Slot.armor().stream().filter(slot -> TrimCatalog.equipment(slot) == place).findFirst().orElseThrow());
        }
        return this.slot != null && this.slot.tool ? this.piece(this.slot) : ItemStack.EMPTY;
    }

    /** The slots a click changes. */
    private List<Slot> slots() {
        return this.slot == null ? Slot.armor() : List.of(this.slot);
    }

    /** The materials on those slots, or the one the next trim gets. */
    private List<String> materials() {
        var trimmed = this.slots().stream().map(this.loadout::pick).filter(pick -> !pick.isEmpty()).toList();
        if (trimmed.isEmpty()) return this.material == null ? List.of() : List.of(this.material);
        return trimmed.stream().map(Pick::material).filter(Objects::nonNull).toList();
    }

    /** Picks a material, or any material if it was picked already. */
    private void pickMaterial(String material) {
        var used = this.materials();
        this.material = !used.isEmpty() && used.stream().allMatch(material::equals) ? null : material;
        this.change(() -> this.loadout.setMaterial(this.slots(), this.material));
    }

    // ---------------------------------------------------------------- name

    private void rename() {
        if (this.name.getValue().equals(this.loadout.name())) return;
        this.name.setValue(this.plan.rename(this.loadout, this.name.getValue()));
        TrimStore.save();
    }

    @Override
    public void tick() {
        if (!this.name.isFocused()) this.rename();
        super.tick();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.name.isFocused() && event.isConfirmation()) {
            this.name.setFocused(false);
            return true;
        }
        return super.keyPressed(event);
    }

    /** Runs however the screen is left, trim pages included. */
    @Override
    public void removed() {
        this.rename();
        super.removed();
    }
}
