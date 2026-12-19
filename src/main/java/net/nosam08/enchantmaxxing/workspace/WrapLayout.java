package net.nosam08.enchantmaxxing.workspace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.Size;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * Lays its children out left to right and starts a new row when the next one wouldn't fit, like
 * words in a paragraph. Used for the color legend and the source chips.
 */
final class WrapLayout extends ParentUIComponent {

    private final List<UIComponent> children = new ArrayList<>();
    private final List<UIComponent> view = Collections.unmodifiableList(this.children);
    private final int gap;
    private int[] offsetX = new int[0];
    private int[] offsetY = new int[0];
    private Size contentSize = Size.zero();

    WrapLayout(Sizing horizontal, int gap) {
        super(horizontal, Sizing.content());
        this.gap = gap;
    }

    WrapLayout child(UIComponent child) {
        this.children.add(child);
        this.adopt(child);
        return this;
    }

    @Override
    public List<UIComponent> children() {
        return this.view;
    }

    @Override
    protected void layoutChildren(Size space) {
        Size childSpace = this.calculateChildSpace(space);
        int max = Math.max(1, childSpace.width());
        this.offsetX = new int[this.children.size()];
        this.offsetY = new int[this.children.size()];
        int cx = 0, cy = 0, rowH = 0, widest = 0;
        for (int i = 0; i < this.children.size(); i++) {
            UIComponent child = this.children.get(i);
            child.inflate(childSpace);
            Size full = child.fullSize();
            if (cx > 0 && cx + full.width() > max) {
                cy += rowH + this.gap;
                cx = 0;
                rowH = 0;
            }
            this.offsetX[i] = cx;
            this.offsetY[i] = cy;
            cx += full.width() + this.gap;
            rowH = Math.max(rowH, full.height());
            widest = Math.max(widest, cx - this.gap);
        }
        this.contentSize = Size.of(widest, this.children.isEmpty() ? 0 : cy + rowH);
    }

    @Override
    protected int determineHorizontalContentSize() {
        return this.contentSize.width() + this.padding.horizontal();
    }

    @Override
    protected int determineVerticalContentSize() {
        return this.contentSize.height() + this.padding.vertical();
    }

    @Override
    protected void positionChildren() {
        for (int i = 0; i < this.children.size(); i++) {
            UIComponent child = this.children.get(i);
            child.moveTo(
                this.x + this.padding.left() + this.offsetX[i] + child.margins().left(),
                this.y + this.padding.top() + this.offsetY[i] + child.margins().top()
            );
        }
    }
}
