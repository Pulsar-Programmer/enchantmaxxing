package net.nosam08.enchantmaxxing.aom.graph;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.labs.GraphChecklist;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * The combine graph, read left to right like a crafting recipe: every ingredient sits in the first
 * column, each round of combines gets its own column, and the finished item sits on the right in a
 * big result slot. Each combine shows its step number above it.
 *
 * <p>Labs "Technical AOM Graph" adds the column names, each combine's level cost below it, in the
 * anvil's own green (red when Survival would say "Too Expensive!"), and which slot each input goes in.
 *
 * <p>Connectors are bracket-shaped, built only from 2-pixel, axis-aligned fills on whole pixels, so
 * they stay crisp at every GUI scale (the old diagonal lines were rotated quads, which is what made
 * them look jagged). The upper arm of a bracket comes from the left (target) input, the lower arm
 * from the right (sacrifice) input, which the technical graph draws in enchanting purple.
 *
 * <p>Everything is drawn here rather than as child components, so the lines, slots, items and text
 * always stack in that order. Hovering a combine highlights it here and in the steps table.
 */
public class GraphContainer extends UIComponent {

    static final int SLOT = 18;
    static final int RESULT = 26;
    static final int COL = 46;
    static final int ROW = 24;
    static final int PAD_X = 10;
    static final int HEADER = 14;
    /** Room above the first row: the step number, and the column names in the technical graph. */
    static final int PAD_TOP = 14;
    static final int PAD_BOTTOM = 8;
    /** Room for the last row's cost in the technical graph. */
    static final int COST = 10;
    static final int THICK = 2;

    private final AnvilPlan plan;
    private final PlanItems items;
    private final StepFocus focus;
    private final boolean technical;
    /** The Labs "Inline" boxes, or null when it is off. */
    @Nullable private final GraphChecklist checklist;
    private final List<AnvilPlan.Node> nodes = new ArrayList<>();

    /** The graph's full size, before any scroller crops it. */
    public final int full_width, full_height;

    @Nullable private AnvilPlan.Node under_mouse;

    private GraphContainer(PlanItems items, StepFocus focus, @Nullable GraphChecklist checklist, boolean technical, int width, int height) {
        super(Sizing.fixed(width), Sizing.fixed(height));
        this.full_width = width;
        this.full_height = height;
        this.items = items;
        this.plan = items.plan;
        this.focus = focus;
        this.checklist = checklist;
        this.technical = technical;
        collect(this.plan.root, this.nodes);
    }

    /** A graph sized to hold the whole plan. */
    public static GraphContainer of(PlanItems items, StepFocus focus, @Nullable GraphChecklist checklist, boolean technical) {
        var plan = items.plan;
        int width = PAD_X * 2 + plan.columns() * COL + (plan.steps.isEmpty() ? SLOT : RESULT);
        int height = PAD_TOP + Math.max(0, plan.leaves.size() - 1) * ROW + SLOT + PAD_BOTTOM + (technical ? HEADER + COST : 0);
        return new GraphContainer(items, focus, checklist, technical, width, height);
    }

    private static void collect(AnvilPlan.Node node, List<AnvilPlan.Node> out) {
        out.add(node);
        if (node.is_leaf()) return;
        collect(node.target, out);
        collect(node.sacrifice, out);
    }

    // ------------------------------------------------------------------ geometry (screen space)

    private boolean is_result(AnvilPlan.Node node) {
        return node == this.plan.root && !node.is_leaf();
    }

    private int size(AnvilPlan.Node node) {
        return this.is_result(node) ? RESULT : SLOT;
    }

    private int center_y(AnvilPlan.Node node) {
        return this.y + PAD_TOP + (this.technical ? HEADER : 0) + (int) Math.round(node.row * ROW) + SLOT / 2;
    }

    private int left(AnvilPlan.Node node) {
        return this.x + PAD_X + node.column * COL;
    }

