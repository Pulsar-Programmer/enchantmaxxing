package net.nosam08.enchantmaxxing.trims;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.nosam08.enchantmaxxing.checklist.CheckBox;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** A checkbox to press, drawn like the checklist's. */
final class TrimCheck extends UIComponent {

    private final Status status;
    private final Runnable toggle;

    TrimCheck(Status status, Runnable toggle) {
        super(Sizing.fixed(CheckBox.SIZE), Sizing.fixed(CheckBox.SIZE));
        this.status = status;
        this.toggle = toggle;
        this.cursorStyle(CursorStyle.HAND);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        CheckBox.draw(context, this.x, this.y, this.status, false);
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        return click.button() == InputConstants.MOUSE_BUTTON_LEFT && this.press();
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    @Override
    public boolean onKeyPress(KeyEvent event) {
        return event.isSelection() && this.press();
    }

    private boolean press() {
        TrimWidgets.clickSound();
        this.toggle.run();
        return true;
    }
}
