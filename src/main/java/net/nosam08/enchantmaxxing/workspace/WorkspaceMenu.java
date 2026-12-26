package net.nosam08.enchantmaxxing.workspace;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.sources.EnchantmentSources;
import net.nosam08.enchantmaxxing.sources.SourceHint;
import net.nosam08.enchantmaxxing.sources.SourceKind;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;
import net.nosam08.enchantmaxxing.workspace.plan.Plan;
import net.nosam08.enchantmaxxing.workspace.plan.PlanNode;
import net.nosam08.enchantmaxxing.workspace.plan.Step;

/**
 * The Anvil Workspace: the items you've collected for a build, laid out like an inventory, next to
 * the anvil steps that combine them with work penalty counted, and a guide to everything still
 * missing, colored by where you get it.
 *
 * <ul>
 *   <li>Header: the build being planned (◀ ▶ to switch), total levels, work penalty before and
 *       after, step count and a Too Expensive warning.</li>
 *   <li>Left, "Your items": the {@link WorkspaceGrid}, "Lay out by plan", "Clear" and the color
 *       legend.</li>
 *   <li>Middle, "Steps": every anvil use grouped by book, with each piece's origin color and a
 *       dashed look for books you still need.</li>
 *   <li>Right, "Still to get": each missing enchantment with a chip per source, the planner's notes,
 *       and "Where to start" to pick which item the build is built on.</li>
 * </ul>
 * On narrow screens the guide moves under the steps. The plan is worked out again after every
 * change, on the next frame, so nothing is rebuilt in the middle of a click.
 */
public class WorkspaceMenu extends BaseUIScreen<FlowLayout> {

    private static final int PANEL_PAD = 6;
    private static final int COLUMN_PAD = 4;
    private static final int SCROLL_ROOM = 5;
    /** Grid plus the column's padding and the scrollbar's room. */
    private static final int LEFT_W = Workspace.COLUMNS * WorkspaceGrid.SLOT + COLUMN_PAD * 2 + SCROLL_ROOM + 1;
    private static final int RIGHT_W = 158;
    private static final int MIDDLE_MIN = 200;
    private static final long CLEAR_CONFIRM_MS = 3000;

    private final WorkspaceGrid grid = new WorkspaceGrid(this::requestRefresh);

    private FlowLayout root;
    private FlowLayout header;
    private FlowLayout steps;
    private FlowLayout guide;
    private LabelComponent itemsTitle;
    private ButtonComponent layoutButton;
    private ButtonComponent clearButton;

    /** Three columns, or the guide under the steps. */
    private boolean wide;
    private boolean pendingRefresh;
    private long clearArmedUntil = 0;

    @Nullable private ItemStackKey task;
    @Nullable private WorkspacePlanner.Analysis analysis;
    private List<WorkspacePlanner.Start> starts = List.of();

    public WorkspaceMenu() {
        super(Component.literal("Anvil Workspace"));
    }

    // ---------------------------------------------------------------- screen

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void build(FlowLayout rootComponent) {
        this.root = rootComponent;
        rootComponent.surface(Surface.VANILLA_TRANSLUCENT);
        rootComponent.horizontalAlignment(HorizontalAlignment.CENTER);
        rootComponent.verticalAlignment(VerticalAlignment.CENTER);
        this.buildTree();
    }

    /** Also runs on resize: switch between three columns and two when the width crosses over. */
    @Override
    protected void init() {
        super.init();
        if (this.root != null && wideFor(this.width) != this.wide) {
            this.buildTree();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.clearArmedUntil != 0 && System.currentTimeMillis() >= this.clearArmedUntil) {
            this.disarmClear();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        if (this.pendingRefresh && this.root != null) {
            this.pendingRefresh = false;
            this.refresh();
        }
        super.extractRenderState(context);

        // The dragged item rides on the cursor, above every panel.
        ItemStack held = this.grid.held();
        if (!held.isEmpty()) {
            int x = context.mouseX() - 8;
            int y = context.mouseY() - 8;
            context.item(held, x, y);
            context.itemDecorations(this.font, held, x, y);
        }
    }

    /** Asks for the plan and every panel to be redone before the next frame. */
    private void requestRefresh() {
        this.pendingRefresh = true;
    }

    private static boolean wideFor(int screenWidth) {
        int inner = Math.round(screenWidth * 0.96f) - PANEL_PAD * 2;
        return inner >= LEFT_W + RIGHT_W + MIDDLE_MIN + 8;
    }

    // ---------------------------------------------------------------- tree

    private void buildTree() {
        this.wide = wideFor(this.width);
        this.root.clearChildren();

        FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(96), Sizing.fill(94));
        panel.padding(Insets.of(PANEL_PAD));
        panel.surface(Surface.DARK_PANEL);

        this.header = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        this.header.verticalAlignment(VerticalAlignment.CENTER);
        this.header.margins(Insets.bottom(4));
        panel.child(this.header);
        panel.child(UIComponents.box(Sizing.fill(), Sizing.fixed(1)).color(Color.ofArgb(0xFF3A3A3A)).margins(Insets.bottom(4)));

        FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(), Sizing.expand());

