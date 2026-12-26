package net.nosam08.enchantmaxxing.trims;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;

/** One thing a task needs and its checkbox: the gear, the template or the material. */
final class TrimNeed {

    private static final int TINT = 0xD0404040;

    final ItemStack icon;
    final List<Component> tooltip;
    /** The trim to look up for this, if it is a template. */
    @Nullable final String pattern;
    private final TrimPlan plan;
    private final Task task;
    /** Null for the template. */
    @Nullable private final Step step;
    /** The item's own picture, or null if it isn't a flat one. */
    @Nullable private final Identifier picture;

    private TrimNeed(TrimPlan plan, Task task, @Nullable Step step, ItemStack icon, List<Component> tooltip) {
        this.plan = plan;
        this.task = task;
        this.step = step;
        this.pattern = step == null ? task.pattern() : null;
        this.icon = icon;
        this.tooltip = tooltip;
        var picture = BuiltInRegistries.ITEM.getKey(icon.getItem()).withPath(path -> "textures/item/" + path + ".png");
        this.picture = Minecraft.getInstance().getResourceManager().getResource(picture).isPresent() ? picture : null;
    }

    /** The gear, the template and the material. */
    static List<TrimNeed> of(TrimPlan plan, Task task) {
        var gear = task.isDone() ? TrimCatalog.trimmed(task) : TrimCatalog.item(task.gear());
        var material = TrimCatalog.materialItem(task.material());
        return List.of(
            new TrimNeed(plan, task, Step.GEAR, gear, List.of(gear.getHoverName())),
            new TrimNeed(plan, task, null, TrimCatalog.template(task.pattern()), TrimCatalog.patternTooltip(task.pattern())),
            new TrimNeed(plan, task, Step.MATERIAL, material, List.of(material.getHoverName())));
    }

    Component name() {
        return this.tooltip.getFirst();
    }

    boolean checked() {
        return this.step == null ? this.task.isDone() || this.plan.isFound(this.pattern)
            : TrimCatalog.has(this.plan, this.task, this.step);
    }

    /** Checks or unchecks it. Unchecking anything in a finished task says it isn't finished after all. */
    void toggle() {
        if (this.task.isDone()) this.task.undo();
        else if (this.step == null) this.plan.toggleFound(this.pattern);
        else this.task.set(this.step, !this.checked(), TrimCatalog.carries(this.plan, this.task, this.step));
    }

    /** Grays the item drawn there, in its own shape if it is a flat one. */
    void gray(GuiGraphicsExtractor context, int x, int y) {
        if (this.picture == null) context.fill(x, y, x + 16, y + 16, TINT);
        else context.blit(GuiPipeline.TEXTURED, this.picture, x, y, 0, 0, 16, 16, 16, 16, TINT);
    }
}
