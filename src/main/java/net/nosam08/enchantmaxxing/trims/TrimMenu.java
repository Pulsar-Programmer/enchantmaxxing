package net.nosam08.enchantmaxxing.trims;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** Your trim tasks, laid out like the Anvil Ordering Menu. */
final class TrimMenu extends TrimScreen {

    private final FlowLayout tasks = TrimWidgets.column();
    private final ScrollContainer<FlowLayout> scroller =
        UIContainers.verticalScroll(Sizing.content(), Sizing.expand(), this.tasks);

    TrimMenu(@Nullable Screen parent) {
        super(parent);
        this.panel.sizing(Sizing.fill(85), Sizing.fill(85));
        this.panel.horizontalAlignment(HorizontalAlignment.CENTER);
        this.tasks.horizontalAlignment(HorizontalAlignment.CENTER);
        this.tasks.margins(Insets.horizontal(6));
        this.scroller.scrollbarThiccness(4).scrollbar(ScrollContainer.Scrollbar.vanilla());
        this.scroller.verticalAlignment(VerticalAlignment.CENTER);
    }

    @Override
    protected void fill() {
        this.tasks.clearChildren();
        for (var task : this.plan.tasks()) this.tasks.child(this.row(task));
        this.panel.child(this.scroller);
        var buttons = TrimWidgets.row();
        buttons.child(UIComponents.button(Component.translatable("enchantify.trims.new"),
            button -> this.open(new TrimTaskMenu(this))));
        buttons.child(UIComponents.button(Component.translatable("enchantify.trims.preview"),
            button -> this.open(new TrimStandMenu(this))).active(!this.plan.tasks().isEmpty()).margins(Insets.left(4)));
        this.panel.child(buttons.margins(Insets.top(4)));
    }

    private UIComponent row(Task task) {
        var row = TrimWidgets.row();
        row.child(TrimWidgets.icon("●", 0xFF40FF40, "enchantify.trims.preview", () -> this.open(new TrimPageMenu(task, this)))
            .margins(Insets.horizontal(2)));
        if (!LabsConfig.inline) {
            row.child(TrimWidgets.icon("☑", 0xFF55FF55, "gui.enchantify.task.checklist", () -> this.open(new TrimChecklistMenu(task, this)))
                .margins(Insets.horizontal(2)));
        }
        row.child(new TrimTaskRow(task, this));
        row.child(TrimWidgets.icon("✕", 0xFFFF0000, "gui.enchantify.task.cancel", () -> this.change(() -> this.plan.remove(task)))
            .margins(Insets.horizontal(2)));
        return row.margins(Insets.vertical(2));
    }
}
