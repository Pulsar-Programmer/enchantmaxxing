package net.nosam08.enchantmaxxing.trims;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** A screen with an armor stand to drag around, choices on its left and more on its right. */
abstract class TrimStudio extends TrimScreen {

    static final int COLUMNS = 6;
    private static final int SCROLLBAR = 4;

    private final ArmorStandComponent stand = new ArmorStandComponent(this::shown);
    /** The scrolling column on the left. Kept, so refilling it doesn't lose the scroll position. */
    private final FlowLayout choices = TrimWidgets.column();
    private final ScrollContainer<FlowLayout> scroller =
        UIContainers.verticalScroll(Sizing.content(), Sizing.fixed(0), this.choices);

    protected TrimStudio(@Nullable Screen parent) {
        super(parent);
        this.choices.margins(Insets.right(SCROLLBAR));
        this.scroller.scrollbarThiccness(SCROLLBAR).scrollbar(ScrollContainer.Scrollbar.vanilla());
        this.scroller.verticalAlignment(VerticalAlignment.CENTER);
        this.scroller.margins(Insets.right(GAP));
    }

    /** What the stand wears or holds there. */
    protected abstract ItemStack shown(EquipmentSlot slot);

    protected abstract void fillChoices(FlowLayout choices);

    /** The column right of the stand. */
    protected abstract UIComponent side();

    @Override
    protected void fill() {
        this.choices.clearChildren();
        this.fillChoices(this.choices);

        var row = TrimWidgets.row();
        row.child(this.scroller);
        row.child(this.stand);
        row.child(this.side().margins(Insets.left(GAP)));
        this.panel.child(row);

        int taken = COLUMNS * TrimCell.SIZE + SCROLLBAR + 2 * TrimCell.SIZE + 6 * GAP;
        var height = Sizing.fixed(Math.clamp(this.height - 4 * GAP, 100, 260));
        this.scroller.verticalSizing(height);
        this.stand.sizing(Sizing.fixed(Math.clamp(this.width - taken, 60, 180)), height);
    }

    protected static UIComponent materialGrid(Predicate<String> picked, Consumer<String> pick) {
        return TrimWidgets.grid(TrimCatalog.materials().keySet().stream().map(material -> {
            var icon = TrimCatalog.materialItem(material);
            return new TrimCell(icon, List.of(icon.getHoverName()))
                .picked(() -> picked.test(material)).onLeft(() -> pick.accept(material));
        }).toList(), COLUMNS);
    }

    /** What the trims are shown on: your own gear, or a set of one material. */
    protected static UIComponent baseGrid(Predicate<String> picked, Consumer<String> pick) {
        return TrimWidgets.grid(TrimPlan.BASES.stream().map(base -> {
            boolean worn = base.equals(TrimPlan.WORN);
            var icon = worn ? new ItemStack(Items.ARMOR_STAND) : TrimCatalog.item("minecraft:" + base + "_chestplate");
            return new TrimCell(icon, List.of(worn ? Component.translatable("enchantify.trims.worn") : icon.getHoverName()))
                .picked(() -> picked.test(base)).onLeft(() -> pick.accept(base));
        }).toList(), COLUMNS);
    }
}
