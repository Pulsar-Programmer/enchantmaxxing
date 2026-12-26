package net.nosam08.enchantmaxxing.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/**
 * Shows one child through a viewport that scrolls along one axis, with smooth scrolling and an
 * optional draggable scrollbar. The mouse wheel scrolls it 15 pixels per notch, as in owo-ui.
 */
public class ScrollContainer<C extends UIComponent> extends ParentUIComponent {

    public enum ScrollDirection { VERTICAL, HORIZONTAL }

    /** Draws the scrollbar: the track spans the viewport edge, the handle is the part to show. */
    @FunctionalInterface
    public interface Scrollbar {
        void draw(GuiGraphicsExtractor context, int trackX, int trackY, int trackWidth, int trackHeight,
                  int handleX, int handleY, int handleWidth, int handleHeight, boolean active);

        /** Vanilla's scrollbar sprites, the ones used by its option and world lists. */
        static Scrollbar vanilla() {
            Identifier background = Identifier.withDefaultNamespace("widget/scroller_background");
            Identifier handle = Identifier.withDefaultNamespace("widget/scroller");
            return (context, tx, ty, tw, th, hx, hy, hw, hh, active) -> {
                context.blitSprite(GuiPipeline.TEXTURED, background, tx, ty, tw, th);
                context.blitSprite(GuiPipeline.TEXTURED, handle, hx, hy, hw, hh);
            };
        }

        /** A plain filled handle with no track. */
        static Scrollbar flat(Color color) {
            return (context, tx, ty, tw, th, hx, hy, hw, hh, active) -> context.fill(hx, hy, hx + hw, hy + hh, color.argb());
        }
    }

    protected static final int SCROLL_STEP = 15;

    protected final ScrollDirection direction;
    protected final C child;
    private final List<UIComponent> childList;

    protected int scrollbarThiccness = 3;
    protected Scrollbar scrollbar = Scrollbar.flat(Color.ofArgb(0xA0000000));

    protected double scrollOffset = 0;
    protected double currentScrollPosition = 0;
    protected int maxScroll = 0;
    protected boolean scrollbaring = false;

    private int childBaseX, childBaseY;
    private int lastHandleLength = 0;

    protected ScrollContainer(ScrollDirection direction, Sizing horizontalSizing, Sizing verticalSizing, C child) {
        super(horizontalSizing, verticalSizing);
        this.direction = direction;
        this.child = child;
        this.childList = List.of(child);
        this.adopt(child);
    }

    public C child() {
        return this.child;
    }

    @Override
    public List<UIComponent> children() {
        return this.childList;
    }

    public ScrollContainer<C> scrollbarThiccness(int thiccness) {
        this.scrollbarThiccness = thiccness;
        return this;
    }

    public ScrollContainer<C> scrollbar(Scrollbar scrollbar) {
        this.scrollbar = scrollbar;
        return this;
    }

    private boolean vertical() {
        return this.direction == ScrollDirection.VERTICAL;
    }

