package net.nosam08.enchantmaxxing.workspace;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** A header figure: a small gray caption over a big colored value. */
final class StatComponent extends UIComponent {

    private static final float SCALE = 1.5f;

    private final String caption;
    private final String value;
    private final int color;

    StatComponent(String caption, String value, int color) {
        super(Sizing.content(), Sizing.content());
        this.caption = caption;
        this.value = value;
        this.color = color;
    }

    private int valueWidth() {
        return Math.round(WorkspaceUi.width(this.value) * SCALE);
    }

    @Override
    protected int determineHorizontalContentSize() {
        return Math.max(WorkspaceUi.width(this.caption), this.valueWidth());
    }

    @Override
    protected int determineVerticalContentSize() {
        return WorkspaceUi.font().lineHeight + 1 + Math.round(WorkspaceUi.font().lineHeight * SCALE);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int lineHeight = WorkspaceUi.font().lineHeight;
        int capX = this.x + (this.width - WorkspaceUi.width(this.caption)) / 2;
        WorkspaceUi.scaledText(context, this.caption, capX, this.y, WorkspaceUi.GRAY, 1f, false);
        int valX = this.x + (this.width - this.valueWidth()) / 2;
        WorkspaceUi.scaledText(context, this.value, valX, this.y + lineHeight + 1, this.color, SCALE, true);
    }
}
