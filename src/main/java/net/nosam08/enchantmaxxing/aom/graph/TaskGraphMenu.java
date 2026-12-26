package net.nosam08.enchantmaxxing.aom.graph;

import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.aom.AnvilMenu;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.aom.repair.RepairSection;
import net.nosam08.enchantmaxxing.aom.rules.PenaltyGrowth;
import net.nosam08.enchantmaxxing.emm.component_data.BucketGroupScroller;
import net.nosam08.enchantmaxxing.labs.GraphChecklist;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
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
 * The anvil order of one AOM task as a graph: what to merge first, and what with. Labs "Technical
 * AOM Graph" surrounds it with the numbers behind the order ({@link TechnicalDetails}). Opened from
 * the circle button on a task row or the graph key; closes back to the {@link AnvilMenu}.
 */
public class TaskGraphMenu extends BaseUIScreen<FlowLayout> {

    private final OrderString order;
    private final EnchantmaxProfile profile;
    private final StepFocus focus = new StepFocus();

    @SuppressWarnings("unused")
    private BucketGroupScroller<GraphContainer> h_scroll;

    public TaskGraphMenu(OrderString order, EnchantmaxProfile profile) {
        this.order = order;
        this.profile = profile;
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
        boolean technical = LabsConfig.technical_graph && !items.plan.steps.isEmpty();
        var checklist = LabsConfig.inline ? new GraphChecklist(items.plan, this.order, this.profile) : null;
        int inner = (int) (this.width * 0.94) - 16;

        GraphContainer graph = GraphContainer.of(items, this.focus, checklist, technical);
        this.h_scroll = BucketGroupScroller.bucket_group_scroller(graph);
        this.h_scroll.scrollbarThiccness(4).scrollbar(ScrollContainer.Scrollbar.vanilla());
        this.h_scroll.horizontalSizing(Sizing.fixed(Math.max(60, Math.min(graph.full_width, inner))));

        FlowLayout window = UIContainers.verticalFlow(Sizing.fill(94), Sizing.fill(94));
        window.surface(Surface.PANEL);
        window.padding(Insets.of(7, 6, 8, 8));
        window.horizontalAlignment(HorizontalAlignment.LEFT);
        window.verticalAlignment(VerticalAlignment.TOP);

        window.child(this.title());
        UIComponent body = this.h_scroll;
        if (technical) {
            var details = new TechnicalDetails(items, this.focus);
            int level = this.minecraft != null && this.minecraft.player != null ? this.minecraft.player.experienceLevel : 0;
            window.child(details.stats(level));
            // The ladder is the doubling one, so it says nothing about other growths.
            if (items.plan.rules.growth() == PenaltyGrowth.DOUBLES) window.child(details.ladder());
            body = this.technical_body(details, graph.full_width, inner);
        }

        UIComponent scroll_content = body;
        if (LabsConfig.repair_guidance) {
            FlowLayout content = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
            content.child(body);
            content.child(RepairSection.of(items));
            scroll_content = content;
        }

        var scroller = UIContainers.verticalScroll(Sizing.fill(), Sizing.expand(), scroll_content)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroller.horizontalAlignment(HorizontalAlignment.CENTER);
        scroller.verticalAlignment(VerticalAlignment.TOP);
        scroller.margins(Insets.top(5));
        window.child(scroller);

        root.child(window);
    }

    /** Graph and steps side by side when both fit, otherwise the steps go under the graph. */
    private FlowLayout technical_body(TechnicalDetails details, int graph_width, int inner) {
        boolean side_by_side = graph_width + 10 + TechnicalDetails.table_width() + 8 <= inner;
        FlowLayout section = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        section.child(this.h_scroll);
        section.child(details.legend());
        section.margins(side_by_side ? Insets.right(10) : Insets.bottom(6));

        FlowLayout body = side_by_side
            ? UIContainers.horizontalFlow(Sizing.content(), Sizing.content())
            : UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        body.child(section);
        body.child(details.table());
        body.verticalAlignment(VerticalAlignment.TOP);
        return body;
    }

    private UIComponent title() {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.child(UIComponents.item(this.order.object).showOverlay(true).setTooltipFromStack(true));
        LabelComponent name = UIComponents.label(this.order.object.getHoverName()).color(Color.ofArgb(GraphStyle.TITLE));
        name.margins(Insets.left(5));
        row.child(name);
        row.margins(Insets.bottom(5));
        return row;
    }

    /** Escape / close returns to the task list rather than the game. */
    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(AnvilMenu.start());
        }
    }
}