    /** Length of the viewport along the scroll axis, inside the padding. */
    private int viewport() {
        return this.vertical() ? this.height - this.padding.vertical() : this.width - this.padding.horizontal();
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void layoutChildren(Size space) {
        this.child.inflate(this.calculateChildSpace(space));
    }

    @Override
    protected int determineHorizontalContentSize() {
        return this.child.fullSize().width() + this.padding.horizontal();
    }

    @Override
    protected int determineVerticalContentSize() {
        return this.child.fullSize().height() + this.padding.vertical();
    }

    @Override
    protected void positionChildren() {
        Size full = this.child.fullSize();
        int innerW = this.width - this.padding.horizontal();
        int innerH = this.height - this.padding.vertical();

        // Align only where there's room; once the child overflows, it starts at the leading edge.
        int alignX = Math.max(0, this.horizontalAlignment.align(full.width(), innerW));
        int alignY = Math.max(0, this.verticalAlignment.align(full.height(), innerH));
        if (this.vertical()) alignY = full.height() > innerH ? 0 : alignY;
        else alignX = full.width() > innerW ? 0 : alignX;

        this.childBaseX = alignX + this.padding.left() + this.child.margins().left();
        this.childBaseY = alignY + this.padding.top() + this.child.margins().top();

        this.maxScroll = Math.max(0, (this.vertical() ? full.height() : full.width()) - this.viewport());
        this.scrollOffset = clamp(this.scrollOffset, 0, this.maxScroll);
        this.currentScrollPosition = clamp(this.currentScrollPosition, 0, this.maxScroll);
        this.placeChild();
    }

    private void placeChild() {
        int scroll = (int) Math.round(this.currentScrollPosition);
        int cx = this.x + this.childBaseX - (this.vertical() ? 0 : scroll);
        int cy = this.y + this.childBaseY - (this.vertical() ? scroll : 0);
        this.child.moveTo(cx, cy);
    }

    // ---------------------------------------------------------------- scrolling

    public ScrollContainer<C> scrollTo(double offset) {
        this.scrollOffset = clamp(offset, 0, this.maxScroll);
        return this;
    }

    /** Whether the child is longer than the viewport. */
    public boolean canScroll() {
        return this.maxScroll > 0;
    }

    /** Scrolls smoothly by this many pixels, towards the end when positive. */
    public void scrollBy(double amount) {
        this.scrollBy(amount, false);
    }

    protected void scrollBy(double amount, boolean instant) {
        this.scrollOffset = clamp(this.scrollOffset + amount, 0, this.maxScroll);
        if (instant) this.currentScrollPosition = this.scrollOffset;
    }

    /**
     * Scrolls just far enough that {@code target} (a descendant) sits inside the viewport. Measures from
     * where the current scroll will come to rest, so it stays right while smooth scrolling is under way.
     */
    public void scrollToShow(UIComponent target) {
        if (this.maxScroll <= 0) return;
        boolean vertical = this.vertical();
        double unscrolled = (vertical ? target.y() - this.y - this.padding.top() : target.x() - this.x - this.padding.left())
            + Math.round(this.currentScrollPosition);
        double overshoot = unscrolled + (vertical ? target.height() : target.width()) - this.viewport();
        // The leading edge wins when the target is longer than the viewport.
        this.scrollTo(Math.min(unscrolled, Math.max(overshoot, this.scrollOffset)));
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        if (this.canReach(this.child, mouseX, mouseY) && this.child.onMouseScroll(mouseX, mouseY, amount)) {
            return true;
        }
        this.scrollBy(-amount * SCROLL_STEP, false);
        return true;
    }

    private boolean showsScrollbar() {
        return this.maxScroll > 0 && this.scrollbarThiccness > 0;
    }

    private boolean isInScrollbar(double mouseX, double mouseY) {
        if (!this.showsScrollbar()) return false;
        if (this.vertical()) {
            int trackX = this.x + this.width - this.padding.right() - this.scrollbarThiccness;
            return mouseX >= trackX && mouseX < trackX + this.scrollbarThiccness
                && mouseY >= this.y + this.padding.top() && mouseY < this.y + this.height - this.padding.bottom();
        }
        int trackY = this.y + this.height - this.padding.bottom() - this.scrollbarThiccness;
        return mouseY >= trackY && mouseY < trackY + this.scrollbarThiccness
            && mouseX >= this.x + this.padding.left() && mouseX < this.x + this.width - this.padding.right();
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && this.isInScrollbar(click.x(), click.y())) {
            this.scrollbaring = true;
            return true;
        }
        return super.onMouseDown(click, doubled);
    }

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        this.scrollbaring = false;
        return super.onMouseUp(click);
    }

    @Override
    public boolean onMouseDrag(MouseButtonEvent click, double deltaX, double deltaY) {
        if (!this.scrollbaring) return super.onMouseDrag(click, deltaX, deltaY);
        int free = this.viewport() - this.lastHandleLength;
        if (free > 0) {
            double delta = this.vertical() ? deltaY : deltaX;
            this.scrollBy(delta * (this.maxScroll / (double) free), true);
        }
        return true;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        double step = Math.min(1.0, Math.max(0.0, delta * 0.5));
        this.currentScrollPosition += (this.scrollOffset - this.currentScrollPosition) * step;
        if (Math.abs(this.scrollOffset - this.currentScrollPosition) < 0.5) this.currentScrollPosition = this.scrollOffset;
        this.placeChild();

        this.surface.draw(context, this);
        if (this.width > 0 && this.height > 0) {
            context.enableScissor(this.x, this.y, this.x + this.width, this.y + this.height);
            this.child.draw(context, mouseX, mouseY, partialTicks, delta);
            context.disableScissor();
        }

        if (!this.showsScrollbar()) return;
        int viewport = this.viewport();
        int content = viewport + this.maxScroll;
        int handle = Math.max(8, Math.min(viewport, (int) ((viewport / (double) content) * viewport)));
        this.lastHandleLength = handle;
        int handleOffset = (int) ((viewport - handle) * (this.currentScrollPosition / this.maxScroll));

        if (this.vertical()) {
            int trackX = this.x + this.width - this.padding.right() - this.scrollbarThiccness;
            int trackY = this.y + this.padding.top();
            this.scrollbar.draw(context, trackX, trackY, this.scrollbarThiccness, viewport,
                trackX, trackY + handleOffset, this.scrollbarThiccness, handle, this.scrollbaring);
        } else {
            int trackX = this.x + this.padding.left();
            int trackY = this.y + this.height - this.padding.bottom() - this.scrollbarThiccness;
            this.scrollbar.draw(context, trackX, trackY, viewport, this.scrollbarThiccness,
                trackX + handleOffset, trackY, handle, this.scrollbarThiccness, this.scrollbaring);
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
