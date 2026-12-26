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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** An inventory slot to press, outlined while it is picked and with a check mark once it is done. */
final class TrimCell extends UIComponent {

    static final int SIZE = 20;

    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
    private static final Identifier CHECK = Identifier.withDefaultNamespace("icon/checkmark");

    private final Supplier<ItemStack> icon;
    private final Supplier<List<Component>> tooltip;
    private final BooleanSupplier picked;
    private final BooleanSupplier done;
    private final Runnable left;
    private final Runnable right;

    TrimCell(Supplier<ItemStack> icon, Supplier<List<Component>> tooltip, BooleanSupplier picked, BooleanSupplier done,
             Runnable left, Runnable right) {
        super(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
        this.icon = icon;
        this.tooltip = tooltip;
        this.picked = picked;
        this.done = done;
        this.left = left;
        this.right = right;
        this.cursorStyle(CursorStyle.HAND);
    }

    @Override
    public List<Component> tooltip() {
        return this.tooltip.get();
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (this.picked.getAsBoolean()) context.outline(this.x, this.y, SIZE, SIZE, 0xFFFFFFFF);
        context.blitSprite(GuiPipeline.TEXTURED, SLOT, this.x + 1, this.y + 1, 18, 18);
        context.item(this.icon.get(), this.x + 2, this.y + 2);
        if (this.hovered || this.focused) context.fill(this.x + 2, this.y + 2, this.x + 18, this.y + 18, 0x50FFFFFF);
        if (this.done.getAsBoolean()) context.blitSprite(GuiPipeline.TEXTURED, CHECK, this.x + 10, this.y + 11, 9, 8);
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) return this.press(this.left);
        return click.button() == InputConstants.MOUSE_BUTTON_RIGHT && this.press(this.right);
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    @Override
    public boolean onKeyPress(KeyEvent event) {
        return event.isSelection() && this.press(this.left);
    }

    private boolean press(Runnable action) {
        Minecraft.getInstance().player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
        action.run();
        return true;
    }
}
