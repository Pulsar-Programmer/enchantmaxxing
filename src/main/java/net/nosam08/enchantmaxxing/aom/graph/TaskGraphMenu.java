package net.nosam08.enchantmaxxing.aom.graph;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.aom.AnvilMenu;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.emm.component_data.BucketGroupScroller;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.ItemComponent;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The whole anvil plan for one AOM task on one screen, laid out like the Minecraft Wiki's anvil
 * guides: the totals and the work penalty up top, the combine graph, and a step-by-step table with
 * each step's enchantment cost, both items' work penalties, the level cost and the penalty after.
 * Pointing at a step in the graph or the table lights it up in both. Opened from the circle button
 * on a task row or the graph key; closes back to the {@link AnvilMenu}.
 */
public class TaskGraphMenu extends BaseUIScreen<FlowLayout> {

    /** Step table column widths: step, left, right, enchantments, penalty, cost, penalty after. */
    private static final int[] COLUMNS = {14, 34, 34, 40, 42, 34, 26};
    private static final int ROW_HEIGHT = 20;
    /** Darker text colors that read on the light panel. */
    private static final int DARK_RED = 0xFFAA0000;
    private static final int SOFT = 0xFF6A6A6A;

    private final ItemStack subject;
    private final OrderString order;
    private final StepFocus focus = new StepFocus();

    @SuppressWarnings("unused")
    private BucketGroupScroller<GraphContainer> h_scroll;

    public TaskGraphMenu(ItemStack subject, OrderString order) {
        this.subject = subject;
        this.order = order;
    }

    /** Builds the layout fresh for the current window size (side by side when it fits, stacked when not). */
    @Override
    protected void init() {
        this.uiRoot = null;
        super.init();
    }

