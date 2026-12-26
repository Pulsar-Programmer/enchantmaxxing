package net.nosam08.enchantmaxxing.trims;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** An inventory slot to press. It can be outlined (picked) and checked (done). */
final class TrimCell extends UIComponent {

    static final int SIZE = 20;

    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final Identifier CHECK = Identifier.withDefaultNamespace("icon/checkmark");

    private final ItemStack icon;
    private boolean picked = false;
    private boolean done = false;
    private Runnable left = () -> {};
    private Runnable right = null;

    TrimCell(ItemStack icon, List<Component> tooltip) {
        super(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
        this.icon = icon;
        this.tooltip(tooltip);
        this.cursorStyle(CursorStyle.HAND);
    }

    TrimCell(ItemStack icon) {
        this(icon, List.of(icon.getHoverName()));
    }

    TrimCell picked(boolean picked) {
        this.picked = picked;
        return this;
    }

    TrimCell done(boolean done) {
        this.done = done;
        return this;
    }

    TrimCell onLeft(Runnable left) {
        this.left = left;
        return this;
    }

    /** Makes this the pointed choice while the mouse is on it. */
    TrimCell pointing(Pointed pointed, String value) {
        this.mouseEnter().subscribe(() -> pointed.enter(value));
        this.mouseLeave().subscribe(() -> pointed.leave(value));
        return this;
    }

    TrimCell onRight(Runnable right) {
        this.right = right;
        return this;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (this.picked) context.outline(this.x, this.y, SIZE, SIZE, TrimWidgets.WHITE);
        context.blitSprite(GuiPipeline.TEXTURED, SLOT, this.x + 1, this.y + 1, 18, 18);
        context.item(this.icon, this.x + 2, this.y + 2);
        if (this.done) context.blitSprite(GuiPipeline.TEXTURED, CHECK, this.x + 10, this.y + 11, 9, 8);
        if (this.hovered || this.focused) context.fill(this.x + 2, this.y + 2, this.x + 18, this.y + 18, 0x50FFFFFF);
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) return press(this.left);
        return click.button() == InputConstants.MOUSE_BUTTON_RIGHT && this.right != null && press(this.right);
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    @Override
    public boolean onKeyPress(KeyEvent event) {
        return event.isSelection() && press(this.left);
    }

    private static boolean press(Runnable action) {
        TrimWidgets.clickSound();
        action.run();
        return true;
    }
}