    private int top(AnvilPlan.Node node) {
        return this.center_y(node) - this.size(node) / 2;
    }

    private int right(AnvilPlan.Node node) {
        return this.left(node) + this.size(node);
    }

    /** x of the vertical bar of the bracket that feeds a combine. */
    private int bar_x(AnvilPlan.Node node) {
        return this.left(node) - 11;
    }

    private boolean over(AnvilPlan.Node node, double mx, double my) {
        int l = this.left(node), t = this.top(node), s = this.size(node);
        return mx >= l && mx < l + s && my >= t && my < t + s;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        Font font = Minecraft.getInstance().font;

        this.under_mouse = null;
        if (this.hovered) {
            for (AnvilPlan.Node node : this.nodes) {
                if (this.over(node, mouseX, mouseY)) this.under_mouse = node;
            }
        }
        this.focus.graph_step = this.under_mouse != null && !this.under_mouse.is_leaf() ? this.under_mouse.step : 0;
        int lit = this.focus.step();

        // Background well. The technical graph names the rounds and puts a faint band behind every other one.
        GraphStyle.well(context, this.x, this.y, this.width, this.height);
        for (int c = 0; this.technical && c <= this.plan.columns(); c++) {
            int cx = this.x + PAD_X + c * COL;
            boolean last = c == this.plan.columns() && !this.plan.steps.isEmpty();
            int slot = last ? RESULT : SLOT;
            if (c % 2 == 1) {
                context.fill(cx - 14, this.y + 2, Math.min(cx + COL - 14, this.x + this.width - 2), this.y + this.height - 2, GraphStyle.BAND);
            }
            Component head = c == 0 ? GraphStyle.tr("column.items") : last ? GraphStyle.tr("column.result") : GraphStyle.tr("column.round", c);
            context.text(font, head, cx + slot / 2 - font.width(head) / 2, this.y + 5, GraphStyle.MUTED, false);
        }

        // Connectors first, so slots cover their ends.
        for (AnvilPlan.Node node : this.nodes) {
            if (node.is_leaf()) continue;
            boolean hot = node.step == lit;
            boolean finished = this.finished(node);
            int target = hot ? GraphStyle.GOLD : finished ? Surface.GRAY : GraphStyle.TARGET_LINE;
            int sacrifice = hot ? GraphStyle.GOLD : finished ? Surface.GRAY : this.technical ? GraphStyle.SACRIFICE_LINE : GraphStyle.TARGET_LINE;
            this.bracket(context, node, node.target, target);
            this.bracket(context, node, node.sacrifice, sacrifice);
            int cy = this.center_y(node);
            this.line(context, this.bar_x(node), cy - 1, this.left(node), cy + 1, target);
        }

        // Slots and items.
        for (AnvilPlan.Node node : this.nodes) {
            int l = this.left(node), t = this.top(node), s = this.size(node);
            int frame;
            if (!node.is_leaf() && node.step == lit) frame = GraphStyle.GOLD;
            else if (this.finished(node)) frame = 0;
            else if (node.too_expensive()) frame = GraphStyle.RED;
            else if (this.is_result(node)) frame = GraphStyle.RESULT_FRAME;
            else if (node.is_leaf() && node.holds_object) frame = GraphStyle.OBJECT_FRAME;
            else frame = 0;
            GraphStyle.slot(context, l, t, s, frame);
            if (this.under_mouse == node) context.fill(l + 1, t + 1, l + s - 1, t + s - 1, GraphStyle.SLOT_HOVER);
            context.item(this.items.stack(node), l + (s - 16) / 2, t + (s - 16) / 2);
            if (this.checklist != null) this.checklist.draw(context, node, l, t, s);
        }

        // Step numbers above each combine, and in the technical graph its level cost below.
        for (AnvilPlan.Node node : this.nodes) {
            if (node.is_leaf()) continue;
            int l = this.left(node), t = this.top(node), s = this.size(node);
            boolean hot = node.step == lit;
            context.text(font, Component.literal(String.valueOf(node.step)), l, t - 9, hot ? GraphStyle.GOLD : this.finished(node) ? GraphStyle.MUTED : GraphStyle.STEP, true);
            if (!this.technical) continue;
            String cost = String.valueOf(node.cost);
            int color = node.too_expensive() ? GraphStyle.RED : GraphStyle.ANVIL_GREEN;
            context.text(font, Component.literal(cost), l + s / 2 - font.width(cost) / 2, t + s + 2, color, true);
        }
    }

