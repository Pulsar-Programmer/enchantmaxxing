package net.nosam08.enchantmaxxing.workspace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.workspace.plan.Plan;
import net.nosam08.enchantmaxxing.workspace.plan.PlanNode;
import net.nosam08.enchantmaxxing.workspace.plan.Step;

/**
 * The workspace's 9 by 4 grid, drawn as vanilla inventory slots. Each item shows where it came
 * from (a tinted slot, a colored rim and the source's glyph in the corner), the build's starting
 * item gets a gold rim, items the plan uses carry the number of the first step that uses them, and
 * items it doesn't use are dimmed.
 *
 * <p>Left-drag moves an item (dropping on another item swaps them), right-click cycles where you
 * got it (shift goes backwards), shift-click or middle-click removes it, and double-click makes it
 * the item the build starts on. The item being dragged is drawn by the screen, on top of
 * everything, through {@link #held()}.
 */
public final class WorkspaceGrid extends UIComponent {

    public static final int SLOT = 18;
    private static final int MIDDLE = 2;

    private final Runnable onChange;

    @Nullable private WorkspacePlanner.Analysis analysis;
    @Nullable private ItemStackKey task;
    /** Slot to the number of the first step that uses it. */
    private final Map<Integer, Integer> firstStep = new HashMap<>();
    private final Set<Integer> used = new HashSet<>();

    /** The slot being dragged, or -1. */
    private int dragFrom = -1;
    /** The slot of the last left click, so a double click only counts on the same slot. */
    private int lastClicked = -1;
    private double mouseX, mouseY;

    public WorkspaceGrid(Runnable onChange) {
        super(Sizing.fixed(Workspace.COLUMNS * SLOT), Sizing.fixed(Workspace.ROWS * SLOT));
        this.onChange = onChange;
    }

    /** Points the grid at a new plan, so the step badges and dimming follow it. */
    public void analysis(@Nullable ItemStackKey task, @Nullable WorkspacePlanner.Analysis analysis) {
        this.task = task;
        this.analysis = analysis;
        this.firstStep.clear();
        this.used.clear();
        if (analysis == null) return;
        Plan plan = analysis.result().plan();
        if (plan != null) {
            for (Step step : plan.steps()) {
                this.note(step.target(), step.number());
                this.note(step.sacrifice(), step.number());
            }
        }
        this.used.addAll(this.firstStep.keySet());
        if (analysis.baseSlot() >= 0) this.used.add(analysis.baseSlot());
    }

    private void note(PlanNode node, int step) {
        if (!node.isLeaf() || this.analysis == null) return;
        int slot = this.analysis.slotFor(node);
        if (slot >= 0) this.firstStep.putIfAbsent(slot, step);
    }

    /** Slots the plan uses, in step order, starting with the base. Used by "Lay out by plan". */
    public List<Integer> planOrder() {
        List<Integer> order = new ArrayList<>();
        int base = this.baseSlot();
        if (base >= 0) order.add(base);
        this.firstStep.entrySet().stream()
            .sorted(Map.Entry.comparingByValue())
            .forEach(e -> {
                if (!order.contains(e.getKey())) order.add(e.getKey());
            });
        return order;
    }

    /** The slot the build starts on, as the plan sees it. */
    private int baseSlot() {
        return this.analysis != null ? this.analysis.baseSlot() : Workspace.baseSlot;
    }

    /** The item being dragged, or empty. */
    public ItemStack held() {
        Workspace.Entry e = this.dragFrom >= 0 ? Workspace.at(this.dragFrom) : null;
        return e == null ? ItemStack.EMPTY : e.stack;
    }

    public boolean dragging() {
        return this.dragFrom >= 0;
    }

    // ---------------------------------------------------------------- geometry

    /** The slot under a screen position, or -1. */
    private int slotAt(double x, double y) {
        if (!this.isInBoundingBox(x, y)) return -1;
        int col = (int) ((x - this.x) / SLOT);
        int row = (int) ((y - this.y) / SLOT);
        if (col < 0 || col >= Workspace.COLUMNS || row < 0 || row >= Workspace.ROWS) return -1;
        return row * Workspace.COLUMNS + col;
    }

    /** Like {@link #slotAt}, but -1 where a scrolling parent hides the grid. */
    private int visibleSlotAt(double x, double y) {
        for (var p = this.parent(); p != null; p = p.parent()) {
            if (!p.isInBoundingBox(x, y)) return -1;
        }
        return this.slotAt(x, y);
    }

    private int slotX(int slot) {
        return this.x + (slot % Workspace.COLUMNS) * SLOT;
    }

    private int slotY(int slot) {
        return this.y + (slot / Workspace.COLUMNS) * SLOT;
    }

    // ---------------------------------------------------------------- input

    @Override
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        super.updateHover(mouseX, mouseY, reachable);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (super.onMouseDown(click, doubled)) return true;
        int slot = this.slotAt(click.x(), click.y());
        if (slot < 0) return false;
        Workspace.Entry entry = Workspace.at(slot);
        int button = click.button();

        if (button == MIDDLE) {
            if (entry != null) this.remove(slot);
            return true;
        }
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (entry != null) {
                Workspace.cycleOrigin(slot, EnchantifyClient.hasShiftDown());
                this.changed();
            }
            return true;
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;

        boolean sameSlot = this.lastClicked == slot;
        this.lastClicked = slot;
        if (entry == null) return true;

