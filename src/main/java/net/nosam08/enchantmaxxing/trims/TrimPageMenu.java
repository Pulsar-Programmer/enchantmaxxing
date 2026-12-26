package net.nosam08.enchantmaxxing.trims;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Pick;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Slot;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;

/** One trim: where it is found, what else is there, how to copy it, and how it looks in any material. */
final class TrimPageMenu extends TrimStudio {

    private final String pattern;
    private final boolean tool;
    private String material = "minecraft:gold";
    private String base = TrimPlan.WORN;
    /** The tool the stand holds, for tool trims. */
    private Slot held = Slot.SWORD;

    TrimPageMenu(String pattern, @Nullable Screen parent) {
        super(parent);
        this.pattern = pattern;
        this.tool = TrimCatalog.isTool(pattern);
    }

    @Override
    protected void fillChoices(FlowLayout choices) {
        var title = TrimWidgets.row();
        title.child(UIComponents.item(TrimCatalog.template(this.pattern)));
        title.child(TrimWidgets.label(TrimCatalog.patternName(this.pattern), TrimWidgets.WHITE).margins(Insets.left(4)));
        choices.child(title);

        var ticks = TrimWidgets.row();
        ticks.child(TrimWidgets.toggle("enchantify.trims.found", this.plan.isFound(this.pattern),
            () -> this.change(() -> this.plan.toggleFound(this.pattern))));
        ticks.child(TrimWidgets.toggle("enchantify.trims.todo", this.plan.isWanted(this.pattern),
            () -> this.change(() -> this.plan.toggleWanted(this.pattern))).margins(Insets.left(10)));
        choices.child(ticks.margins(Insets.top(4)));

        for (var source : TrimCatalog.sources(this.pattern)) choices.child(this.source(source).margins(Insets.top(GAP)));

        var copying = this.copying();
        if (copying != null) choices.child(copying.margins(Insets.top(GAP)));

        choices.child(materialGrid(this.material::equals, material -> {
            this.material = material;
            this.refresh();
        }).margins(Insets.top(GAP)));
        choices.child(baseGrid(this.base::equals, base -> {
            this.base = base;
            this.refresh();
        }).margins(Insets.top(GAP)));
    }

    /** The structure with the odds under its name, then the other templates found there. */
    private UIComponent source(TrimFacts.Source source) {
        var structure = source.structure();
        var tooltip = TrimCatalog.structureTooltip(source);
        var icon = UIComponents.item(TrimCatalog.structureIcon(structure));
        icon.tooltip(tooltip);
        var name = TrimWidgets.label(structure.name(), TrimCatalog.dimensionColor(structure));
        name.tooltip(tooltip);
        var odds = TrimWidgets.label(TrimCatalog.odds(source), TrimWidgets.MUTED);
        odds.tooltip(tooltip);

        var text = TrimWidgets.column();
        text.child(name);
        if (!TrimCatalog.odds(source).isEmpty()) text.child(odds.margins(Insets.top(1)));
        text.margins(Insets.left(4));

        var top = TrimWidgets.row();
        top.child(icon);
        top.child(text);

        var others = TrimCatalog.facts().patternsFoundIn(structure.id()).stream()
            .filter(other -> !other.equals(this.pattern) && TrimCatalog.patterns().contains(other))
            .map(other -> new TrimCell(TrimCatalog.template(other), List.of(TrimCatalog.patternName(other)))
                .done(() -> this.plan.isFound(other))
                .onLeft(() -> this.open(new TrimPageMenu(other, this.parent)))).toList();

        var block = TrimWidgets.column();
        block.child(top);
        if (!others.isEmpty()) block.child(TrimWidgets.grid(others, COLUMNS).margins(Insets.top(2)));
        return block;
    }

    /** What copying the template takes, or null if that isn't known. */
    @Nullable
    private UIComponent copying() {
        var facts = TrimCatalog.facts().pattern(this.pattern);
        var block = facts == null ? ItemStack.EMPTY : TrimCatalog.item(facts.duplicateWith());
        if (block.isEmpty()) return null;
        var template = TrimCatalog.template(this.pattern);
        var row = TrimWidgets.row();
        row.child(ingredient(template));
        row.child(ingredient(new ItemStack(Items.DIAMOND, 7)));
        row.child(ingredient(block));
        row.child(TrimWidgets.label(" → ", TrimWidgets.MUTED));
        row.child(ingredient(template.copyWithCount(2)));
        return row;
    }

    private static UIComponent ingredient(ItemStack stack) {
        var icon = UIComponents.item(stack).showOverlay(true);
        icon.tooltip(stack.getHoverName());
        return icon.margins(Insets.right(4));
    }

    @Override
    protected UIComponent side() {
        var slots = this.tool ? Slot.tools() : Slot.armor();
        return TrimWidgets.grid(slots.stream().map(slot -> new TrimCell(this.piece(slot), LoadoutMenu.pieceTooltip(this.piece(slot)))
            .picked(() -> this.tool && slot == this.held)
            .onLeft(() -> this.held = slot)).toList(), 1);
    }

    private ItemStack piece(Slot slot) {
        return TrimCatalog.preview(slot, this.base, new Pick(this.pattern, this.material));
    }

    @Override
    protected ItemStack shown(EquipmentSlot place) {
        if (place == EquipmentSlot.MAINHAND) return this.tool ? this.piece(this.held) : ItemStack.EMPTY;
        if (this.tool) return ItemStack.EMPTY;
        return this.piece(Slot.armor().stream().filter(slot -> TrimCatalog.equipment(slot) == place).findFirst().orElseThrow());
    }
}
