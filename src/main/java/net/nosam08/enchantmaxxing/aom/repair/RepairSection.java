package net.nosam08.enchantmaxxing.aom.repair;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.nosam08.enchantmaxxing.aom.graph.PlanItems;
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
 * Compact "Repairs after maxing" section for the graph screen: a one-line verdict (with full
 * details on hover) and a table of consecutive anvil repairs.
 */
public final class RepairSection {
    private RepairSection() {}

    /** Repair table column widths: repair, penalty, with material, with a plain copy, penalty after. */
    private static final int[] COLUMNS = {16, 40, 58, 50, 34};

    private static final int TITLE = 0xFF404040;
    private static final int ANVIL_GREEN = 0xFF80FF20;
    private static final int RED = 0xFFFF6060;
    private static final int STEP = 0xFFFFFF55;
    private static final int WP = 0xFF55FFFF;
    private static final int MUTED = 0xFFA0A0A0;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int DARK_RED = 0xFFAA0000;
    private static final int DARK_GREEN = 0xFF207F20;
    private static final int SOFT = 0xFF6A6A6A;

    private static final Surface WELL = (context, c) -> {
        int x = c.x(), y = c.y(), w = c.width(), h = c.height();
        if (w <= 0 || h <= 0) return;
        context.fill(x, y, x + w, y + h, 0xFF262626);
        context.fill(x, y, x + w - 1, y + 1, 0xFF373737);
        context.fill(x, y + 1, x + 1, y + h - 1, 0xFF373737);
        context.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, 0xFFFFFFFF);
    };

    public static UIComponent of(PlanItems items) {
        RepairGuide guide = RepairItems.guide(items);
        FlowLayout section = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        section.margins(Insets.top(8));

        LabelComponent heading = UIComponents.label(tr("title")).color(Color.ofArgb(TITLE));
        heading.margins(Insets.bottom(2));
        section.child(heading);

        // Without a limit there is no number of repairs to lead with; the table says it all.
        if (guide.verdict() != RepairGuide.Verdict.ANVIL || !guide.endless()) section.child(verdict_line(guide));
        if (guide.verdict() == RepairGuide.Verdict.UNBREAKABLE) {
            return section;
        }

        UIComponent repair_table = table(items, guide);
        repair_table.margins(Insets.top(4));
        section.child(repair_table);
        return section;
    }

    private static UIComponent verdict_line(RepairGuide guide) {
        int left = guide.anvil_repairs_left();
        return switch (guide.verdict()) {
            case UNBREAKABLE -> UIComponents.label(tr("unbreakable")).color(Color.ofArgb(SOFT));
            case MENDING -> {
                int points = guide.mending_points();
                yield UIComponents.label(tr("mending", points, RepairGuide.level_for_points(points)))
                    .color(Color.ofArgb(DARK_GREEN));
            }
            case ANVIL -> {
                String key = left == 1 ? "anvil.one" : "anvil";
                yield UIComponents.label(tr(key, left, guide.anvil_repairs_total()))
                    .color(Color.ofArgb(left <= 1 ? DARK_RED : SOFT));
            }
            case LOCKED -> UIComponents.label(tr("locked", guide.pwp)).color(Color.ofArgb(DARK_RED));
        };
    }

    /** One row per anvil repair: the penalty going in, both full-repair costs and the penalty after. */
    private static UIComponent table(PlanItems items, RepairGuide guide) {
        FlowLayout table = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        table.surface(WELL);
        table.padding(Insets.of(4, 4, 4, 4));

        var material = RepairItems.material(items);
        UIComponent material_head = material.isPresent()
            ? UIComponents.item(material.get()).showOverlay(false).setTooltipFromStack(true)
            : head("material");

        int copy = guide.enchanted_copy_cost();
        String copy_suffix = guide.rules.too_expensive(copy) ? tr("table.tip.copy_refused").getString() : "";
        table.child(row(true, List.of(head("number"), head("penalty"), material_head, head("copy"), head("wp")), List.of(
            tr("table.tip.penalty"),
            tr("table.tip.material", guide.full_units),
            tr("table.tip.copy", copy, copy_suffix),
            tr("table.tip.wp"))));

        for (RepairGuide.Repair repair : guide.repairs) {
            List<Component> tip = new ArrayList<>();
            tip.add(tr("row.tip", repair.number(), repair.pwp()));
            tip.add(tr("row.material", repair.pwp(), guide.full_units, repair.material_cost())
                .withColor(rgb(repair.material_ok() ? MUTED : RED)));
            tip.add(tr("row.copy", repair.pwp(), RepairGuide.PLAIN_ITEM_COST, repair.item_cost())
                .withColor(rgb(repair.item_ok() ? MUTED : RED)));
            if (repair.possible()) {
                tip.add(tr("row.after", repair.pwp_after()).withColor(rgb(WP)));
            } else {
                tip.add(Component.translatable("container.repair.expensive").withColor(rgb(RED)));
            }
            table.child(row(false, List.of(
                text(String.valueOf(repair.number()), STEP),
                text(String.valueOf(repair.pwp()), TEXT),
                cost(repair.material_ok(), repair.material_cost()),
                cost(repair.item_ok(), repair.item_cost()),
                repair.possible() ? text(String.valueOf(repair.pwp_after()), WP) : text("-", MUTED)), tip));
        }
        return table;
    }

    private static FlowLayout row(boolean header, List<UIComponent> cells, List<Component> tooltip) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.fixed(header ? 18 : 14));
        row.verticalAlignment(VerticalAlignment.CENTER);
        for (int i = 0; i < cells.size(); i++) {
            FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(COLUMNS[i]), Sizing.fill());
            cell.horizontalAlignment(HorizontalAlignment.CENTER);
            cell.verticalAlignment(VerticalAlignment.CENTER);
            UIComponent content = cells.get(i);
            cell.child(content);
            cell.tooltip(tooltip);
            if (!(content instanceof ItemComponent)) content.tooltip(tooltip);
            row.child(cell);
        }
        row.tooltip(tooltip);
        return row;
    }

    private static LabelComponent cost(boolean ok, int cost) {
        return ok
            ? text(String.valueOf(cost), ANVIL_GREEN)
            : UIComponents.label(tr("refused")).color(Color.ofArgb(RED)).shadow(true);
    }

    private static LabelComponent head(String key) {
        return UIComponents.label(tr("table." + key)).color(Color.ofArgb(MUTED)).shadow(true);
    }

    private static LabelComponent text(String s, int color) {
        return UIComponents.label(Component.literal(s)).color(Color.ofArgb(color)).shadow(true);
    }

    private static int rgb(int argb) {
        return argb & 0xFFFFFF;
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("gui.enchantify.graph.repair." + key, args);
    }
}
