package net.nosam08.enchantmaxxing.trims;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * What the Trim Maxxing screens share: one centered panel, filled again on every change and when the
 * window is resized. Escape and the trims key go back to the screen it was opened from.
 */
abstract class TrimScreen extends BaseUIScreen<FlowLayout> {

    static final int GAP = 8;
    /** Ticks between looks for changes made while the screen is open, such as a template picked up. */
    private static final int REFRESH = 20;

    protected final TrimPlan plan = TrimStore.PLAN;
    protected final FlowLayout panel = TrimWidgets.column();
    @Nullable protected final Screen parent;
    /** What you have on you, as last shown. */
    protected Map<Step, Map<String, Integer>> carried = Map.of();
    private String shown = "";
    private int ticks = 0;

    protected TrimScreen(@Nullable Screen parent) {
        super(Component.translatable("key.enchantify.trims"));
        this.parent = parent;
    }

    /** Fills the empty panel. */
    protected abstract void fill();

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void build(FlowLayout root) {
        root.surface(Surface.VANILLA_TRANSLUCENT);
        root.horizontalAlignment(HorizontalAlignment.CENTER);
        root.verticalAlignment(VerticalAlignment.CENTER);
        this.panel.surface(Surface.DARK_PANEL);
        this.panel.padding(Insets.of(GAP));
        root.child(this.panel);
    }

    @Override
    protected void init() {
        this.refresh();
        super.init();
    }

    protected void refresh() {
        this.panel.clearChildren();
        this.carried = TrimSightings.carried(this.plan);
        this.fill();
        this.shown = this.plan.toJson().toString();
    }

    /** Makes a change to the plan and saves it. */
    protected void change(Runnable change) {
        change.run();
        TrimStore.save();
        this.refresh();
    }

    @Override
    public void tick() {
        super.tick();
        if (++this.ticks % REFRESH == 0 && (!this.plan.toJson().toString().equals(this.shown)
            || !TrimSightings.carried(this.plan).equals(this.carried))) this.refresh();
    }

    protected void open(Screen screen) {
        this.minecraft.gui.setScreen(screen);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (FttControls.trims().matches(event) && !this.isInputCaptured()) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        // The server may have closed the chest meanwhile, say because it was broken.
        boolean gone = this.parent instanceof AbstractContainerScreen<?> container
            && (this.minecraft.player == null || this.minecraft.player.containerMenu != container.getMenu());
        this.minecraft.gui.setScreen(gone ? null : this.parent);
    }
}
