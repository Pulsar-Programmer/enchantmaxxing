package net.nosam08.enchantmaxxing.trims;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.nosam08.enchantmaxxing.aom.MergePair;
import net.nosam08.enchantmaxxing.checklist.CheckBox;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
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
 * A trim task as an anvil order: the gear, its template and the material. With Labs "Inline" each has
 * its checkbox right above, where it doesn't cover the item. What is checked turns gray, and so does
 * a group once everything in it is.
 */
final class TrimTaskRow extends FlowLayout {

    private static final int GAP = 1;

    private final boolean inline = LabsConfig.inline;
    private final Map<UIComponent, TrimNeed> needs = new LinkedHashMap<>();

    TrimTaskRow(Task task, TrimScreen screen) {
        super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
        var items = TrimNeed.of(screen, task).stream().map(need -> this.item(need, screen)).toList();
        var order = new MergePair(new MergePair(items.get(0), items.get(1)), items.get(2));
        this.child(order);
        if (!this.inline) return;
        this.gray(order);
        this.padding(Insets.vertical(CheckBox.SIZE + GAP)); // Below as well, to keep the order level with the symbols beside it.
        this.cursorStyle(CursorStyle.HAND);
    }

    private UIComponent item(TrimNeed need, TrimScreen screen) {
        var item = UIComponents.item(need.icon);
        item.tooltip(need.tooltip);
        item.margins(Insets.both(1, 0));
        this.needs.put(item, need);
        if (this.inline) return need.clickable(item);
        if (need.pattern == null) return item;
        Runnable page = () -> screen.open(new TrimPageMenu(need.pattern, screen));
        return TrimWidgets.onClick(item, page, page);
    }

    private void gray(UIComponent component) {
        if (!(component instanceof ParentUIComponent group)) return;
        Surface unfinished = group.surface();
        group.surface((context, c) -> (this.checked(group) ? Surface.PANEL_INSET_GRAY : unfinished).draw(context, group));
        for (var child : group.children()) this.gray(child);
    }

    private boolean checked(UIComponent component) {
        return component instanceof ParentUIComponent group
            ? group.children().stream().allMatch(this::checked) : this.needs.get(component).row.done();
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        super.draw(context, mouseX, mouseY, partialTicks, delta);
        if (!this.inline) return;
        this.needs.forEach((item, need) -> {
            if (need.row.done()) need.gray(context, item.x(), item.y());
            CheckBox.draw(context, item.x() + (item.width() - CheckBox.SIZE + 1) / 2, this.y,
                need.row.status(), false);
        });
    }

    /** A click on a checkbox counts as one on the item below it. */
    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (!this.inline || click.y() >= this.y + CheckBox.SIZE + GAP) return super.onMouseDown(click, doubled);
        return this.needs.keySet().stream()
            .anyMatch(item -> click.x() >= item.x() && click.x() < item.x() + item.width() && item.onMouseDown(click, doubled));
    }
}
