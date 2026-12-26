package net.nosam08.enchantmaxxing.ui;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * A component that holds other components. Draws its {@link Surface}, then its children, clipped
 * to its own bounds unless {@link #allowOverflow(boolean)} is on (owo-ui's default is clipped, and
 * the enchant menu relies on that to hide level buttons in a zero-width row).
 */
public abstract class ParentUIComponent extends UIComponent {

    protected Insets padding = Insets.none();
    protected Surface surface = Surface.BLANK;
    protected HorizontalAlignment horizontalAlignment = HorizontalAlignment.LEFT;
    protected VerticalAlignment verticalAlignment = VerticalAlignment.TOP;
    protected boolean allowOverflow = false;

    protected ParentUIComponent(Sizing horizontalSizing, Sizing verticalSizing) {
        super(horizontalSizing, verticalSizing);
    }

    /** The children, in draw order. */
    public abstract List<UIComponent> children();

    /** Sizes the children and works out this component's content size. Runs before the final sizing. */
    protected abstract void layoutChildren(Size space);

    /** Places the children inside this component's final bounds. */
    protected abstract void positionChildren();

    @Override
    public void inflate(Size space) {
        this.space = space;
        this.layoutChildren(space);
        this.applySizing();
        this.positionChildren();
    }

    /** Space a child may fill: this component's inner size, or the offered space on content-sized axes. */
    protected Size calculateChildSpace(Size thisSpace) {
        int w = this.horizontalSizing.isContent()
            ? thisSpace.width() - this.padding.horizontal()
            : this.horizontalSizing.inflate(thisSpace.width(), () -> 0) - this.padding.horizontal();
        int h = this.verticalSizing.isContent()
            ? thisSpace.height() - this.padding.vertical()
            : this.verticalSizing.inflate(thisSpace.height(), () -> 0) - this.padding.vertical();
        return Size.of(Math.max(0, w), Math.max(0, h));
    }

    @Override
    protected void updateX(int x) {
        int dx = x - this.x;
        super.updateX(x);
        if (dx != 0) for (UIComponent child : this.children()) child.updateX(child.x + dx);
    }

    @Override
    protected void updateY(int y) {
        int dy = y - this.y;
        super.updateY(y);
        if (dy != 0) for (UIComponent child : this.children()) child.updateY(child.y + dy);
    }

    /** Mounts a child: records this as its parent and asks for a new layout. */
    protected void adopt(UIComponent child) {
        if (child.parent != null && child.parent != this) child.parent.removeChild(child);
        child.parent = this;
        this.markDirty();
    }

    protected void release(UIComponent child) {
        child.parent = null;
        child.hovered = false;
        this.markDirty();
    }

    /** Removes a child, if this container supports that. */
    public ParentUIComponent removeChild(UIComponent child) {
        throw new UnsupportedOperationException(this.getClass().getSimpleName() + " can't remove children");
    }

    // ---------------------------------------------------------------- properties

    public ParentUIComponent padding(Insets padding) {
        if (!padding.equals(this.padding)) {
            this.padding = padding;
            this.markDirty();
        }
        return this;
    }

    public Insets padding() {
        return this.padding;
    }

    public ParentUIComponent surface(Surface surface) {
        this.surface = surface;
        return this;
    }

    public Surface surface() {
        return this.surface;
    }

    public ParentUIComponent horizontalAlignment(HorizontalAlignment alignment) {
        if (alignment != this.horizontalAlignment) {
            this.horizontalAlignment = alignment;
            this.markDirty();
        }
        return this;
    }

    public HorizontalAlignment horizontalAlignment() {
        return this.horizontalAlignment;
    }

    public ParentUIComponent verticalAlignment(VerticalAlignment alignment) {
        if (alignment != this.verticalAlignment) {
            this.verticalAlignment = alignment;
            this.markDirty();
        }
        return this;
    }

    public VerticalAlignment verticalAlignment() {
        return this.verticalAlignment;
    }

    public ParentUIComponent allowOverflow(boolean allowOverflow) {
        this.allowOverflow = allowOverflow;
        return this;
    }

    public boolean allowOverflow() {
        return this.allowOverflow;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.surface.draw(context, this);
        this.drawChildren(context, mouseX, mouseY, partialTicks, delta, this.children());
    }

    protected void drawChildren(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta, List<UIComponent> children) {
        if (!this.allowOverflow) {
            if (this.width <= 0 || this.height <= 0) return;
            context.enableScissor(this.x, this.y, this.x + this.width, this.y + this.height);
        }
        for (UIComponent child : children) {
            child.draw(context, mouseX, mouseY, partialTicks, delta);
        }
        if (!this.allowOverflow) {
            context.disableScissor();
        }
    }

    // ---------------------------------------------------------------- input

    /** Whether the mouse can reach {@code child}: over the child, and not clipped out by this container. */
    protected boolean canReach(UIComponent child, double mouseX, double mouseY) {
        return child.isInBoundingBox(mouseX, mouseY) && (this.allowOverflow || this.isInBoundingBox(mouseX, mouseY));
    }

    @Override
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        super.updateHover(mouseX, mouseY, reachable);
        boolean childrenReachable = reachable && (this.allowOverflow || this.isInBoundingBox(mouseX, mouseY));
        for (UIComponent child : this.children()) {
            child.updateHover(mouseX, mouseY, childrenReachable);
        }
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        List<UIComponent> children = this.children();
        for (int i = children.size() - 1; i >= 0; i--) {
            UIComponent child = children.get(i);
            if (!this.canReach(child, click.x(), click.y())) continue;
            if (child.onMouseDown(click, doubled)) return true;
        }
        return super.onMouseDown(click, doubled);
    }

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        boolean handled = false;
        for (UIComponent child : this.children()) handled |= child.onMouseUp(click);
        return handled;
    }

    @Override
    public boolean onMouseDrag(MouseButtonEvent click, double deltaX, double deltaY) {
        boolean handled = false;
        for (UIComponent child : this.children()) handled |= child.onMouseDrag(click, deltaX, deltaY);
        return handled;
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        List<UIComponent> children = this.children();
        for (int i = children.size() - 1; i >= 0; i--) {
            UIComponent child = children.get(i);
            if (!this.canReach(child, mouseX, mouseY)) continue;
            if (child.onMouseScroll(mouseX, mouseY, amount)) return true;
        }
        return false;
    }

    @Override
    @Nullable
    public UIComponent childAt(double mouseX, double mouseY) {
        if (!this.allowOverflow && !this.isInBoundingBox(mouseX, mouseY)) return null;
        List<UIComponent> children = this.children();
        for (int i = children.size() - 1; i >= 0; i--) {
            UIComponent found = children.get(i).childAt(mouseX, mouseY);
            if (found != null) return found;
        }
        return this.isInBoundingBox(mouseX, mouseY) ? this : null;
    }
}
