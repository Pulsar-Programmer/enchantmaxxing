package net.nosam08.enchantmaxxing.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Stacks its children in a column ({@link Algorithm#VERTICAL}) or a row
 * ({@link Algorithm#HORIZONTAL}), then aligns the stack inside itself. Children with absolute or
 * relative {@link Positioning} are left out of the stack and placed on their own.
 */
public class FlowLayout extends ParentUIComponent {

    public enum Algorithm { VERTICAL, HORIZONTAL }

    protected final Algorithm algorithm;
    protected final List<UIComponent> children = new ArrayList<>();
    private final List<UIComponent> childrenView = Collections.unmodifiableList(this.children);

    private Size contentSize = Size.zero();

    protected FlowLayout(Sizing horizontalSizing, Sizing verticalSizing, Algorithm algorithm) {
        super(horizontalSizing, verticalSizing);
        this.algorithm = algorithm;
    }

    // ---------------------------------------------------------------- children

    public FlowLayout child(UIComponent child) {
        this.children.add(child);
        this.adopt(child);
        return this;
    }

    public FlowLayout child(int index, UIComponent child) {
        this.children.add(index, child);
        this.adopt(child);
        return this;
    }

    public FlowLayout children(Collection<? extends UIComponent> children) {
        for (UIComponent child : children) this.child(child);
        return this;
    }

    @Override
    public FlowLayout removeChild(UIComponent child) {
        if (this.children.remove(child)) this.release(child);
        return this;
    }

    public FlowLayout clearChildren() {
        for (UIComponent child : List.copyOf(this.children)) this.removeChild(child);
        return this;
    }

    @Override
    public List<UIComponent> children() {
        return this.childrenView;
    }

    // ---------------------------------------------------------------- layout

    private boolean vertical() {
        return this.algorithm == Algorithm.VERTICAL;
    }

    @Override
    protected void layoutChildren(Size space) {
        Size childSpace = this.calculateChildSpace(space);
        boolean vertical = this.vertical();

        // Fixed, content and fill children first, so expanding children can share what's left.
        int used = 0;
        int cross = 0;
        for (UIComponent child : this.children) {
            if (!child.positioning().isLayout()) continue;
            Sizing main = vertical ? child.verticalSizing() : child.horizontalSizing();
            if (main.isExpand()) continue;
            child.inflate(childSpace);
            Size full = child.fullSize();
            used += vertical ? full.height() : full.width();
            cross = Math.max(cross, vertical ? full.width() : full.height());
        }

        int remaining = Math.max(0, (vertical ? childSpace.height() : childSpace.width()) - used);
        for (UIComponent child : this.children) {
            if (!child.positioning().isLayout()) continue;
            Sizing main = vertical ? child.verticalSizing() : child.horizontalSizing();
            if (!main.isExpand()) continue;
            Size expandSpace = vertical
                ? Size.of(childSpace.width(), Math.max(0, remaining - child.margins().vertical()))
                : Size.of(Math.max(0, remaining - child.margins().horizontal()), childSpace.height());
            child.inflate(expandSpace);
            Size full = child.fullSize();
            used += vertical ? full.height() : full.width();
            cross = Math.max(cross, vertical ? full.width() : full.height());
        }

        for (UIComponent child : this.children) {
            if (child.positioning().isLayout()) continue;
            child.inflate(childSpace);
        }

        this.contentSize = vertical ? Size.of(cross, used) : Size.of(used, cross);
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
        int innerX = this.x + this.padding.left();
        int innerY = this.y + this.padding.top();
        int innerW = this.width - this.padding.horizontal();
        int innerH = this.height - this.padding.vertical();

        if (this.vertical()) {
            int cursor = innerY + this.verticalAlignment.align(this.contentSize.height(), innerH);
            for (UIComponent child : this.children) {
                if (!child.positioning().isLayout()) continue;
                Size full = child.fullSize();
                child.moveTo(
                    innerX + child.margins().left() + this.horizontalAlignment.align(full.width(), innerW),
                    cursor + child.margins().top()
                );
                cursor += full.height();
            }
        } else {
            int cursor = innerX + this.horizontalAlignment.align(this.contentSize.width(), innerW);
            for (UIComponent child : this.children) {
                if (!child.positioning().isLayout()) continue;
                Size full = child.fullSize();
                child.moveTo(
                    cursor + child.margins().left(),
                    innerY + child.margins().top() + this.verticalAlignment.align(full.height(), innerH)
                );
                cursor += full.width();
            }
        }

        for (UIComponent child : this.children) {
            Positioning p = child.positioning();
            if (p.isLayout()) continue;
            Size full = child.fullSize();
            if (p.type() == Positioning.Type.ABSOLUTE) {
                child.moveTo(innerX + child.margins().left() + p.x(), innerY + child.margins().top() + p.y());
            } else {
                child.moveTo(
                    innerX + child.margins().left() + Math.round((innerW - full.width()) * (p.x() / 100f)),
                    innerY + child.margins().top() + Math.round((innerH - full.height()) * (p.y() / 100f))
                );
            }
        }
    }
}