    /** Trackpad horizontal swipes pan a wide graph. Shift + wheel already reaches the scroller. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.h_scroll != null && horizontalAmount != 0 && EnchantifyClient.hasShiftDown()) {
            this.h_scroll.onMouseScroll(mouseX, mouseY, horizontalAmount);
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void build(FlowLayout root) {
        root.surface(Surface.VANILLA_TRANSLUCENT);
        root.horizontalAlignment(HorizontalAlignment.CENTER);
        root.verticalAlignment(VerticalAlignment.CENTER);

        PlanItems items = PlanItems.of(this.order);
        AnvilPlan plan = items.plan;
        int level = this.minecraft != null && this.minecraft.player != null ? this.minecraft.player.experienceLevel : 0;
        int inner = (int) (this.width * 0.94) - 16;

        FlowLayout window = UIContainers.verticalFlow(Sizing.fill(94), Sizing.fill(94));
        window.surface(Surface.PANEL);
        window.padding(Insets.of(7, 6, 8, 8));
        window.horizontalAlignment(HorizontalAlignment.LEFT);
        window.verticalAlignment(VerticalAlignment.TOP);

        window.child(this.title());
        window.child(this.stats(plan, level));
        window.child(this.ladder(plan));
        for (UIComponent note : this.notes(plan, level)) window.child(note);

        // Graph and steps: side by side when both fit, otherwise the steps go under the graph.
        GraphContainer graph = GraphContainer.of(items, this.focus);
        UIComponent table = this.table(items);
        int table_width = table_width() + 8;
        boolean side_by_side = graph.full_width + 10 + table_width <= inner;

        this.h_scroll = BucketGroupScroller.bucket_group_scroller(graph);
        this.h_scroll.scrollbarThiccness(4).scrollbar(ScrollContainer.Scrollbar.vanilla());
        this.h_scroll.horizontalSizing(Sizing.fixed(Math.max(60, Math.min(graph.full_width, inner))));

        FlowLayout graph_section = this.section(GraphStyle.tr("section.graph"), this.h_scroll);
        graph_section.child(this.legend());
        FlowLayout steps_section = this.section(GraphStyle.tr("section.steps"), table);

        FlowLayout body = side_by_side
            ? UIContainers.horizontalFlow(Sizing.content(), Sizing.content())
            : UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        graph_section.margins(side_by_side ? Insets.right(10) : Insets.bottom(6));
        body.child(graph_section);
        body.child(steps_section);
        body.verticalAlignment(VerticalAlignment.TOP);

        var scroller = UIContainers.verticalScroll(Sizing.fill(), Sizing.expand(), body)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroller.horizontalAlignment(HorizontalAlignment.CENTER);
        scroller.verticalAlignment(VerticalAlignment.TOP);
        scroller.margins(Insets.top(5));
        window.child(scroller);

        root.child(window);
    }

    // ------------------------------------------------------------------ header

    private UIComponent title() {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.child(UIComponents.item(this.subject).showOverlay(true).setTooltipFromStack(true));
        LabelComponent name = UIComponents.label(this.subject.getHoverName()).color(Color.ofArgb(GraphStyle.TITLE));
        name.margins(Insets.left(5));
        row.child(name);
        LabelComponent kind = UIComponents.label(GraphStyle.tr("title")).color(Color.ofArgb(SOFT));
        kind.margins(Insets.left(8));
        row.child(kind);
        row.margins(Insets.bottom(5));
        return row;
    }

    /** The plan's figures, one chip each, like the summary line of a wiki guide. */
    private UIComponent stats(AnvilPlan plan, int level) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);

        int total = plan.total();
        row.child(chip("total", total, level >= total ? GraphStyle.ANVIL_GREEN : GraphStyle.RED, List.of(
            GraphStyle.tr("stat.total.tip"),
            GraphStyle.tr("stat.total.level", level).withColor(GraphStyle.rgb(GraphStyle.MUTED)))));

        row.child(chip("steps", plan.steps.size(), GraphStyle.TEXT, List.of(GraphStyle.tr("stat.steps.tip"))));
        row.child(chip("rounds", plan.rounds(), GraphStyle.TEXT, List.of(
            GraphStyle.tr("stat.rounds.tip"),
            GraphStyle.tr("stat.rounds.order").withColor(GraphStyle.rgb(GraphStyle.MUTED)))));

        int max = plan.max_step();
        boolean refused = max >= AnvilPlan.TOO_EXPENSIVE;
        row.child(chip("biggest", max, refused ? GraphStyle.RED : GraphStyle.ANVIL_GREEN, List.of(
            GraphStyle.tr("stat.biggest.tip"),
            GraphStyle.tr(refused ? "too_expensive" : "stat.biggest.ok")
                .withColor(GraphStyle.rgb(refused ? GraphStyle.RED : GraphStyle.MUTED)))));

        int pwp = plan.final_pwp();
        row.child(chip("wp", pwp, GraphStyle.WP, List.of(
            GraphStyle.tr("stat.wp.tip"),
            GraphStyle.tr("stat.wp.next", pwp).withColor(GraphStyle.rgb(GraphStyle.MUTED)),
            GraphStyle.tr("stat.wp.uses", AnvilPlan.uses(pwp)).withColor(GraphStyle.rgb(GraphStyle.MUTED)),
            GraphStyle.tr("stat.wp.start", plan.start_pwp).withColor(GraphStyle.rgb(GraphStyle.MUTED)))));

        row.margins(Insets.bottom(4));
        return row;
    }

    /** A summary chip: {@code gui.enchantify.graph.stat.<key>} as its label, then the value. */
    private static UIComponent chip(String key, int value, int color, List<Component> tooltip) {
        FlowLayout chip = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        chip.surface(GraphStyle.CHIP);
        chip.padding(Insets.of(3, 2, 4, 4));
        chip.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent k = UIComponents.label(GraphStyle.tr("stat." + key)).color(Color.ofArgb(GraphStyle.MUTED)).shadow(true);
        LabelComponent v = UIComponents.label(Component.literal(String.valueOf(value))).color(Color.ofArgb(color)).shadow(true);
        v.margins(Insets.left(4));
        k.tooltip(tooltip);
        v.tooltip(tooltip);
        chip.tooltip(tooltip);
        chip.child(k);
        chip.child(v);
        chip.margins(Insets.right(4));
        return chip;
    }

    /** The work penalty ladder (0, 1, 3, 7, 15, 31, 63), marking where the item starts and ends. */
    private UIComponent ladder(AnvilPlan plan) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent heading = UIComponents.label(GraphStyle.tr("ladder")).color(Color.ofArgb(GraphStyle.TITLE));
        heading.margins(Insets.right(4));
        row.child(heading);

        int start = AnvilPlan.uses(plan.start_pwp);
        int end = AnvilPlan.uses(plan.final_pwp());
        for (int uses = 0; uses <= 6; uses++) {
            int pwp = AnvilPlan.penalty_after(uses);
            boolean now = uses == end;
            int color = uses > end ? GraphStyle.MUTED : uses == start ? GraphStyle.WP : GraphStyle.TEXT;
            if (now) color = GraphStyle.GOLD;

            FlowLayout cell = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            cell.surface(now ? GraphStyle.CHIP.and(Surface.outline(GraphStyle.GOLD)) : GraphStyle.CHIP);
            cell.padding(Insets.of(2, 1, 3, 3));
            LabelComponent text = UIComponents.label(Component.literal(String.valueOf(pwp)))
                .color(Color.ofArgb(pwp >= AnvilPlan.TOO_EXPENSIVE - 1 && uses > end ? GraphStyle.RED : color)).shadow(true);
            List<Component> tip = new ArrayList<>();
            tip.add(GraphStyle.tr("ladder.tip", uses, pwp));
            tip.add(GraphStyle.tr("ladder.rule").withColor(GraphStyle.rgb(GraphStyle.MUTED)));
            if (uses == start) tip.add(GraphStyle.tr("ladder.start").withColor(GraphStyle.rgb(GraphStyle.WP)));
            if (now) tip.add(GraphStyle.tr("ladder.end").withColor(GraphStyle.rgb(GraphStyle.GOLD)));
            if (pwp >= AnvilPlan.TOO_EXPENSIVE - 1) {
                tip.add(GraphStyle.tr("ladder.limit").withColor(GraphStyle.rgb(GraphStyle.RED)));
            }
            text.tooltip(tip);
            cell.tooltip(tip);
            cell.child(text);
            row.child(cell);
            if (uses < 6) {
                row.child(UIComponents.label(Component.literal(" \u203a ")).color(Color.ofArgb(SOFT)));
            }
        }
        row.margins(Insets.bottom(4));
        return row;
    }

    /** Warnings and tips, the same things the wiki's anvil guide tells you to watch for. */
    private List<UIComponent> notes(AnvilPlan plan, int level) {
        var notes = new ArrayList<UIComponent>();
        for (AnvilPlan.Node step : plan.too_expensive_steps()) {
            notes.add(note(GraphStyle.tr("note.too_expensive", step.step, step.cost), DARK_RED));
        }
        if (level < plan.max_step()) {
            notes.add(note(GraphStyle.tr("note.need", plan.max_step(), level), DARK_RED));
        } else if (level < plan.total()) {
            notes.add(note(GraphStyle.tr("note.have", level, plan.total()), SOFT));
        }
        if (plan.final_pwp() >= AnvilPlan.TOO_EXPENSIVE - 1) {
            notes.add(note(GraphStyle.tr("note.no_more"), DARK_RED));
        }
        if (!plan.steps.isEmpty()) {
            notes.add(note(GraphStyle.tr("note.slots"), SOFT));
        }
        return notes;
    }

    private static UIComponent note(Component text, int color) {
        LabelComponent label = UIComponents.label(text).color(Color.ofArgb(color));
        label.margins(Insets.bottom(2));
        return label;
    }

    // ------------------------------------------------------------------ body

    private FlowLayout section(Component title, UIComponent content) {
        FlowLayout section = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        LabelComponent label = UIComponents.label(title).color(Color.ofArgb(GraphStyle.TITLE));
        label.margins(Insets.bottom(3));
        section.child(label);
        section.child(content);
        return section;
    }

    /** What the graph's colors mean. */
    private UIComponent legend() {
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

    private static int table_width() {
        int w = 0;
        for (int c : COLUMNS) w += c;
        return w;
    }

    /** The wiki-style steps table: one row per anvil use, grouped by round, with a total row. */
    private UIComponent table(PlanItems items) {
        AnvilPlan plan = items.plan;
        FlowLayout table = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        table.surface(GraphStyle.WELL);
        table.padding(Insets.of(4, 4, 4, 4));

        if (plan.steps.isEmpty()) {
            table.child(UIComponents.label(GraphStyle.tr("table.empty")).color(Color.ofArgb(GraphStyle.MUTED)).shadow(true));
            return table;
        }

        table.child(this.row(0, null, List.of(
            head("step"), head("left"), head("right"), head("ench"), head("penalty"), head("cost"), head("wp")),
            List.of(GraphStyle.tr("table.tip.ench"), GraphStyle.tr("table.tip.penalty"),
                GraphStyle.tr("table.tip.cost"), GraphStyle.tr("table.tip.wp"))));

        int round = 0, ench_sum = 0, penalty_sum = 0;
        for (AnvilPlan.Node step : plan.steps) {
            if (step.round != round) {
                round = step.round;
                LabelComponent heading = UIComponents.label(GraphStyle.tr("column.round", round))
                    .color(Color.ofArgb(GraphStyle.MUTED));
                heading.margins(Insets.of(3, 1, 2, 0));
                table.child(heading);
            }
            ench_sum += step.enchant_cost;
            penalty_sum += step.target_pwp + step.sacrifice_pwp;
            var tip = GraphContainer.step_tooltip(items, step);
            table.child(this.row(step.step, step, List.of(
                colored(String.valueOf(step.step), GraphStyle.STEP),
                this.input(items, step.target),
                this.input(items, step.sacrifice),
                text(String.valueOf(step.enchant_cost), GraphStyle.TEXT),
                text(step.target_pwp + " + " + step.sacrifice_pwp, GraphStyle.TEXT),
                colored(String.valueOf(step.cost), step.too_expensive() ? GraphStyle.RED : GraphStyle.ANVIL_GREEN),
                colored(String.valueOf(step.pwp), GraphStyle.WP)), tip));
        }

        var rule = UIComponents.box(Sizing.fixed(table_width()), Sizing.fixed(1)).color(Color.ofArgb(0x60FFFFFF));
        rule.margins(Insets.vertical(2));
        table.child(rule);

        int total = plan.total();
        table.child(this.row(-1, null, List.of(
            text(""), head("total"), text(""),
            text(String.valueOf(ench_sum), GraphStyle.TEXT),
            text(String.valueOf(penalty_sum), GraphStyle.TEXT),
            colored(String.valueOf(total), plan.max_step() >= AnvilPlan.TOO_EXPENSIVE ? GraphStyle.RED : GraphStyle.ANVIL_GREEN),
            colored(String.valueOf(plan.final_pwp()), GraphStyle.WP)),
            List.of(GraphStyle.tr("table.total.tip"),
                GraphStyle.tr("table.total.sum", total, plan.final_pwp()).withColor(GraphStyle.rgb(GraphStyle.MUTED)))));
        return table;
    }

    /** One table row of fixed-width cells. {@code step} > 0 makes it a step row that highlights with the graph. */
    private FlowLayout row(int step, AnvilPlan.Node node, List<UIComponent> cells, List<Component> tooltip) {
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
                if (focus.step() == step) {
                    context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0x40FFD84A);
                    context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + 1, GraphStyle.GOLD);
                    context.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(), GraphStyle.GOLD);
                } else if (step % 2 == 0) {
                    context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), GraphStyle.ROW_ALT);
                }
                if (node != null && node.too_expensive()) {
                    context.fill(c.x(), c.y(), c.x() + 1, c.y() + c.height(), GraphStyle.RED);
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
    private UIComponent input(PlanItems items, AnvilPlan.Node node) {
        FlowLayout cell = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        cell.verticalAlignment(VerticalAlignment.CENTER);
        cell.child(UIComponents.item(items.stack(node)).showOverlay(true).setTooltipFromStack(true));
        if (!node.is_leaf()) {
            LabelComponent from = UIComponents.label(Component.literal("#" + node.step)).color(Color.ofArgb(GraphStyle.MUTED));
            from.margins(Insets.left(1));
            from.tooltip(GraphStyle.tr("table.made_in", node.step));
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

    /** Escape / close returns to the task list rather than the game. */
    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(AnvilMenu.start());
        }
    }
}
