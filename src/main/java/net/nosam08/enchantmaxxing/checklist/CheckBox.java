package net.nosam08.enchantmaxxing.checklist;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.sounds.SoundEvents;
import net.nosam08.enchantmaxxing.checklist.Checklist.Entry;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Row;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * A checklist box (issue #106): empty, partial (bar) or ready (green check). It is red until ready
 * when its book is the constraint, the one the anvil order needs first.
 */
public final class CheckBox extends UIComponent {

    public static final int SIZE = 9;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int YELLOW = 0xFFFFFF55;
    private static final int RED = 0xFFFF5555;
    private static final int GREEN = 0xFF55FF55;
    /** Row of the check mark's stroke in each column, from column 2. */
    private static final int[] CHECK = {4, 5, 4, 3, 2};

    private Entry entry;

    public CheckBox(Entry entry) {
        super(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
        this.entry = entry;
    }

    public void entry(Entry entry) {
        this.entry = entry;
    }

    public boolean done() {
        return this.entry.row().done();
    }

    /** Makes {@code target} tick this line: left click for ready, right click for partial. */
    public static void clickable(UIComponent target, EnchantmaxProfile profile, Row row, Runnable refresh) {
        target.cursorStyle(CursorStyle.HAND);
        target.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> click(click, profile, row, refresh));
    }

    /** Ticks this line for one click. Returns false for buttons that do nothing. */
    public static boolean click(MouseButtonEvent click, EnchantmaxProfile profile, Row row, Runnable refresh) {
        boolean right = click.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!right && click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        Checklist.toggle(profile, row.need(), right ? Status.PARTIAL : Status.READY);
        Minecraft.getInstance().player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
        refresh.run();
        return true;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        draw(context, this.x, this.y, this.entry.row().status(), this.entry.constraint());
    }

    /** Draws a box on its own, for other lists that check things off. */
    public static void draw(GuiGraphicsExtractor context, int x, int y, Status status, boolean constraint) {
        int color = switch (status) {
            case NEEDED -> constraint ? RED : WHITE;
            case PARTIAL -> constraint ? RED : YELLOW;
            case READY -> GREEN;
        };
        context.fill(x, y, x + SIZE, y + SIZE, color);
        context.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, 0xFF202020);
        if (status == Status.PARTIAL) {
            context.fill(x + 2, y + 4, x + SIZE - 2, y + 5, color);
        } else if (status == Status.READY) {
            for (int i = 0; i < CHECK.length; i++) {
                context.fill(x + 2 + i, y + CHECK[i], x + 3 + i, y + CHECK[i] + 2, color);
            }
        }
    }
}
