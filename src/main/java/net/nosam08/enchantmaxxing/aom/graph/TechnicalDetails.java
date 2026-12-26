package net.nosam08.enchantmaxxing.aom.graph;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ItemComponent;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * What Labs "Technical AOM Graph" adds around the graph: the plan's figures, the work penalty
 * ladder, the legend and the steps table.
 */
final class TechnicalDetails {

    /** Step table column widths: step, left, right, enchantments, penalty, cost, penalty after. */
    private static final int[] COLUMNS = {14, 34, 34, 40, 42, 34, 26};
    private static final int ROW_HEIGHT = 20;
    /** Space between the table's edge and its cells. */
    private static final int PADDING = 4;
    private static final int SOFT = 0xFF6A6A6A;

    private final PlanItems items;
    private final AnvilPlan plan;
    private final StepFocus focus;

    TechnicalDetails(PlanItems items, StepFocus focus) {
        this.items = items;
        this.plan = items.plan;
        this.focus = focus;
    }

    /** The plan's figures, one chip each, like the summary line of a wiki guide. */
    UIComponent stats(int level) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);

        int total = this.plan.total();
        int max = this.plan.max_step();
        row.child(chip("total", total, level >= total ? GraphStyle.ANVIL_GREEN : GraphStyle.RED));
        row.child(chip("steps", this.plan.steps.size(), GraphStyle.TEXT));
        row.child(chip("rounds", this.plan.rounds(), GraphStyle.TEXT));
        row.child(chip("biggest", max, this.plan.rules.too_expensive(max) ? GraphStyle.RED : GraphStyle.ANVIL_GREEN));
        row.child(chip("wp", this.plan.final_pwp(), GraphStyle.WP));
        row.margins(Insets.bottom(4));
        return row;
    }

    /** A summary chip: {@code gui.enchantify.graph.stat.<key>} as its label, then the value. */
    private static UIComponent chip(String key, int value, int color) {
        FlowLayout chip = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        chip.surface(GraphStyle.CHIP);
        chip.padding(Insets.of(3, 2, 4, 4));
        chip.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent k = UIComponents.label(GraphStyle.tr("stat." + key)).color(Color.ofArgb(GraphStyle.MUTED)).shadow(true);
        LabelComponent v = UIComponents.label(Component.literal(String.valueOf(value))).color(Color.ofArgb(color)).shadow(true);
        v.margins(Insets.left(4));
        chip.child(k);
        chip.child(v);
        chip.margins(Insets.right(4));
        return chip;
    }

    /** The work penalty ladder (0, 1, 3, 7, 15, 31, 63), marking where the item starts and ends. */
    UIComponent ladder() {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent heading = UIComponents.label(GraphStyle.tr("ladder")).color(Color.ofArgb(GraphStyle.TITLE));
        heading.margins(Insets.right(4));
        row.child(heading);

        int start = AnvilPlan.uses(this.plan.start_pwp);
        int end = AnvilPlan.uses(this.plan.final_pwp());
        for (int uses = 0; uses <= 6; uses++) {
            int pwp = AnvilPlan.penalty_after(uses);
            boolean now = uses == end;
            int color = uses > end ? GraphStyle.MUTED : uses == start ? GraphStyle.WP : GraphStyle.TEXT;
            if (now) color = GraphStyle.GOLD;

            FlowLayout cell = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            cell.surface(now ? GraphStyle.CHIP.and(Surface.outline(GraphStyle.GOLD)) : GraphStyle.CHIP);
            cell.padding(Insets.of(2, 1, 3, 3));
            LabelComponent text = UIComponents.label(Component.literal(String.valueOf(pwp)))
                .color(Color.ofArgb(this.plan.rules.too_expensive(pwp + 1L) && uses > end ? GraphStyle.RED : color)).shadow(true);
            cell.child(text);
            row.child(cell);
            if (uses < 6) {
                row.child(UIComponents.label(Component.literal(" \u203a ")).color(Color.ofArgb(SOFT)));
            }
        }
        row.margins(Insets.bottom(4));
        return row;
    }

    /** What the graph's colors mean. */
    UIComponent legend() {
        var text = Component.empty()
            .append(Component.literal("\u25a0 ").withColor(GraphStyle.rgb(GraphStyle.TARGET_LINE)))
            .append(GraphStyle.tr("legend.left").withColor(GraphStyle.rgb(SOFT)))
            .append(Component.literal("  "))
            .append(Component.literal("\u25a0 ").withColor(GraphStyle.rgb(GraphStyle.SACRIFICE_LINE)))
            .append(GraphStyle.tr("legend.right").withColor(GraphStyle.rgb(SOFT)))
            .append(Component.literal("  "))
            .append(Component.literal("\u25a0 ").withColor(GraphStyle.rgb(GraphStyle.OBJECT_FRAME)))
            .append(GraphStyle.tr("legend.item").withColor(GraphStyle.rgb(SOFT)))
            .append(Component.literal("  "))
            .append(Component.literal("\u25a0 ").withColor(0x3F9F10))
            .append(GraphStyle.tr("legend.cost").withColor(GraphStyle.rgb(SOFT)));
        LabelComponent label = UIComponents.label(text);
        label.margins(Insets.top(3));
        return label;
    }

    static int table_width() {
        int w = 0;
        for (int c : COLUMNS) w += c;
        return w;
    }

    /** The wiki-style steps table: one row per anvil use, grouped by round, with a total row. */
    UIComponent table() {
        FlowLayout table = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        table.surface(GraphStyle.WELL);
        table.padding(Insets.of(PADDING));

        table.child(this.row(0, null, List.of(
            head("step"), head("left"), head("right"), head("ench"), head("penalty"), head("cost"), head("wp")), null));

        int round = 0, ench_sum = 0, penalty_sum = 0;
        for (AnvilPlan.Node step : this.plan.steps) {
            if (step.round != round) {
                round = step.round;
                LabelComponent heading = UIComponents.label(GraphStyle.tr("column.round", round))
                    .color(Color.ofArgb(GraphStyle.MUTED));
                heading.margins(Insets.of(3, 1, 2, 0));
                table.child(heading);
            }
            ench_sum += step.enchant_cost;
            penalty_sum += step.target_pwp + step.sacrifice_pwp;
            var tip = GraphContainer.step_tooltip(this.items, step);
            table.child(this.row(step.step, step, List.of(
                colored(String.valueOf(step.step), GraphStyle.STEP),
                this.input(step.target),
                this.input(step.sacrifice),
                text(String.valueOf(step.enchant_cost), GraphStyle.TEXT),
                text(step.target_pwp + " + " + step.sacrifice_pwp, GraphStyle.TEXT),
                colored(String.valueOf(step.cost), step.too_expensive() ? GraphStyle.RED : GraphStyle.ANVIL_GREEN),
                colored(String.valueOf(step.pwp), GraphStyle.WP)), tip));
        }

        var rule = UIComponents.box(Sizing.fixed(table_width()), Sizing.fixed(1)).color(Color.ofArgb(0x60FFFFFF));
        rule.margins(Insets.vertical(2));
        table.child(rule);

        int total = this.plan.total();
        table.child(this.row(-1, null, List.of(
            text(""), head("total"), text(""),
            text(String.valueOf(ench_sum), GraphStyle.TEXT),
            text(String.valueOf(penalty_sum), GraphStyle.TEXT),
            colored(String.valueOf(total), this.plan.rules.too_expensive(this.plan.max_step()) ? GraphStyle.RED : GraphStyle.ANVIL_GREEN),
            colored(String.valueOf(this.plan.final_pwp()), GraphStyle.WP)), null));
        return table;
    }

    /** One table row of fixed-width cells. {@code step} > 0 makes it a step row that highlights with the graph. */
    private FlowLayout row(int step, @Nullable AnvilPlan.Node node, List<UIComponent> cells, @Nullable List<Component> tooltip) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.fixed(step == 0 ? 12 : ROW_HEIGHT));
        row.verticalAlignment(VerticalAlignment.CENTER);
        for (int i = 0; i < cells.size(); i++) {
            FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(COLUMNS[i]), Sizing.fill());
            cell.horizontalAlignment(HorizontalAlignment.CENTER);
            cell.verticalAlignment(VerticalAlignment.CENTER);
            UIComponent content = cells.get(i);
            cell.child(content);
            cell.tooltip(tooltip);
            if (!(content instanceof ItemComponent)) content.tooltip(tooltip); // item icons keep the item's own tooltip
            row.child(cell);
        }
        row.tooltip(tooltip);

        if (step > 0) {
            StepFocus focus = this.focus;
            row.surface((context, c) -> {
                // Edge to edge inside the table's one-pixel border, so the band never looks cut off.
                int left = c.x() - PADDING + 1, right = c.x() + c.width() + PADDING - 1;
                int top = c.y(), bottom = c.y() + c.height();
                if (focus.step() == step) {
                    context.fill(left, top, right, bottom, 0x40FFD84A);
                    context.fill(left, top, right, top + 1, GraphStyle.GOLD);
                    context.fill(left, bottom - 1, right, bottom, GraphStyle.GOLD);
                    context.fill(left, top + 1, left + 1, bottom - 1, GraphStyle.GOLD);
                    context.fill(right - 1, top + 1, right, bottom - 1, GraphStyle.GOLD);
                } else if (step % 2 == 0) {
                    context.fill(left, top, right, bottom, GraphStyle.ROW_ALT);
                }
                if (focus.step() != step && node != null && node.too_expensive()) {
                    context.fill(left, top, left + 1, bottom, GraphStyle.RED);
                }
            });
            row.mouseEnter().subscribe(() -> focus.table_step = step);
            row.mouseLeave().subscribe(() -> {
                if (focus.table_step == step) focus.table_step = 0;
            });
        }
        return row;
    }

    /** An input of a step: its icon, plus the step that made it when it isn't a raw ingredient. */
    private UIComponent input(AnvilPlan.Node node) {
        FlowLayout cell = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        cell.verticalAlignment(VerticalAlignment.CENTER);
        cell.child(UIComponents.item(this.items.stack(node)).showOverlay(true).setTooltipFromStack(true));
        if (!node.is_leaf()) {
            LabelComponent from = UIComponents.label(Component.literal("#" + node.step)).color(Color.ofArgb(GraphStyle.MUTED));
            from.margins(Insets.left(1));
            cell.child(from);
        }
        return cell;
    }

    private static LabelComponent text(String s) {
        return text(s, GraphStyle.MUTED);
    }

    /** A table heading from {@code gui.enchantify.graph.table.<key>}. */
    private static LabelComponent head(String key) {
        return UIComponents.label(GraphStyle.tr("table." + key)).color(Color.ofArgb(GraphStyle.MUTED)).shadow(true);
    }

    private static LabelComponent text(String s, int color) {
        return UIComponents.label(Component.literal(s)).color(Color.ofArgb(color)).shadow(true);
    }

    private static LabelComponent colored(String s, int color) {
        return text(s, color);
    }
}
