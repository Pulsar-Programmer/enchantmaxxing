package net.nosam08.enchantmaxxing.trims;

import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * One trim: where it is found, what else is there, how to copy it, and an armor stand to drag around
 * that shows it. For a task the stand wears that piece with the rest of your armor.
 */
final class TrimPageMenu extends TrimScreen {

    private static final int COLUMNS = 6;
    private static final int SCROLLBAR = 4;
    /** What a trim is shown on when there is no task. */
    private static final String BASE = "minecraft:netherite_";

    private final String pattern;
    /** The gear of the task this previews, or null for the trim itself. */
    @Nullable private final String gear;
    private String material = "minecraft:gold";

    private final ArmorStandComponent stand = new ArmorStandComponent(this::shown);
    /** The scrolling column on the left. Kept, so refilling it doesn't lose the scroll position. */
    private final FlowLayout facts = TrimWidgets.column();
    private final ScrollContainer<FlowLayout> scroller =
        UIContainers.verticalScroll(Sizing.content(), Sizing.fixed(0), this.facts);

    TrimPageMenu(String pattern, @Nullable Screen parent) {
        this(pattern, null, parent);
    }

    TrimPageMenu(Task task, @Nullable Screen parent) {
        this(task.pattern(), task.gear(), parent);
        this.material = task.material();
    }

    private TrimPageMenu(String pattern, @Nullable String gear, @Nullable Screen parent) {
        super(parent);
        this.pattern = pattern;
        this.gear = gear;
        this.facts.margins(Insets.right(SCROLLBAR + 2));
        this.scroller.scrollbarThiccness(SCROLLBAR).scrollbar(ScrollContainer.Scrollbar.vanilla());
        this.scroller.verticalAlignment(VerticalAlignment.CENTER);
        this.scroller.margins(Insets.right(GAP));
    }

    @Override
    protected void fill() {
        this.facts.clearChildren();
        this.fillFacts();
        var row = TrimWidgets.row();
        row.child(this.scroller);
        row.child(this.stand);
        this.panel.child(row);

        var height = Sizing.fixed(Math.clamp(this.height - 4 * GAP, 100, 260));
        this.scroller.verticalSizing(height);
        this.stand.sizing(Sizing.fixed(Math.clamp(this.width / 3, 80, 180)), height);
    }

    private void fillFacts() {
        var title = TrimWidgets.row();
        title.child(UIComponents.item(TrimCatalog.template(this.pattern)));
        title.child(TrimWidgets.label(TrimCatalog.patternName(this.pattern), TrimWidgets.WHITE).margins(Insets.left(4)));
        this.facts.child(title);
        this.facts.child(TrimWidgets.toggle("enchantify.trims.found", this.plan.isFound(this.pattern),
            () -> this.change(() -> this.plan.toggleFound(this.pattern))).margins(Insets.top(4)));

        for (var source : TrimCatalog.sources(this.pattern)) this.facts.child(this.source(source).margins(Insets.top(GAP)));

        var copying = this.copying();
        if (copying != null) this.facts.child(copying.margins(Insets.top(GAP)));

        this.facts.child(TrimWidgets.materials(this.material, material -> {
            this.material = material;
            this.refresh();
        }, COLUMNS).margins(Insets.top(GAP)));
        if (this.gear == null && !(this.parent instanceof TrimTaskMenu)) {
            this.facts.child(UIComponents.button(Component.translatable("enchantify.trims.new"),
                button -> this.open(new TrimTaskMenu(null, this.pattern, this.parent))).margins(Insets.top(GAP)));
        }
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
                .done(this.plan.isFound(other))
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

    private ItemStack shown(EquipmentSlot place) {
        if (this.gear != null && TrimPiece.of(this.gear).place == place) {
            return TrimCatalog.trimmed(this.gear, this.pattern, this.material);
        }
        if (this.gear != null) {
            return place == EquipmentSlot.MAINHAND ? ItemStack.EMPTY : this.minecraft.player.getItemBySlot(place);
        }
        var piece = TrimCatalog.isTool(this.pattern) ? TrimPiece.SWORD : TrimPiece.HELMET;
        if (!piece.tool() && place != EquipmentSlot.MAINHAND) {
            piece = TrimPiece.armor().stream().filter(armor -> armor.place == place).findFirst().orElseThrow();
        }
        return piece.place != place ? ItemStack.EMPTY
            : TrimCatalog.trimmed(BASE + piece.name().toLowerCase(Locale.ROOT), this.pattern, this.material);
    }
}
