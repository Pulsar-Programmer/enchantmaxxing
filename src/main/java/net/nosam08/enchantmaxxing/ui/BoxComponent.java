package net.nosam08.enchantmaxxing.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;

/** A solid colored rectangle. */
public class BoxComponent extends UIComponent {

    protected Color color = Color.BLACK;

    public BoxComponent(Sizing horizontalSizing, Sizing verticalSizing) {
        super(horizontalSizing, verticalSizing);
    }

    public BoxComponent color(Color color) {
        this.color = color;
        return this;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (this.width > 0 && this.height > 0) {
            context.fill(this.x, this.y, this.x + this.width, this.y + this.height, MenuSkins.current().recolor(this.color.argb()));
        }
    }
}