        // Left: the grid, its buttons and the legend.
        this.itemsTitle = heading("Your items");
        body.child(column(Sizing.fixed(LEFT_W), this.itemsTitle, this.leftContent()));

        // Middle: the steps (and, when narrow, the guide under them).
        this.steps = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        this.guide = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        FlowLayout middle = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        middle.child(this.steps);
        if (!this.wide) {
            middle.child(UIComponents.box(Sizing.fill(), Sizing.fixed(1)).color(Color.ofArgb(0xFF3A3A3A)).margins(Insets.vertical(4)));
            middle.child(this.guide);
        }
        body.child(column(Sizing.expand(), heading("Steps"), middle).margins(Insets.horizontal(4)));

        // Right: the how-to-get-it guide.
        if (this.wide) {
            body.child(column(Sizing.fixed(RIGHT_W), heading("Still to get"), this.guide));
        }

        panel.child(body);
        this.root.child(panel);
        this.refresh();
    }

    /** A column: a heading that stays put over a scrolling body. */
    private static FlowLayout column(Sizing width, UIComponent heading, FlowLayout content) {
        content.padding(Insets.of(1, 4, 1, SCROLL_ROOM));
        FlowLayout col = UIContainers.verticalFlow(width, Sizing.fill());
        col.padding(Insets.of(COLUMN_PAD));
        col.surface(WorkspaceUi.COLUMN);
        col.child(heading.margins(Insets.bottom(3)));
        ScrollContainer<FlowLayout> scroll = UIContainers.verticalScroll(Sizing.fill(), Sizing.expand(), content);
        scroll.scrollbarThiccness(3);
        scroll.scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(0x90FFFFFF)));
        col.child(scroll);
        return col;
    }

    private FlowLayout leftContent() {
        FlowLayout content = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        content.child(this.grid.margins(Insets.bottom(4)));

        this.layoutButton = UIComponents.button(Component.literal("Lay out by plan"), b -> {
            Workspace.arrange(this.grid.planOrder());
            this.requestRefresh();
        });
        this.layoutButton.tooltip(List.of(
            WorkspaceUi.line("Lay out by plan", WorkspaceUi.WHITE),
            WorkspaceUi.line("Moves the starting item to the first slot,", WorkspaceUi.GRAY),
            WorkspaceUi.line("then every item in the order the steps use it.", WorkspaceUi.GRAY)
        ));
        this.clearButton = UIComponents.button(Component.literal("Clear"), b -> this.pressClear());
        this.clearButton.tooltip(WorkspaceUi.line("Empties the workspace. Click twice to confirm.", WorkspaceUi.GRAY));

        FlowLayout buttons = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        buttons.child(this.layoutButton);
        buttons.child(this.clearButton.margins(Insets.left(3)));
        content.child(buttons.margins(Insets.bottom(5)));

        content.child(subheading("Where you got it"));
        WrapLayout legend = new WrapLayout(Sizing.fill(), 2);
        for (SourceKind kind : SourceKind.values()) {
            Chip chip = Chip.of(kind);
            chip.tooltip(List.of(
                WorkspaceUi.line(kind.glyph + " " + kind.label, kind.color),
                WorkspaceUi.line("Right-click an item to change where you got it.", WorkspaceUi.GRAY)
            ));
            legend.child(chip);
        }
        content.child(legend.margins(Insets.bottom(5)));

        content.child(new WrappedText(
            "Drag items to lay them out the way you'll put them in the anvil. Double-click an item of the "
                + "build's kind to start the build on it.", WorkspaceUi.HINT));
        return content;
    }

    // ---------------------------------------------------------------- refresh

    /** Works the plan out again and refills every panel. Cheap: a build has a dozen pieces at most. */
    private void refresh() {
        this.task = WorkspacePlanner.current_task();
        this.analysis = this.task == null ? null : WorkspacePlanner.analyze(this.task);
        this.starts = this.task == null ? List.of() : WorkspacePlanner.starts(this.task);
        this.grid.analysis(this.task, this.analysis);

        this.itemsTitle.text(Component.literal("Your items  " + Workspace.count() + "/" + Workspace.SIZE));
        Plan plan = this.plan();
        this.layoutButton.active(plan != null && !this.grid.planOrder().isEmpty());
        this.clearButton.active(Workspace.count() > 0);

        this.fillHeader();
        this.fillSteps();
        this.fillGuide();
    }

    @Nullable
    private Plan plan() {
        return this.analysis == null ? null : this.analysis.result().plan();
    }

    private void pressClear() {
        long now = System.currentTimeMillis();
        if (now < this.clearArmedUntil) {
            Workspace.clear();
            this.disarmClear();
            this.requestRefresh();
        } else {
            this.clearArmedUntil = now + CLEAR_CONFIRM_MS;
            this.clearButton.setMessage(Component.literal("Sure?").withColor(WorkspaceUi.rgb(WorkspaceUi.RED)));
        }
    }

    private void disarmClear() {
        this.clearArmedUntil = 0;
        if (this.clearButton != null) this.clearButton.setMessage(Component.literal("Clear"));
    }

    private void cycleTask(int direction) {
        List<ItemStackKey> keys = new ArrayList<>(Enchantips.ACTIVE_TASKS.keySet());
        if (keys.isEmpty()) return;
        int at = Math.max(0, keys.indexOf(this.task));
        Workspace.setFocus(keys.get(Math.floorMod(at + direction, keys.size())));
        WorkspaceUi.click();
        this.requestRefresh();
    }

    // ---------------------------------------------------------------- header

    private void fillHeader() {
        this.header.clearChildren();

        FlowLayout left = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        left.child(UIComponents.label(Component.literal("Anvil Workspace"))
            .color(Color.ofArgb(WorkspaceUi.HEADING)).shadow(true));

        if (this.task == null) {
            left.child(UIComponents.label(Component.literal("No builds yet. Press X over an item to start one,"))
                .color(Color.ofArgb(WorkspaceUi.GRAY)).margins(Insets.top(3)));
            left.child(UIComponents.label(Component.literal("then add books here with J."))
                .color(Color.ofArgb(WorkspaceUi.GRAY)));
            this.header.child(left);
            return;
        }

        FlowLayout picker = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        picker.verticalAlignment(VerticalAlignment.CENTER);
        int count = Enchantips.ACTIVE_TASKS.size();
        if (count > 1) picker.child(this.arrow("◀", -1));
        ItemSlot icon = new ItemSlot(this.task.inner()).border(WorkspaceUi.TASK_BORDER);
        List<Component> iconTip = new ArrayList<>(tooltipOf(this.task.inner()));
        iconTip.add(WorkspaceUi.line("The build you're planning", WorkspaceUi.GOLD));
        icon.tooltip(iconTip);
        picker.child(icon.margins(Insets.horizontal(2)));
        picker.child(UIComponents.label(this.task.inner().getHoverName())
            .color(Color.ofArgb(WorkspaceUi.WHITE)).shadow(true).margins(Insets.horizontal(2)));
        if (count > 1) {
            int index = new ArrayList<>(Enchantips.ACTIVE_TASKS.keySet()).indexOf(this.task) + 1;
            picker.child(UIComponents.label(Component.literal(index + "/" + count))
                .color(Color.ofArgb(WorkspaceUi.HINT)).margins(Insets.right(2)));
            picker.child(this.arrow("▶", 1));
        }
        left.child(picker.margins(Insets.top(2)));
        this.header.child(left);

        this.header.child(UIComponents.box(Sizing.expand(), Sizing.fixed(0)).color(Color.ofArgb(0)));

        if (this.analysis == null) return;
        Plan plan = this.plan();
        FlowLayout stats = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        stats.verticalAlignment(VerticalAlignment.CENTER);
        if (plan == null) {
            Chip chip = new Chip("Too many pieces to plan", WorkspaceUi.RED, WorkspaceUi.WHITE, 0x60);
            chip.tooltip(WorkspaceUi.line("Remove a few items from the workspace.", WorkspaceUi.GRAY));
            stats.child(chip);
        } else {
            int cost = plan.totalCost();
            int level = WorkspaceUi.playerLevel();
            StatComponent levels = new StatComponent("Levels", String.valueOf(cost),
                level >= cost ? WorkspaceUi.GREEN : WorkspaceUi.RED);
            levels.tooltip(List.of(
                WorkspaceUi.line("Total levels for every step", WorkspaceUi.WHITE),
                WorkspaceUi.line("You have " + level + ".", WorkspaceUi.GRAY)
            ));
            stats.child(levels.margins(Insets.horizontal(5)));

            int before = Workspace.pwp(this.analysis.base());
            StatComponent wp = new StatComponent("Work penalty", before + " → " + plan.finalPwp(), WorkspaceUi.WP_BLUE);
            wp.tooltip(List.of(
                WorkspaceUi.line("Work penalty before and after", WorkspaceUi.WHITE),
                WorkspaceUi.line("Every later anvil use on the item costs this many extra levels.", WorkspaceUi.GRAY)
            ));
            stats.child(wp.margins(Insets.horizontal(5)));

            stats.child(new StatComponent("Steps", String.valueOf(plan.steps().size()), WorkspaceUi.WHITE)
                .margins(Insets.horizontal(5)));

            int missing = this.analysis.missing().size();
            StatComponent toGet = new StatComponent("To get", String.valueOf(missing),
                missing == 0 ? WorkspaceUi.GREEN : WorkspaceUi.SOFT_YELLOW);
            toGet.tooltip(WorkspaceUi.line(missing == 0 ? "You have every book you need." : "Books you still need: see the guide.", WorkspaceUi.GRAY));
            stats.child(toGet.margins(Insets.horizontal(5)));

            if (plan.tooExpensive()) {
                Chip chip = new Chip("Too Expensive!", WorkspaceUi.RED, WorkspaceUi.WHITE, 0x90);
                chip.tooltip(List.of(
                    WorkspaceUi.line("Too Expensive!", WorkspaceUi.RED),
                    WorkspaceUi.line("A step costs 40 levels or more, which survival anvils refuse.", WorkspaceUi.GRAY),
                    WorkspaceUi.line("Every order has one; try another starting item.", WorkspaceUi.GRAY)
                ));
                stats.child(chip.margins(Insets.left(4)));
            }
        }
        this.header.child(stats);
    }

    private UIComponent arrow(String glyph, int direction) {
        LabelComponent label = UIComponents.label(Component.literal(glyph));
        label.color(Color.ofArgb(WorkspaceUi.WHITE)).shadow(true);
        label.cursorStyle(CursorStyle.HAND);
        label.tooltip(Component.literal(direction < 0 ? "Previous build" : "Next build"));
        label.margins(Insets.horizontal(2));
        label.mouseEnter().subscribe(() -> label.color(Color.ofArgb(WorkspaceUi.GOLD)));
        label.mouseLeave().subscribe(() -> label.color(Color.ofArgb(WorkspaceUi.WHITE)));
        label.mouseDown().subscribe((MouseButtonEvent click, boolean doubled) -> {
            if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
            this.cycleTask(direction);
            return true;
        });
        return label;
    }

    // ---------------------------------------------------------------- steps

    private void fillSteps() {
        this.steps.clearChildren();
        if (this.task == null || this.analysis == null) {
            this.steps.child(new WrappedText("Start a build to see its anvil steps here.", WorkspaceUi.GRAY));
            return;
        }
        Plan plan = this.plan();
        if (plan == null) {
            this.steps.child(new WrappedText("Too many pieces to plan at once. Remove a few items from the workspace.", WorkspaceUi.RED));
            return;
        }
        if (plan.steps().isEmpty()) {
            this.steps.child(new WrappedText(this.analysis.missing().isEmpty()
                ? "Nothing to combine: this item already has everything."
                : "Nothing to combine yet.", WorkspaceUi.GREEN));
            return;
        }

        // Each step's result is the merge node above its target.
        Map<PlanNode, PlanNode> parentOf = new IdentityHashMap<>();
        collectParents(plan.root(), parentOf);
        Map<Step, PlanNode> results = new IdentityHashMap<>();
        Map<PlanNode, Integer> madeIn = new IdentityHashMap<>();
        for (Step step : plan.steps()) {
            PlanNode result = parentOf.get(step.target());
            if (result == null || result.sacrifice != step.sacrifice()) {
                result = PlanNode.merge(step.target(), step.sacrifice(), step.resultPwp(), step.cost());
            }
            results.put(step, result);
            madeIn.put(result, step.number());
        }

        int round = -1;
        for (Step step : plan.steps()) {
            if (step.round() != round) {
                round = step.round();
                this.steps.child(this.roundHeading(plan, round));
            }
            this.steps.child(this.stepRow(step, results.get(step), madeIn));
        }

        int before = Workspace.pwp(this.analysis.base());
        this.steps.child(new WrappedText("Total " + plan.totalCost() + " levels. Work penalty " + before
            + " → " + plan.finalPwp() + ".", WorkspaceUi.GRAY).margins(Insets.top(3)));
    }

    private static void collectParents(PlanNode node, Map<PlanNode, PlanNode> out) {
        if (node == null || node.isLeaf()) return;
        out.put(node.target, node);
        out.put(node.sacrifice, node);
        collectParents(node.target, out);
        collectParents(node.sacrifice, out);
    }

    private UIComponent roundHeading(Plan plan, int round) {
        int count = 0;
        boolean book = true;
        for (Step step : plan.steps()) {
            if (step.round() != round) continue;
            count++;
            if (step.ontoObject()) {
                book = this.analysis.stackFor(step.sacrifice()).getItem() == Items.ENCHANTED_BOOK;
            }
        }
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.child(UIComponents.label(Component.literal((book ? "Book " : "Piece ") + round))
            .color(Color.ofArgb(WorkspaceUi.HEADING)).shadow(true));
        String detail = count <= 1 ? "  straight onto the item" : "  " + (count - 1) + (count == 2 ? " merge" : " merges") + ", then onto the item";
        row.child(UIComponents.label(Component.literal(detail)).color(Color.ofArgb(WorkspaceUi.HINT)));
        row.margins(Insets.of(round == 1 ? 0 : 4, 2, 0, 0));
        return row;
    }

    private UIComponent stepRow(Step step, PlanNode result, Map<PlanNode, Integer> madeIn) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        row.padding(Insets.of(2, 2, 4, 2));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.surface(WorkspaceUi.stepRow(step.ontoObject(), step.tooExpensive()));
        row.margins(Insets.bottom(2));
        row.tooltip(List.of(
            WorkspaceUi.line("Step " + step.number(), WorkspaceUi.WHITE),
            WorkspaceUi.line(step.ontoObject() ? "Put the right item onto your item." : "Combine these two into one.", WorkspaceUi.GRAY),
            WorkspaceUi.line("Left slot: the first item. Right slot: the second.", WorkspaceUi.DARK_GRAY)
        ));

        Chip number = new Chip(String.valueOf(step.number()), step.ontoObject() ? WorkspaceUi.GOLD : WorkspaceUi.GRAY,
            WorkspaceUi.WHITE, 0x40);
        number.tooltip(WorkspaceUi.line(step.ontoObject() ? "Step " + step.number() + ": onto your item" : "Step " + step.number(), WorkspaceUi.WHITE));
        row.child(number.margins(Insets.right(3)));

        row.child(this.pieceIcon(step.target(), madeIn));
        row.child(symbol("+"));
        row.child(this.pieceIcon(step.sacrifice(), madeIn));
        row.child(symbol("→"));

        ItemStack made = this.analysis.stackFor(result);
        ItemSlot out = new ItemSlot(made).border(step.ontoObject() ? WorkspaceUi.GOLD : WorkspaceUi.NEUTRAL_BORDER);
        List<Component> outTip = new ArrayList<>(tooltipOf(made));
        outTip.add(WorkspaceUi.line("Result of step " + step.number(), WorkspaceUi.WHITE));
        outTip.add(WorkspaceUi.line("Work penalty: " + step.resultPwp(), WorkspaceUi.WP_BLUE));
        out.tooltip(outTip);
        row.child(out);

        int level = WorkspaceUi.playerLevel();
        int costColor = step.tooExpensive() ? WorkspaceUi.RED : level >= step.cost() ? WorkspaceUi.GREEN : WorkspaceUi.ORANGE;
        LabelComponent cost = UIComponents.label(Component.literal(step.cost() + " lv")).color(Color.ofArgb(costColor)).shadow(true);
        if (step.tooExpensive()) {
            cost.tooltip(List.of(
                WorkspaceUi.line("Too Expensive!", WorkspaceUi.RED),
                WorkspaceUi.line("Survival anvils refuse a step of 40 levels or more.", WorkspaceUi.GRAY)
            ));
        } else {
            cost.tooltip(WorkspaceUi.line("Levels for this step", WorkspaceUi.GRAY));
        }
        row.child(cost.margins(Insets.left(4)));

        LabelComponent wp = UIComponents.label(Component.literal("WP→" + step.resultPwp())).color(Color.ofArgb(WorkspaceUi.WP_BLUE));
        wp.tooltip(WorkspaceUi.line("Work penalty after this step", WorkspaceUi.GRAY));
        row.child(wp.margins(Insets.left(4)));
        return row;
    }

    private static UIComponent symbol(String text) {
        return UIComponents.label(Component.literal(text)).color(Color.ofArgb(WorkspaceUi.GRAY)).margins(Insets.horizontal(2));
    }

    /** One side of a step: an item you have (in its origin color), one still to get, or an earlier result. */
    private UIComponent pieceIcon(PlanNode node, Map<PlanNode, Integer> madeIn) {
        ItemStack stack = this.analysis.stackFor(node);
        ItemSlot icon = new ItemSlot(stack);
        List<Component> tip = new ArrayList<>(tooltipOf(stack));

        if (!node.isLeaf()) {
            icon.border(WorkspaceUi.NEUTRAL_BORDER);
            Integer from = madeIn.get(node);
            tip.add(WorkspaceUi.line(from != null ? "Made in step " + from : "Made at the anvil", WorkspaceUi.GRAY));
            tip.add(WorkspaceUi.line("Work penalty: " + node.pwp, WorkspaceUi.WP_BLUE));
            icon.tooltip(tip);
            return icon;
        }

        int slot = this.analysis.slotFor(node);
        Workspace.Entry entry = slot >= 0 ? Workspace.at(slot) : null;
        if (entry != null) {
            icon.border(entry.origin.color);
            if (node.piece == PlanNode.OBJECT) {
                icon.gold(true);
                tip.add(WorkspaceUi.line("★ Your starting item", WorkspaceUi.GOLD));
            }
            tip.add(WorkspaceUi.line(entry.origin.glyph + " From your workspace: " + entry.origin.label, entry.origin.color));
            tip.add(WorkspaceUi.line("Row " + (slot / Workspace.COLUMNS + 1) + ", column " + (slot % Workspace.COLUMNS + 1),
                WorkspaceUi.GRAY));
            tip.add(WorkspaceUi.line("Work penalty: " + Workspace.pwp(entry.stack), WorkspaceUi.WP_BLUE));
        } else if (node.piece == PlanNode.OBJECT) {
            icon.border(WorkspaceUi.TASK_BORDER).gold(true);
            tip.add(WorkspaceUi.line("★ The task's own item", WorkspaceUi.GOLD));
            tip.add(WorkspaceUi.line("Work penalty: " + Workspace.pwp(stack), WorkspaceUi.WP_BLUE));
        } else {
            List<SourceHint> hints = hintsFor(stack);
            icon.missing(WorkspaceUi.sourceColor(hints));
            tip.add(WorkspaceUi.line("Still to get", WorkspaceUi.SOFT_YELLOW));
            if (hints.isEmpty()) tip.add(WorkspaceUi.line("  No known source", WorkspaceUi.GRAY));
            for (SourceHint hint : hints) {
                String where = hint.where().isBlank() ? "" : ": " + hint.where();
                tip.add(WorkspaceUi.line("  " + hint.kind().glyph + " " + hint.kind().label + where, hint.kind().color));
                if (hint.hasNote()) tip.add(WorkspaceUi.line("    " + hint.note(), WorkspaceUi.GRAY));
            }
        }
        icon.tooltip(tip);
        return icon;
    }

    private static List<SourceHint> hintsFor(ItemStack stack) {
        List<SourceHint> out = new ArrayList<>();
        var enchants = Enchantips.effective_enchantments(stack);
        for (var holder : enchants.keySet()) out.addAll(EnchantmentSources.of(holder));
        return out;
    }

    // ---------------------------------------------------------------- guide

    private void fillGuide() {
        this.guide.clearChildren();
        if (!this.wide) this.guide.child(heading("Still to get").margins(Insets.bottom(3)));

        if (this.analysis == null) {
            this.guide.child(new WrappedText("Nothing to get yet.", WorkspaceUi.GRAY));
            return;
        }

        if (this.analysis.missing().isEmpty()) {
            this.guide.child(new WrappedText("You have every book you need.", WorkspaceUi.GREEN));
        }
        for (EnchantmentInstance want : this.analysis.missing()) {
            this.guide.child(this.missingEntry(want));
        }

        if (!this.analysis.notes().isEmpty()) {
            this.guide.child(subheading("Notes").margins(Insets.of(5, 2, 0, 0)));
            for (String note : this.analysis.notes()) {
                this.guide.child(new WrappedText("• " + note, WorkspaceUi.SOFT_YELLOW).margins(Insets.bottom(2)));
            }
        }

        this.guide.child(subheading("Where to start").margins(Insets.of(5, 2, 0, 0)));
        if (this.starts.size() <= 1) {
            this.guide.child(new WrappedText("Add an item of the same kind as the build, such as one from the "
                + "enchanting table, to compare starting on it.", WorkspaceUi.HINT).margins(Insets.bottom(3)));
        }
        WorkspacePlanner.Start cheapest = this.starts.stream()
            .filter(s -> s.analysis().result().plan() != null)
            .min(Comparator
                .comparing((WorkspacePlanner.Start s) -> s.analysis().result().plan().tooExpensive())
                .thenComparingInt(s -> s.analysis().result().plan().totalCost())
                .thenComparingInt(s -> s.analysis().result().plan().finalPwp())
                .thenComparingInt(s -> s.analysis().missing().size()))
            .orElse(null);
        for (WorkspacePlanner.Start start : this.starts) {
            boolean best = this.starts.size() > 1 && start == cheapest;
            this.guide.child(this.startRow(start, best, start.baseSlot() == this.analysis.baseSlot()));
        }
    }

    /** One missing enchantment: its name, a chip per source, and the first source's place. */
    private UIComponent missingEntry(EnchantmentInstance want) {
        List<SourceHint> hints = EnchantmentSources.of(want.enchantment());
        FlowLayout entry = UIContainers.verticalFlow(Sizing.fill(), Sizing.content());
        entry.margins(Insets.bottom(4));

        FlowLayout name = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        name.verticalAlignment(VerticalAlignment.CENTER);
        name.child(UIComponents.box(Sizing.fixed(2), Sizing.fixed(9))
            .color(Color.ofArgb(WorkspaceUi.sourceColor(hints))).margins(Insets.right(3)));
        name.child(UIComponents.label(Enchantment.getFullname(want.enchantment(), want.level()))
            .color(Color.ofArgb(WorkspaceUi.WHITE)).shadow(true));
        entry.child(name);

        WrapLayout chips = new WrapLayout(Sizing.fill(), 2);
        if (hints.isEmpty()) {
            Chip chip = Chip.of(SourceKind.UNKNOWN);
            chip.tooltip(List.of(
                WorkspaceUi.line("No known source", WorkspaceUi.GRAY),
                WorkspaceUi.line("A file in config/ftt/sources/ can add one.", WorkspaceUi.DARK_GRAY)
            ));
            chips.child(chip);
        }
        for (SourceHint hint : hints) {
            Chip chip = Chip.of(hint.kind());
            chip.tooltip(WorkspaceUi.hintLines(hint));
            chips.child(chip);
        }
        entry.child(chips.margins(Insets.of(2, 0, 5, 0)));

        if (!hints.isEmpty() && !hints.get(0).where().isBlank()) {
            SourceHint first = hints.get(0);
            String text = first.where() + (first.hasNote() ? " (" + first.note() + ")" : "");
            entry.child(new WrappedText(text, WorkspaceUi.GRAY).margins(Insets.of(2, 0, 5, 0)));
        }
        return entry;
    }

    /** A "Where to start" row: click it to build on that item. */
    private UIComponent startRow(WorkspacePlanner.Start start, boolean best, boolean selected) {
        Plan plan = start.analysis().result().plan();
        int missing = start.analysis().missing().size();
        boolean onTask = start.baseSlot() < 0;
        int color = onTask ? WorkspaceUi.WHITE : start.origin().color;
        String title = onTask ? "Task item" : start.origin().glyph + " " + start.origin().label;

        FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(), Sizing.content());
        row.padding(Insets.of(2));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.surface(WorkspaceUi.pickRow(selected));
        row.margins(Insets.bottom(2));

        ItemSlot icon = new ItemSlot(start.stack()).border(onTask ? WorkspaceUi.TASK_BORDER : color).gold(selected);
        List<Component> iconTip = new ArrayList<>(tooltipOf(start.stack()));
        iconTip.add(WorkspaceUi.line(onTask ? "The task's own item" : title, color));
        icon.tooltip(iconTip);
        row.child(icon);

        FlowLayout text = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        text.margins(Insets.left(4));
        FlowLayout titleRow = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        titleRow.child(UIComponents.label(Component.literal(title)).color(Color.ofArgb(color)).shadow(true));
        if (best) {
            titleRow.child(UIComponents.label(Component.literal(" ★")).color(Color.ofArgb(WorkspaceUi.GOLD)).shadow(true));
        }
        text.child(titleRow);

        String detail;
        int detailColor = WorkspaceUi.GRAY;
        if (plan == null) {
            detail = "Too many pieces";
            detailColor = WorkspaceUi.RED;
        } else {
            detail = plan.totalCost() + " lv · WP→" + plan.finalPwp() + " · " + (missing == 0 ? "all here" : missing + " to get");
            if (plan.tooExpensive()) detailColor = WorkspaceUi.RED;
        }
        text.child(UIComponents.label(Component.literal(detail)).color(Color.ofArgb(detailColor)).margins(Insets.top(1)));
        row.child(text);

        List<Component> tip = new ArrayList<>();
        tip.add(WorkspaceUi.line(title + (best ? "  ★ cheapest" : ""), color));
        if (plan != null) {
            tip.add(WorkspaceUi.line("Total: " + plan.totalCost() + " levels in " + plan.steps().size() + " steps", WorkspaceUi.WHITE));
            tip.add(WorkspaceUi.line("Work penalty " + Workspace.pwp(start.stack()) + " → " + plan.finalPwp(), WorkspaceUi.WP_BLUE));
            if (plan.tooExpensive()) tip.add(WorkspaceUi.line("Has a Too Expensive step", WorkspaceUi.RED));
        }
        tip.add(WorkspaceUi.line(missing == 0 ? "Nothing left to get" : missing + " still to get", missing == 0 ? WorkspaceUi.GREEN : WorkspaceUi.SOFT_YELLOW));
        tip.add(WorkspaceUi.line(selected ? "The build starts here now." : "Click to start the build here.", WorkspaceUi.DARK_GRAY));
        applyDeep(row, tip);

        row.mouseDown().subscribe((MouseButtonEvent click, boolean doubled) -> {
            if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
            if (!selected) {
                Workspace.setBase(start.baseSlot());
                WorkspaceUi.click();
                this.requestRefresh();
            }
            return true;
        });
        return row;
    }

    /** Gives a row and everything in it (but its item icons) the same tooltip and a hand cursor. */
    private static void applyDeep(UIComponent component, List<Component> tooltip) {
        component.cursorStyle(CursorStyle.HAND);
        if (component instanceof ItemSlot) return;
        component.tooltip(tooltip);
        if (component instanceof ParentUIComponent parent) {
            for (UIComponent child : parent.children()) applyDeep(child, tooltip);
        }
    }

    // ---------------------------------------------------------------- bits

    private static LabelComponent heading(String text) {
        LabelComponent label = UIComponents.label(Component.literal(text));
        label.color(Color.ofArgb(WorkspaceUi.HEADING)).shadow(true);
        return label;
    }

    private static UIComponent subheading(String text) {
        return UIComponents.label(Component.literal(text)).color(Color.ofArgb(WorkspaceUi.GRAY)).margins(Insets.bottom(2));
    }

    private static List<Component> tooltipOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return List.of();
        return Screen.getTooltipFromItem(Minecraft.getInstance(), stack);
    }
}
