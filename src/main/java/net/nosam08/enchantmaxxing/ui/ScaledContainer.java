package net.nosam08.enchantmaxxing.ui;

import java.util.List;
import java.util.function.DoubleSupplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Lays out and draws one child at a fraction of the player's GUI scale, so a screen can fit more.
 * The child has its own coordinates, starting at 0,0; mouse positions are converted on the way in.
 */
public class ScaledContainer<C extends UIComponent> extends ParentUIComponent {

    private final C child;
    private final List<UIComponent> childList;
    private final DoubleSupplier scale;

    public ScaledContainer(C child, DoubleSupplier scale) {
        super(Sizing.fill(), Sizing.fill());
        this.child = child;
        this.childList = List.of(child);
        this.scale = scale;
        this.adopt(child);
    }

    /** A part of the GUI scale, rounded up to whole screen pixels so text stays sharp. Scales 1 and 2 are already small. */
    public static int shrink(int guiScale, double size) {
        return guiScale <= 2 ? guiScale : (int) Math.ceil(guiScale * size);
    }

    /** What to multiply the current GUI scale by to {@link #shrink} it. */
    public static double ratio(double size) {
        int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        return shrink(guiScale, size) / (double) guiScale;
    }

    public C child() {
        return this.child;
    }

    @Override
    public List<UIComponent> children() {
        return this.childList;
    }

    private double localX(double x) {
        return (x - this.x) / this.scale.getAsDouble();
    }

    private double localY(double y) {
        return (y - this.y) / this.scale.getAsDouble();
    }

    private MouseButtonEvent local(MouseButtonEvent click) {
        return new MouseButtonEvent(this.localX(click.x()), this.localY(click.y()), click.buttonInfo());
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void layoutChildren(Size space) {
        double k = this.scale.getAsDouble();
        this.child.inflate(Size.of((int) Math.ceil(space.width() / k), (int) Math.ceil(space.height() / k)));
    }

    @Override
    protected void positionChildren() {
        this.child.moveTo(0, 0);
    }

    // The child stays at 0,0 in its own coordinates wherever this container goes.

    @Override
    protected void updateX(int x) {
        this.x = x;
    }

    @Override
    protected void updateY(int y) {
        this.y = y;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.surface.draw(context, this);
        float k = (float) this.scale.getAsDouble();
        context.pose().pushMatrix();
        context.pose().translate(this.x, this.y);
        context.pose().scale(k, k);
        this.child.draw(context, (int) this.localX(mouseX), (int) this.localY(mouseY), partialTicks, delta);
        context.pose().popMatrix();
    }

    // ---------------------------------------------------------------- input

    @Override
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        this.child.updateHover(this.localX(mouseX), this.localY(mouseY), reachable);
    }

    @Override
    @Nullable
    public UIComponent childAt(double mouseX, double mouseY) {
        return this.child.childAt(this.localX(mouseX), this.localY(mouseY));
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        return this.child.onMouseDown(this.local(click), doubled);
    }

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        return this.child.onMouseUp(this.local(click));
    }

    @Override
    public boolean onMouseDrag(MouseButtonEvent click, double deltaX, double deltaY) {
        double k = this.scale.getAsDouble();
        return this.child.onMouseDrag(this.local(click), deltaX / k, deltaY / k);
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        return this.child.onMouseScroll(this.localX(mouseX), this.localY(mouseY), amount);
    }
}
