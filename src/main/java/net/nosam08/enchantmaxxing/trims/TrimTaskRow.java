package net.nosam08.enchantmaxxing.trims;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.aom.MergePair;
import net.nosam08.enchantmaxxing.checklist.CheckBox;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;

/**
 * A trim task as an anvil order: the gear, its template and the material, each with its checkbox
 * right above, where it doesn't cover the item. A group turns gray once everything in it is checked.
 */
final class TrimTaskRow extends FlowLayout {

    private static final int GAP = 1;

    private final UIComponent order;
    /** Each item's check. */
    private final Map<UIComponent, BooleanSupplier> checks = new LinkedHashMap<>();

    TrimTaskRow(Task task, TrimScreen screen) {
        super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
        var plan = screen.plan;
        Runnable page = () -> screen.open(new TrimPageMenu(task.pattern(), screen));

        var stack = task.isDone() ? TrimCatalog.trimmed(task) : TrimCatalog.item(task.gear());
        var gear = this.item(stack, List.of(stack.getHoverName()), () -> TrimCatalog.has(plan, task, Step.GEAR),
            () -> screen.change(() -> tick(plan, task, Step.GEAR)), null);
        var template = this.item(TrimCatalog.template(task.pattern()), TrimCatalog.patternTooltip(task.pattern()),
            () -> task.isDone() || plan.isFound(task.pattern()), () -> screen.change(() -> {
                if (task.isDone()) task.undo();
                else plan.toggleFound(task.pattern());
            }), page);
        var ingredient = TrimCatalog.materialItem(task.material());
        var material = this.item(ingredient, List.of(ingredient.getHoverName()), () -> TrimCatalog.has(plan, task, Step.MATERIAL),
            () -> screen.change(() -> tick(plan, task, Step.MATERIAL)), null);

        this.order = new MergePair(new MergePair(gear, template), material);
        this.child(this.order);
        this.padding(Insets.vertical(CheckBox.SIZE + GAP)); // Below as well, to keep the order level with the symbols beside it.
        this.cursorStyle(CursorStyle.HAND);
        this.gray(this.order);
    }

    /** Unticking anything in a finished task says it isn't finished after all. */
    private static void tick(TrimPlan plan, Task task, Step step) {
        if (task.isDone()) task.undo();
        else task.set(step, !TrimCatalog.has(plan, task, step), TrimCatalog.carries(plan, task, step));
    }

    private UIComponent item(ItemStack stack, List<Component> tooltip, BooleanSupplier check, Runnable left, Runnable right) {
        var item = UIComponents.item(stack);
        item.tooltip(tooltip);
        item.margins(Insets.both(1, 0));
        this.checks.put(item, check);
        return TrimWidgets.onClick(item, left, right);
    }

    private void gray(UIComponent component) {
        if (!(component instanceof ParentUIComponent group)) return;
        Surface unfinished = group.surface();
        group.surface((context, c) -> (this.done(group) ? Surface.PANEL_INSET_GRAY : unfinished).draw(context, group));
        for (var child : group.children()) this.gray(child);
    }

    private boolean done(UIComponent component) {
        return component instanceof ParentUIComponent group
            ? group.children().stream().allMatch(this::done) : this.checks.get(component).getAsBoolean();
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        super.draw(context, mouseX, mouseY, partialTicks, delta);
        this.checks.forEach((item, check) -> CheckBox.draw(context, item.x() + (item.width() - CheckBox.SIZE + 1) / 2,
            this.y, check.getAsBoolean() ? Status.READY : Status.NEEDED, false));
    }

    /** A click on a checkbox counts as one on the item below it. */
    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (click.y() >= this.y + CheckBox.SIZE + GAP) return super.onMouseDown(click, doubled);
        return this.checks.keySet().stream()
            .anyMatch(item -> click.x() >= item.x() && click.x() < item.x() + item.width() && item.onMouseDown(click, doubled));
    }
}
