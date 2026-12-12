package net.nosam08.enchantmaxxing.ui;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A 16x16 item icon, optionally with its count/durability overlay and its own tooltip. */
public class ItemComponent extends UIComponent {

    protected ItemStack stack;
    protected boolean showOverlay = false;
    protected boolean tooltipFromStack = false;

    protected ItemComponent(ItemStack stack) {
        super(Sizing.content(), Sizing.content());
        this.stack = stack;
    }

    public ItemComponent stack(ItemStack stack) {
        this.stack = stack;
        return this;
    }

    public ItemStack stack() {
        return this.stack;
    }

    public ItemComponent showOverlay(boolean showOverlay) {
        this.showOverlay = showOverlay;
        return this;
    }

    /** Use the item's own tooltip (name, enchantments, lore) when hovered. */
    public ItemComponent setTooltipFromStack(boolean tooltipFromStack) {
        this.tooltipFromStack = tooltipFromStack;
        return this;
    }

    @Override
    @Nullable
    public List<Component> tooltip() {
        if (this.tooltipFromStack && !this.stack.isEmpty()) {
            return Screen.getTooltipFromItem(Minecraft.getInstance(), this.stack);
        }
        return super.tooltip();
    }

    @Override
    protected int determineHorizontalContentSize() {
        return 16;
    }

    @Override
    protected int determineVerticalContentSize() {
        return 16;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        context.item(this.stack, this.x, this.y);
        if (this.showOverlay) {
            context.itemDecorations(Minecraft.getInstance().font, this.stack, this.x, this.y);
        }
    }
}