        if (EnchantifyClient.hasShiftDown()) {
            this.remove(slot);
        } else if (doubled && sameSlot) {
            this.toggleBase(slot, entry);
        } else {
            this.dragFrom = slot;
        }
        return true;
    }

    @Override
    public boolean onMouseDrag(MouseButtonEvent click, double deltaX, double deltaY) {
        if (this.dragFrom < 0) return false;
        this.mouseX = click.x();
        this.mouseY = click.y();
        return true;
    }

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        if (this.dragFrom < 0 || click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        int from = this.dragFrom;
        this.dragFrom = -1;
        int to = this.visibleSlotAt(click.x(), click.y());
        if (to >= 0 && to != from) {
            Workspace.move(from, to);
            this.lastClicked = to;
            this.changed();
        }
        return true;
    }

    private void remove(int slot) {
        Workspace.remove(slot);
        if (this.lastClicked == slot) this.lastClicked = -1;
        this.changed();
    }

    private void toggleBase(int slot, Workspace.Entry entry) {
        if (Workspace.baseSlot == slot) {
            Workspace.setBase(-1);
        } else if (WorkspacePlanner.can_be_base(this.task, entry)) {
            Workspace.setBase(slot);
        } else {
            return;
        }
        this.changed();
    }

    private void changed() {
        WorkspaceUi.click();
        this.onChange.run();
    }

    // ---------------------------------------------------------------- hover

    @Override
    public CursorStyle cursorStyle() {
        if (this.dragFrom >= 0) return CursorStyle.HAND;
        int slot = this.slotAt(this.mouseX, this.mouseY);
        return slot >= 0 && Workspace.at(slot) != null ? CursorStyle.HAND : super.cursorStyle();
    }

    @Override
    @Nullable
    public List<Component> tooltip() {
        if (this.dragFrom >= 0) return null;
        int slot = this.slotAt(this.mouseX, this.mouseY);
        if (slot < 0) return null;
        Workspace.Entry e = Workspace.at(slot);
        if (e == null) {
            return List.of(
                WorkspaceUi.line("Empty slot", WorkspaceUi.GRAY),
                WorkspaceUi.line("Hover an item and press J to add it here.", WorkspaceUi.DARK_GRAY)
            );
        }

        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), e.stack));
        lines.add(WorkspaceUi.line(e.origin.glyph + " From: " + e.origin.label, e.origin.color));
        lines.add(WorkspaceUi.line("Work penalty: " + Workspace.pwp(e.stack), WorkspaceUi.WP_BLUE));

        int base = this.baseSlot();
        Integer step = this.firstStep.get(slot);
        if (slot == base) {
            lines.add(WorkspaceUi.line("★ The build starts on this item", WorkspaceUi.GOLD));
        } else if (step != null) {
            lines.add(WorkspaceUi.line("Used in step " + step, WorkspaceUi.WHITE));
        } else if (this.analysis != null) {
            lines.add(WorkspaceUi.line("Not used by this plan", WorkspaceUi.GRAY));
        }

        lines.add(WorkspaceUi.line("Drag to move · Right-click: where you got it", WorkspaceUi.DARK_GRAY));
        boolean canBase = WorkspacePlanner.can_be_base(this.task, e);
        lines.add(WorkspaceUi.line(canBase
            ? (slot == base ? "Shift-click: remove · Double-click: build on the task item" : "Shift-click: remove · Double-click: start here")
            : "Shift-click: remove", WorkspaceUi.DARK_GRAY));
        return lines;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int base = this.baseSlot();
        int hoverSlot = this.hovered || this.dragFrom >= 0 ? this.visibleSlotAt(mouseX, mouseY) : -1;

        for (int slot = 0; slot < Workspace.SIZE; slot++) {
            int sx = this.slotX(slot), sy = this.slotY(slot);
            WorkspaceUi.slot(context, sx, sy, SLOT, SLOT);

            Workspace.Entry e = Workspace.at(slot);
            if (e == null) {
                if (hoverSlot == slot) context.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0x80FFFFFF);
                continue;
            }

            int color = e.origin.color;
            context.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, WorkspaceUi.alpha(color, 0x38));

            boolean lifted = slot == this.dragFrom;
            context.item(e.stack, sx + 1, sy + 1);
            if (!lifted) context.itemDecorations(WorkspaceUi.font(), e.stack, sx + 1, sy + 1);

            if (lifted) {
                // A ghost where the item was picked up from.
                context.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0xB08B8B8B);
            } else if (this.analysis != null && !this.used.contains(slot)) {
                context.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0x90202020);
            }

            WorkspaceUi.outline(context, sx, sy, SLOT, SLOT, slot == base ? WorkspaceUi.GOLD : color);
            if (slot == base) {
                WorkspaceUi.outline(context, sx + 1, sy + 1, SLOT - 2, SLOT - 2, WorkspaceUi.alpha(WorkspaceUi.GOLD, 0x90));
            }

            // Source glyph, top right.
            int glyphW = Math.round(WorkspaceUi.width(e.origin.glyph) * 0.75f);
            WorkspaceUi.scaledText(context, e.origin.glyph, sx + SLOT - 1 - glyphW, sy + 1, color, 0.75f, true);

            // Step badge, top left; the base shows a star.
            if (slot == base) {
                WorkspaceUi.badge(context, "★", sx, sy, WorkspaceUi.GOLD);
            } else {
                Integer step = this.firstStep.get(slot);
                if (step != null) WorkspaceUi.badge(context, String.valueOf(step), sx, sy, WorkspaceUi.WHITE);
            }

            if (hoverSlot == slot && !lifted) {
                context.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0x80FFFFFF);
            }
        }
    }
}