    /** One arm of a bracket: from the input's right edge across to the combine's bar, then along the bar to the combine's row. */
    private void bracket(GuiGraphicsExtractor context, AnvilPlan.Node parent, AnvilPlan.Node child, int color) {
        int bar = this.bar_x(parent);
        int cy = this.center_y(child);
        int py = this.center_y(parent);
        this.line(context, this.right(child), cy - 1, bar + THICK, cy + 1, color);
        this.line(context, bar, Math.min(cy, py) - 1, bar + THICK, Math.max(cy, py) + 1, color);
    }

    /** A crisp axis-aligned bar with a one-pixel drop shadow, like vanilla's GUI text. */
    private void line(GuiGraphicsExtractor context, int x1, int y1, int x2, int y2, int color) {
        if (x2 <= x1 || y2 <= y1) return;
        context.fill(x1 + 1, y1 + 1, x2 + 1, y2 + 1, GraphStyle.LINE_SHADOW);
        context.fill(x1, y1, x2, y2, color);
    }

    private boolean finished(AnvilPlan.Node node) {
        return this.checklist != null && this.checklist.finished(node);
    }

    // ------------------------------------------------------------------ checklist

    @Override
    public CursorStyle cursorStyle() {
        return this.checklist != null && this.under_mouse != null && this.checklist.has_box(this.under_mouse)
            ? CursorStyle.HAND : super.cursorStyle();
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (super.onMouseDown(click, doubled)) return true;
        if (this.checklist == null) return false;
        for (AnvilPlan.Node leaf : this.plan.leaves) {
            if (this.over(leaf, click.x(), click.y())) return this.checklist.click(leaf, click);
        }
        return false;
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    @Nullable
    public List<Component> tooltip() {
        AnvilPlan.Node node = this.under_mouse;
        if (node == null) return null;
        if (node.is_leaf() || !this.technical) {
            return Screen.getTooltipFromItem(Minecraft.getInstance(), this.items.stack(node));
        }
        return step_tooltip(this.items, node);
    }

    /** The wiki-style breakdown of one step, shared by the graph and the steps table. */
    static List<Component> step_tooltip(PlanItems items, AnvilPlan.Node node) {
        var lines = new ArrayList<Component>();
        lines.add(GraphStyle.tr("step.title", node.step, node.round).withColor(GraphStyle.rgb(GraphStyle.GOLD)));
        lines.add(GraphStyle.tr("step.left", items.name(node.target)));
        lines.add(GraphStyle.tr("step.right", items.name(node.sacrifice)));
        lines.add(GraphStyle.tr("step.enchantments", node.enchant_cost));
        lines.add(GraphStyle.tr("step.penalty", node.target_pwp, node.sacrifice_pwp));
        lines.add(Component.translatable("gui.enchantify.graph.cost", node.cost)
            .withColor(GraphStyle.rgb(node.too_expensive() ? GraphStyle.RED : GraphStyle.ANVIL_GREEN)));
        lines.add(GraphStyle.tr("step.after", node.pwp).withColor(GraphStyle.rgb(GraphStyle.WP)));
        if (node.too_expensive()) {
            lines.add(Component.translatable("container.repair.expensive").withColor(GraphStyle.rgb(GraphStyle.RED)));
        }
        return lines;
    }
}
