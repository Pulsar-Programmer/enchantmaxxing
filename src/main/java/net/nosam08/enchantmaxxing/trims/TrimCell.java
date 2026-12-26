package net.nosam08.enchantmaxxing.trims;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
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

/** An inventory slot to press. It can be outlined (picked), checked (done) and starred (on the to-do list). */
final class TrimCell extends UIComponent {

    static final int SIZE = 20;

    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final Identifier CHECK = Identifier.withDefaultNamespace("icon/checkmark");
    private static final BooleanSupplier NO = () -> false;

    private final Supplier<ItemStack> icon;
    private final Supplier<List<Component>> tooltip;
    private BooleanSupplier picked = NO;
    private BooleanSupplier done = NO;
    private BooleanSupplier starred = NO;
    private Runnable left = () -> {};
    private Runnable right = null;

    TrimCell(Supplier<ItemStack> icon, Supplier<List<Component>> tooltip) {
        super(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
        this.icon = icon;
        this.tooltip = tooltip;
        this.cursorStyle(CursorStyle.HAND);
    }

    TrimCell(ItemStack icon, List<Component> tooltip) {
        this(() -> icon, () -> tooltip);
    }

    TrimCell picked(BooleanSupplier picked) {
        this.picked = picked;
        return this;
    }

    TrimCell done(BooleanSupplier done) {
        this.done = done;
        return this;
    }

    TrimCell starred(BooleanSupplier starred) {
        this.starred = starred;
        return this;
    }

    TrimCell onLeft(Runnable left) {
        this.left = left;
        return this;
    }

    TrimCell onRight(Runnable right) {
        this.right = right;
        return this;
    }

    @Override
    public List<Component> tooltip() {
        return this.tooltip.get();
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        var font = Minecraft.getInstance().font;
        var stack = this.icon.get();
        if (this.picked.getAsBoolean()) context.outline(this.x, this.y, SIZE, SIZE, TrimWidgets.WHITE);
        context.blitSprite(GuiPipeline.TEXTURED, SLOT, this.x + 1, this.y + 1, 18, 18);
        context.item(stack, this.x + 2, this.y + 2);
        // The count goes where the check does, so a checked stack only shows the check.
        if (this.done.getAsBoolean()) context.blitSprite(GuiPipeline.TEXTURED, CHECK, this.x + 10, this.y + 11, 9, 8);
        else context.itemDecorations(font, stack, this.x + 1, this.y + 1); // Clear of the slot's white edge
        if (this.starred.getAsBoolean()) context.text(font, "★", this.x + 12, this.y + 1, TrimWidgets.GOLD, true);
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
