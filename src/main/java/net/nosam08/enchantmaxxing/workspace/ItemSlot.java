package net.nosam08.enchantmaxxing.workspace;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * An 18 by 18 item in a vanilla-style slot, with an optional colored rim (solid for things you
 * have, dashed and dimmed for things still to get), a gold rim for the build's starting item and a
 * tiny badge in the corner. Its tooltip is whatever the screen sets with {@link #tooltip(java.util.List)}.
 */
final class ItemSlot extends UIComponent {

    static final int SIZE = 18;

    private final ItemStack stack;
    private int border = 0;
    private boolean dashed = false;
    private boolean gold = false;
    private String badge = null;
    private int badgeColor = WorkspaceUi.WHITE;

    ItemSlot(ItemStack stack) {
        super(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
        this.stack = stack == null ? ItemStack.EMPTY : stack;
    }

    /** A solid rim in this color (0 for none). */
    ItemSlot border(int argb) {
        this.border = argb;
        this.dashed = false;
        return this;
    }

    /** A dashed rim in this color, and a dimmed item: something still to get. */
    ItemSlot missing(int argb) {
        this.border = argb;
        this.dashed = true;
        return this;
    }

    ItemSlot gold(boolean gold) {
        this.gold = gold;
        return this;
    }

    ItemSlot badge(String text, int color) {
        this.badge = text;
        this.badgeColor = color;
        return this;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int x = this.x, y = this.y;
        WorkspaceUi.slot(context, x, y, SIZE, SIZE);
        if (this.border != 0 && !this.dashed) {
            context.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, WorkspaceUi.alpha(this.border, 0x30));
        }
        if (!this.stack.isEmpty()) {
            context.item(this.stack, x + 1, y + 1);
            context.itemDecorations(WorkspaceUi.font(), this.stack, x + 1, y + 1);
        }
        if (this.dashed) {
            // Washed out: you don't have this yet.
            context.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, 0x908B8B8B);
            WorkspaceUi.dashed(context, x, y, SIZE, SIZE, this.border);
        } else if (this.border != 0) {
            WorkspaceUi.outline(context, x, y, SIZE, SIZE, this.border);
        }
        if (this.gold) {
            WorkspaceUi.outline(context, x - 1, y - 1, SIZE + 2, SIZE + 2, WorkspaceUi.GOLD);
        }
        if (this.hovered && !this.stack.isEmpty()) {
            context.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, 0x60FFFFFF);
        }
        if (this.badge != null) {
            WorkspaceUi.badge(context, this.badge, x, y, this.badgeColor);
        }
    }
}
