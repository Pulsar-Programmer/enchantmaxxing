package net.nosam08.enchantmaxxing.ui;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Base of FTT's small built-in UI layer, which replaces the parts of owo-ui the mod used.
 * A component has a size decided by its {@link Sizing}, a position given by its parent, optional
 * margins, an optional tooltip and cursor, and mouse events.
 *
 * <p>Layout runs in two steps: {@link #inflate(Size)} works out sizes (and, for containers, where
 * the children sit relative to this component), and {@link #moveTo(int, int)} places the whole
 * subtree on screen. Any change that affects layout calls {@link #markDirty()}, and the screen
 * redoes the layout before the next frame.
 */
public abstract class UIComponent {

    @FunctionalInterface
    public interface MouseDown {
        boolean onMouseDown(MouseButtonEvent click, boolean doubled);
    }

    @FunctionalInterface
    public interface MouseEnter {
        void onMouseEnter();
    }

    @FunctionalInterface
    public interface MouseLeave {
        void onMouseLeave();
    }

    @Nullable protected ParentUIComponent parent;

    protected int x, y, width, height;
    protected Size space = Size.zero();

    protected Sizing horizontalSizing;
    protected Sizing verticalSizing;
    protected Insets margins = Insets.none();
    protected Positioning positioning = Positioning.layout();
    protected CursorStyle cursorStyle = CursorStyle.NONE;
    @Nullable protected List<Component> tooltip;

    protected boolean hovered = false;
    protected boolean focused = false;
    /** Only meaningful on the root: set when anything in the tree needs a new layout. */
    protected boolean layoutDirty = true;

    private final EventSource<MouseDown> mouseDown = new EventSource<>();
    private final EventSource<MouseEnter> mouseEnter = new EventSource<>();
    private final EventSource<MouseLeave> mouseLeave = new EventSource<>();

    protected UIComponent(Sizing horizontalSizing, Sizing verticalSizing) {
        this.horizontalSizing = horizontalSizing;
        this.verticalSizing = verticalSizing;
    }

    // ---------------------------------------------------------------- drawing

    public abstract void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta);

    // ---------------------------------------------------------------- layout

    /** Measures this component in the space its parent offers. */
    public void inflate(Size space) {
        this.space = space;
        this.applySizing();
    }

    protected void applySizing() {
        this.width = Math.max(0, this.horizontalSizing.inflate(this.space.width(), this::determineHorizontalContentSize));
        this.height = Math.max(0, this.verticalSizing.inflate(this.space.height(), this::determineVerticalContentSize));
    }

    /** Width when sized to content. */
    protected int determineHorizontalContentSize() {
        return 0;
    }

    /** Height when sized to content. */
    protected int determineVerticalContentSize() {
        return 0;
    }

    /** Asks for a fresh layout. The space argument is kept for call-site compatibility with owo-ui. */
    public void layout(Size space) {
        this.markDirty();
    }

    /** Places this component (and, for containers, everything inside it) at the given screen position. */
    public void moveTo(int x, int y) {
        this.updateX(x);
        this.updateY(y);
    }

    protected void updateX(int x) {
        this.x = x;
    }

    protected void updateY(int y) {
        this.y = y;
    }

    /** Flags the tree this component belongs to for a new layout. */
    public void markDirty() {
        UIComponent root = this;
        while (root.parent != null) root = root.parent;
        root.layoutDirty = true;
    }

    // ---------------------------------------------------------------- properties

    public UIComponent horizontalSizing(Sizing sizing) {
        if (!sizing.equals(this.horizontalSizing)) {
            this.horizontalSizing = sizing;
            this.markDirty();
        }
        return this;
    }

    public Sizing horizontalSizing() {
        return this.horizontalSizing;
    }

    public UIComponent verticalSizing(Sizing sizing) {
        if (!sizing.equals(this.verticalSizing)) {
            this.verticalSizing = sizing;
            this.markDirty();
        }
        return this;
    }

    public Sizing verticalSizing() {
        return this.verticalSizing;
    }

    public UIComponent sizing(Sizing horizontal, Sizing vertical) {
        this.horizontalSizing(horizontal);
        this.verticalSizing(vertical);
        return this;
    }

    public UIComponent margins(Insets margins) {
        if (!margins.equals(this.margins)) {
            this.margins = margins;
            this.markDirty();
        }
        return this;
    }

    public Insets margins() {
        return this.margins;
    }

    public UIComponent positioning(Positioning positioning) {
        if (!positioning.equals(this.positioning)) {
            this.positioning = positioning;
            this.markDirty();
        }
        return this;
    }

    public Positioning positioning() {
        return this.positioning;
    }

    public UIComponent cursorStyle(CursorStyle style) {
        this.cursorStyle = style;
        return this;
    }

    public CursorStyle cursorStyle() {
        return this.cursorStyle;
    }

    public UIComponent tooltip(@Nullable Component tooltip) {
        this.tooltip = tooltip == null ? null : List.of(tooltip);
        return this;
    }

    public UIComponent tooltip(@Nullable List<Component> tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    /** The tooltip lines to show while this component is the one under the mouse, or null. */
    @Nullable
    public List<Component> tooltip() {
        return this.tooltip;
    }

    /**
     * A picture to show in this component's tooltip, beside {@link #tooltip()}'s lines, or null for a
     * plain text tooltip. With an icon the tooltip shows even when there are no text lines.
     */
    @Nullable
    public TooltipIcon tooltipIcon() {
        return null;
    }

    public int x() {
        return this.x;
    }

    public int y() {
        return this.y;
    }

    public int width() {
        return this.width;
    }

    public int height() {
        return this.height;
    }

    /** Size including margins. */
    public Size fullSize() {
        return Size.of(this.width + this.margins.horizontal(), this.height + this.margins.vertical());
    }

    @Nullable
    public ParentUIComponent parent() {
        return this.parent;
    }

    public boolean hasParent() {
        return this.parent != null;
    }

    public boolean isInBoundingBox(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
    }

    public boolean hovered() {
        return this.hovered;
    }

    /** Whether this component can receive keyboard focus. */
    public boolean canFocus() {
        return false;
    }

    public boolean isFocused() {
        return this.focused;
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
    }

    // ---------------------------------------------------------------- input

    public EventSource<MouseDown> mouseDown() {
        return this.mouseDown;
    }

    public EventSource<MouseEnter> mouseEnter() {
        return this.mouseEnter;
    }

    public EventSource<MouseLeave> mouseLeave() {
        return this.mouseLeave;
    }

    /** Called when a mouse button goes down over this component. Returns true if it was handled. */
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        boolean handled = false;
        for (MouseDown subscriber : this.mouseDown.subscribers()) {
            handled |= subscriber.onMouseDown(click, doubled);
        }
        return handled;
    }

    public boolean onMouseUp(MouseButtonEvent click) {
        return false;
    }

    public boolean onMouseDrag(MouseButtonEvent click, double deltaX, double deltaY) {
        return false;
    }

    /** Called with the vertical wheel amount while the mouse is over this component. */
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        return false;
    }

    public boolean onKeyPress(KeyEvent event) {
        return false;
    }

    public boolean onCharTyped(CharacterEvent event) {
        return false;
    }

    /** Updates hover state (firing enter/leave events). {@code reachable} is false when an ancestor clips the mouse out. */
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        boolean now = reachable && this.isInBoundingBox(mouseX, mouseY);
        if (now != this.hovered) {
            this.hovered = now;
            if (now) {
                for (MouseEnter subscriber : this.mouseEnter.subscribers()) subscriber.onMouseEnter();
            } else {
                for (MouseLeave subscriber : this.mouseLeave.subscribers()) subscriber.onMouseLeave();
            }
        }
    }

    /** The deepest component under the mouse, or null if the mouse isn't over this one. */
    @Nullable
    public UIComponent childAt(double mouseX, double mouseY) {
        return this.isInBoundingBox(mouseX, mouseY) ? this : null;
    }
}
