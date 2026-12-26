package net.nosam08.enchantmaxxing.ui;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.cursor.CursorTypes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A screen whose contents are a tree of {@link UIComponent}s, built once by {@link #build} and laid
 * out again whenever something in the tree changes or the window is resized. Stands in for owo-ui's
 * {@code BaseOwoScreen}: the vanilla background is drawn first, then the tree, then the tooltip of
 * whatever component is under the mouse.
 */
public abstract class BaseUIScreen<R extends ParentUIComponent> extends Screen {

    protected R uiRoot;
    @Nullable private UIComponent focusedComponent;
    private long lastFrameNanos = 0;

    protected BaseUIScreen() {
        this(Component.empty());
    }

    protected BaseUIScreen(Component title) {
        super(title);
    }

    /** For tests, where no game is running. */
    protected BaseUIScreen(@Nullable Minecraft minecraft, @Nullable Font font, Component title) {
        super(minecraft, font, title);
    }

    /** Creates the empty root container, sized to the whole screen. */
    protected abstract R createRoot();

    /** Fills the root with this screen's components. Runs once per screen instance. */
    protected abstract void build(R rootComponent);

    @Override
    protected void init() {
        super.init();
        if (this.uiRoot == null) {
            this.uiRoot = this.createRoot();
            this.build(this.uiRoot);
        }
        this.uiRoot.markDirty();
        this.relayoutIfNeeded();
    }

    private void relayoutIfNeeded() {
        if (this.uiRoot == null || !this.uiRoot.layoutDirty) return;
        // A layout can mark the tree dirty again (e.g. a label measuring new text); a few passes settle it.
        for (int pass = 0; pass < 3 && this.uiRoot.layoutDirty; pass++) {
            this.uiRoot.layoutDirty = false;
            this.uiRoot.inflate(Size.of(this.width, this.height));
            this.uiRoot.moveTo(0, 0);
        }
        this.uiRoot.layoutDirty = false;
    }

    /** Game ticks since the last frame, used for smooth scrolling and animations. */
    private float frameDelta() {
        long now = System.nanoTime();
        float delta = this.lastFrameNanos == 0 ? 0f : (now - this.lastFrameNanos) / 1_000_000f / 50f;
        this.lastFrameNanos = now;
        return Math.min(delta, 20f);
    }

    /** As of 26.4 the extractor carries the mouse position and partial tick itself. */
    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        super.extractRenderState(context);
        if (this.uiRoot == null) return;

        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        float partialTicks = context.partialTicks();

        float delta = this.frameDelta();
        this.relayoutIfNeeded();
        if (this.focusedComponent != null && !this.isAttached(this.focusedComponent)) {
            this.setFocusedComponent(null);
        }
        this.uiRoot.updateHover(mouseX, mouseY, true);
        this.uiRoot.draw(context, mouseX, mouseY, partialTicks, delta);

        UIComponent hovered = this.uiRoot.childAt(mouseX, mouseY);
        if (hovered == null) return;
        if (hovered.cursorStyle() == CursorStyle.HAND) {
            context.requestCursor(CursorTypes.POINTING_HAND);
        }
        List<Component> tooltip = hovered.tooltip();
        TooltipIcon icon = hovered.tooltipIcon();
        if (icon != null) {
            this.drawIconTooltip(context, icon, tooltip == null ? List.of() : tooltip, mouseX, mouseY);
        } else if (tooltip != null && !tooltip.isEmpty()) {
            context.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
        }
    }

    /** Gap between a tooltip's icon and its text. */
    private static final int TOOLTIP_ICON_GAP = 4;
    private static final int TOOLTIP_BACKGROUND = 0xF0100010;
    private static final int TOOLTIP_BORDER_TOP = 0x505000FF;
    private static final int TOOLTIP_BORDER_BOTTOM = 0x5028007F;

    /**
     * Draws a tooltip with a 16x16 icon on the left and the text lines to its right, in the classic
     * purple-bordered tooltip look, placed and kept on screen the way vanilla places its tooltips. It is
     * drawn last in the frame, so it sits on top of the component tree.
     */
    private void drawIconTooltip(GuiGraphicsExtractor context, TooltipIcon icon, List<Component> lines, int mouseX, int mouseY) {
        int textWidth = 0;
        for (Component line : lines) textWidth = Math.max(textWidth, this.font.width(line));
        int textHeight = lines.isEmpty() ? 0 : lines.size() * (this.font.lineHeight + 1) - 1;

        int w = TooltipIcon.SIZE + (lines.isEmpty() ? 0 : TOOLTIP_ICON_GAP + textWidth);
        int h = Math.max(TooltipIcon.SIZE, textHeight);

        int x = mouseX + 12;
        int y = mouseY - 12;
        if (x + w + 4 > this.width) x = Math.max(4, mouseX - 16 - w);
        y = Math.max(4, Math.min(y, this.height - h - 4));

        // Background and border, the same shape as the pre-1.20.5 vanilla tooltip.
        context.fill(x - 3, y - 4, x + w + 3, y - 3, TOOLTIP_BACKGROUND);
        context.fill(x - 3, y + h + 3, x + w + 3, y + h + 4, TOOLTIP_BACKGROUND);
        context.fill(x - 3, y - 3, x + w + 3, y + h + 3, TOOLTIP_BACKGROUND);
        context.fill(x - 4, y - 3, x - 3, y + h + 3, TOOLTIP_BACKGROUND);
        context.fill(x + w + 3, y - 3, x + w + 4, y + h + 3, TOOLTIP_BACKGROUND);
        context.fillGradient(x - 3, y - 2, x - 2, y + h + 2, TOOLTIP_BORDER_TOP, TOOLTIP_BORDER_BOTTOM);
        context.fillGradient(x + w + 2, y - 2, x + w + 3, y + h + 2, TOOLTIP_BORDER_TOP, TOOLTIP_BORDER_BOTTOM);
        context.fill(x - 3, y - 3, x + w + 3, y - 2, TOOLTIP_BORDER_TOP);
        context.fill(x - 3, y + h + 2, x + w + 3, y + h + 3, TOOLTIP_BORDER_BOTTOM);

        icon.draw(context, x, y + (h - TooltipIcon.SIZE) / 2);

        int textX = x + TooltipIcon.SIZE + TOOLTIP_ICON_GAP;
        int textY = y + (h - textHeight) / 2;
        for (Component line : lines) {
            context.text(this.font, line, textX, textY, 0xFFFFFFFF, true);
            textY += this.font.lineHeight + 1;
        }
    }

    /** True if the component is still part of this screen's tree. */
    private boolean isAttached(@Nullable UIComponent component) {
        if (component == null) return false;
        UIComponent root = component;
        while (root.parent() != null) root = root.parent();
        return root == this.uiRoot;
    }

    /** True if the component is attached and not clipped out by a zero-sized ancestor (e.g. a collapsed level row). */
    private boolean isVisibleInTree(@Nullable UIComponent component) {
        if (component == null || this.uiRoot == null) return false;
        if (component.width() <= 0 || component.height() <= 0) return false;
        UIComponent cur = component;
        while (cur.parent() != null) {
            ParentUIComponent parent = cur.parent();
            if (!parent.allowOverflow() && (parent.width() <= 0 || parent.height() <= 0)) {
                return false;
            }
            cur = parent;
        }
        return cur == this.uiRoot;
    }

    /** True while a text box on this screen takes the keys, so hotkeys should stay quiet. */
    public boolean isTyping() {
        return this.focusedComponent instanceof TextBoxComponent && this.isFocusableInTree(this.focusedComponent);
    }

    /** Puts the cursor in a text box without a click. */
    protected void focusTextBox(TextBoxComponent textBox) {
        this.setFocusedComponent(textBox);
    }

    private boolean isFocusableInTree(@Nullable UIComponent component) {
        return component != null && component.canFocus() && this.isVisibleInTree(component);
    }

    private void setFocusedComponent(@Nullable UIComponent component) {
        if (this.focusedComponent == component) return;
        if (this.focusedComponent != null) {
            this.focusedComponent.setFocused(false);
        }
        this.focusedComponent = component;
        if (component != null) {
            component.setFocused(true);
        }
    }

    private void focusAndReveal(UIComponent target) {
        this.setFocusedComponent(target);
        for (ParentUIComponent p = target.parent(); p != null; p = p.parent()) {
            if (p instanceof ScrollContainer<?> scroller) {
                scroller.scrollToShow(target);
            }
        }
    }

    /**
     * Lists the components focus can move between, in tree order. The focused component is always
     * included: pressing it may have disabled or collapsed it, and focus still moves on from there.
     */
    private void collectFocusOrder(UIComponent node, List<UIComponent> out) {
        if (this.isFocusableInTree(node) || node == this.focusedComponent) {
            out.add(node);
        }
        if (node instanceof ParentUIComponent parent) {
            for (UIComponent child : parent.children()) {
                this.collectFocusOrder(child, out);
            }
        }
    }

    /** Moves focus to the next (or previous) component in tree order, wrapping around at the ends. */
    private boolean moveFocusCycle(boolean reverse) {
        if (this.uiRoot == null) return false;
        List<UIComponent> order = new ArrayList<>();
        this.collectFocusOrder(this.uiRoot, order);
        int size = order.size();
        if (size == 0) return false;
        int currentIdx = this.focusedComponent == null ? -1 : order.indexOf(this.focusedComponent);
        int start = currentIdx == -1 ? (reverse ? size - 1 : 0) : Math.floorMod(currentIdx + (reverse ? -1 : 1), size);
        for (int i = 0; i < size; i++) {
            int idx = Math.floorMod(start + (reverse ? -i : i), size);
            UIComponent candidate = order.get(idx);
            if (this.isFocusableInTree(candidate)) {
                this.focusAndReveal(candidate);
                return true;
            }
        }
        return false;
    }

    /** Moves focus to the nearest component in a direction, preferring ones in line with the focused one. */
    private boolean moveFocusDirection(int dx, int dy) {
        if (this.uiRoot == null) return false;
        if (!this.isAttached(this.focusedComponent)) {
            return this.moveFocusCycle(dx < 0 || dy < 0);
        }
        List<UIComponent> candidates = new ArrayList<>();
        this.collectFocusOrder(this.uiRoot, candidates);

        double cx = this.focusedComponent.x() + this.focusedComponent.width() / 2.0;
        double cy = this.focusedComponent.y() + this.focusedComponent.height() / 2.0;
        UIComponent best = null;
        double bestScore = Double.POSITIVE_INFINITY;

        for (UIComponent candidate : candidates) {
            if (candidate == this.focusedComponent) continue;
            double tx = candidate.x() + candidate.width() / 2.0;
            double ty = candidate.y() + candidate.height() / 2.0;
            double ddx = tx - cx;
            double ddy = ty - cy;
            if ((dx > 0 && ddx <= 0) || (dx < 0 && ddx >= 0) || (dy > 0 && ddy <= 0) || (dy < 0 && ddy >= 0)) {
                continue;
            }
            double primary = dx != 0 ? Math.abs(ddx) : Math.abs(ddy);
            double cross = dx != 0 ? Math.abs(ddy) : Math.abs(ddx);
            double score = primary + 4.0 * cross;
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        if (best == null) return false;
        this.focusAndReveal(best);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (this.uiRoot != null) {
            this.relayoutIfNeeded();
            UIComponent target = this.uiRoot.childAt(click.x(), click.y());
            this.setFocusedComponent(this.isFocusableInTree(target) ? target : null);
            boolean handled = this.uiRoot.onMouseDown(click, doubled);
            if (handled) return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (this.uiRoot != null && this.uiRoot.onMouseUp(click)) return true;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        if (this.uiRoot != null && this.uiRoot.onMouseDrag(click, deltaX, deltaY)) return true;
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.uiRoot != null && this.uiRoot.onMouseScroll(mouseX, mouseY, verticalAmount)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        this.relayoutIfNeeded();
        if (this.isFocusableInTree(this.focusedComponent) && this.focusedComponent.onKeyPress(event)) {
            return true;
        }
        if (event.isEscape()) {
            return super.keyPressed(event);
        }
        if (this.uiRoot != null) {
            if (event.isCycleFocus() && this.moveFocusCycle(event.hasShiftDown())) return true;
            if (event.isLeft() && this.moveFocusDirection(-1, 0)) return true;
            if (event.isRight() && this.moveFocusDirection(1, 0)) return true;
            if (event.isUp() && this.moveFocusDirection(0, -1)) return true;
            if (event.isDown() && this.moveFocusDirection(0, 1)) return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.isFocusableInTree(this.focusedComponent) && this.focusedComponent.onCharTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }
}
