package net.nosam08.enchantmaxxing.trims;

import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** One thing a task needs and its checkbox: the gear, the template or the material. */
final class TrimNeed {

    private static final int TINT = 0xD0404040;

    final ItemStack icon;
    final List<Component> tooltip;
    /** The trim to look up for this, if it is a template. */
    @Nullable final String pattern;
    /** Whether you have it, and where it was seen. */
    final Row row;
    private final TrimScreen screen;
    private final Task task;
    private final Step step;
    /** The item's own picture, or null if it isn't a flat one. */
    @Nullable private final Identifier picture;

    private TrimNeed(TrimScreen screen, Task task, Step step, ItemStack icon, List<Component> tooltip) {
        this.screen = screen;
        this.task = task;
        this.step = step;
        this.pattern = step == Step.TEMPLATE ? task.pattern() : null;
        this.icon = icon;
        this.tooltip = tooltip;
        this.row = screen.plan.row(task, step, this.carried(), LabsConfig.autocheck);
        var picture = BuiltInRegistries.ITEM.getKey(icon.getItem()).withPath(path -> "textures/item/" + path + ".png");
        this.picture = Minecraft.getInstance().getResourceManager().getResource(picture).isPresent() ? picture : null;
    }

    /** The gear, the template and the material. */
    static List<TrimNeed> of(TrimScreen screen, Task task) {
        var gear = task.isDone() ? TrimCatalog.trimmed(task) : TrimCatalog.item(task.gear());
        var material = TrimCatalog.materialItem(task.material());
        return List.of(
            new TrimNeed(screen, task, Step.GEAR, gear, List.of(gear.getHoverName())),
            new TrimNeed(screen, task, Step.TEMPLATE, TrimCatalog.template(task.pattern()), TrimCatalog.patternTooltip(task.pattern())),
            new TrimNeed(screen, task, Step.MATERIAL, material, List.of(material.getHoverName())));
    }

    private int carried() {
        return this.screen.carried.getOrDefault(this.step, Map.of()).getOrDefault(this.task.need(this.step), 0);
    }

    Component name() {
        return this.tooltip.getFirst();
    }

    /** Left click marks it ready and right click partial, like a book. */
    <C extends UIComponent> C clickable(C component) {
        return TrimWidgets.onClick(component, () -> this.toggle(Status.READY), () -> this.toggle(Status.PARTIAL));
    }

    void toggle(Status target) {
        this.screen.change(() -> this.screen.plan.toggle(this.task, this.step, this.carried(), LabsConfig.autocheck, target));
    }

    /** Grays the item drawn there, in its own shape if it is a flat one. */
    void gray(GuiGraphicsExtractor context, int x, int y) {
        if (this.picture == null) context.fill(x, y, x + 16, y + 16, TINT);
        else context.blit(GuiPipeline.TEXTURED, this.picture, x, y, 0, 0, 16, 16, 16, 16, TINT);
    }
}
