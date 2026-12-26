package net.nosam08.enchantmaxxing.workspace;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.sources.SourceKind;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * A small colored tag: a tinted box with a rim and text in one color. Used for source kinds
 * ("✦ Enchanting Table"), step numbers and the "Too Expensive!" badge.
 */
final class Chip extends UIComponent {

    private final String text;
    private final int color;
    private final int textColor;
    private final int fillAlpha;

    Chip(String text, int color) {
        this(text, color, color, 0x30);
    }

    Chip(String text, int color, int textColor, int fillAlpha) {
        super(Sizing.content(), Sizing.content());
        this.text = text;
        this.color = color;
        this.textColor = textColor;
        this.fillAlpha = fillAlpha;
    }

    /** A chip for a source kind: its glyph and label in its color. */
    static Chip of(SourceKind kind) {
        return new Chip(kind.glyph + " " + kind.label, kind.color);
    }

    /** A chip with the glyph only, for tight rows. */
    static Chip glyph(SourceKind kind) {
        return new Chip(kind.glyph, kind.color);
    }

    @Override
    protected int determineHorizontalContentSize() {
        return WorkspaceUi.width(this.text) + 6;
    }

    @Override
    protected int determineVerticalContentSize() {
        return 11;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int a = this.hovered ? Math.min(0xFF, this.fillAlpha + 0x30) : this.fillAlpha;
        context.fill(this.x + 1, this.y + 1, this.x + this.width - 1, this.y + this.height - 1, WorkspaceUi.alpha(this.color, a));
        WorkspaceUi.outline(context, this.x, this.y, this.width, this.height, WorkspaceUi.alpha(this.color, 0xC0));
        context.text(WorkspaceUi.font(), Component.literal(this.text), this.x + 3, this.y + 2, this.textColor, true);
    }
}
