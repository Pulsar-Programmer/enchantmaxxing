package net.nosam08.enchantmaxxing.checklist;

import java.util.Collection;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;

/**
 * One item's checklist (issue #106), shown beside its task in the Anvil Ordering Menu: a line per
 * enchantment the item still needs. Left-click a line for "I have it", right-click for "a villager
 * sells it".
 */
public final class ChecklistPanel {

    private static final int WHITE = 0xFFFFFF;
    private static final int GRAY = 0x9A9A9A;
    private static final int GREEN = 0x55FF55;
    private static final int YELLOW = 0xFFFF55;

    /** Ticks between checks for books that arrived or left while the menu is open. */
    private static final int REFRESH_TICKS = 20;
    /** Room for the menu's own padding and scrollbar, beside the checklist. */
    private static final int MENU_EDGE = 16;

    private final EnchantmaxProfile profile;
    private final FlowLayout root = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
    /** The lines currently drawn, to skip rebuilding when nothing changed. */
    private List<Entry> shown = List.of();
    private int ticks = 0;

    public ChecklistPanel(EnchantmaxProfile profile) {
        this.profile = profile;
        this.root.margins(Insets.left(6));
        this.refresh();
    }

    public UIComponent root() {
        return this.root;
    }

    /** How much of the menu's width to keep free so the widest of these checklists fits beside its task. */
    public static int reserved_width(Collection<ChecklistPanel> panels) {
        int widest = 0;
        for (ChecklistPanel panel : panels) widest = Math.max(widest, panel.root.fullSize().width());
        return widest == 0 ? 0 : widest + MENU_EDGE;
    }

    /** Picks up books that arrive or leave while the menu is open. */
    public void tick() {
        if (++this.ticks % REFRESH_TICKS == 0) this.refresh();
    }

    private void refresh() {
        List<Entry> entries = Checklist.entries(this.profile);
        if (entries.equals(this.shown)) return;
        this.shown = entries;
        this.root.clearChildren();
        for (Entry entry : entries) this.root.child(this.line(entry));
    }

    private UIComponent line(Entry entry) {
        Row row = entry.row();
        String name = Enchantment.getFullname(entry.enchantment(), row.need().level()).getString();

        var box = switch (row.status()) {
            case READY -> Component.literal("☑ ").withColor(GREEN);
            case PARTIAL -> Component.literal("☐ ").withColor(YELLOW);
            case NEEDED -> Component.literal("☐ ").withColor(WHITE);
        };
        LabelComponent label = UIComponents.label(
            box.append(Component.literal(name).withColor(row.done() ? GRAY : WHITE)));
        label.shadow(true);
        label.cursorStyle(CursorStyle.HAND);
        label.tooltip(List.of(
            Component.literal(name),
            Component.literal(status(row)).withColor(row.done() ? GREEN : YELLOW),
            Component.literal("Left-click: I have it").withColor(GRAY),
            Component.literal("Right-click: a villager sells it").withColor(GRAY)));
        label.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            boolean villager = click.button() == InputConstants.MOUSE_BUTTON_RIGHT;
            if (!villager && click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
            Checklist.toggle(this.profile, row.need(), villager);
            Minecraft.getInstance().player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
            this.refresh();
            return true;
        });

        FlowLayout line = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        line.child(label);
        line.padding(Insets.both(2, 1));
        line.surface((context, c) -> {
            if (c.hovered()) context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0x30FFFFFF);
        });
        return line;
    }

    /** Where the book is, or where to get one. */
    private static String status(Row row) {
        return switch (row.status()) {
            case READY -> switch (row.source()) {
                case INVENTORY -> "The book is in your inventory";
                case STORAGE -> "You have the book in storage";
                case VILLAGER -> "A villager sells it";
                case MANUAL -> "Ticked by hand";
            };
            case PARTIAL -> "Found level " + row.haveLevel() + ", need level " + row.need().level();
            case NEEDED -> row.need().table()
                ? "Not found yet: roll it at the enchanting table"
                : "Not found yet: buy it from a villager or find it as loot";
        };
    }
}
