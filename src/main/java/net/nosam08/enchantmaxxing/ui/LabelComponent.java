package net.nosam08.enchantmaxxing.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** A single line of text. */
public class LabelComponent extends UIComponent {

    protected Component text;
    protected Color color = Color.WHITE;
    protected boolean shadow = false;

    protected LabelComponent(Component text) {
        super(Sizing.content(), Sizing.content());
        this.text = text;
    }

    public LabelComponent text(Component text) {
        this.text = text;
        this.markDirty();
        return this;
    }

    public Component text() {
        return this.text;
    }

    public LabelComponent color(Color color) {
        this.color = color;
        return this;
    }

    public Color color() {
        return this.color;
    }

    public LabelComponent shadow(boolean shadow) {
        this.shadow = shadow;
        return this;
    }

    @Override
    protected int determineHorizontalContentSize() {
        return Minecraft.getInstance().font.width(this.text);
    }

    @Override
    protected int determineVerticalContentSize() {
        return Minecraft.getInstance().font.lineHeight;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        context.text(Minecraft.getInstance().font, this.text, this.x, this.y, this.color.argb(), this.shadow);
    }
}
