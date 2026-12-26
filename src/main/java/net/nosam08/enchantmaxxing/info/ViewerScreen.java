package net.nosam08.enchantmaxxing.info;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScaledContainer;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * What the viewer's screens share: one centered panel, drawn small so it fits a lot, that scrolls
 * once it is taller than the screen. Escape goes back to the screen it was opened from.
 */
abstract class ViewerScreen extends BaseUIScreen<ScaledContainer<ScrollContainer<FlowLayout>>> {

    private static final int PADDING = 8;
    private static final int MARGIN = 10;
    static final int HEADING = 0xFFFFD866;

    @Nullable private final Screen parent;
    /** How big to draw, as a part of the GUI scale. */
    private final double size = LabsConfig.condensed ? 0.5 : 0.75;
    /** The window width the panel was filled for. */
    private int filledWidth;

    protected ViewerScreen(Component title, @Nullable Screen parent) {
        super(title);
        this.parent = parent;
    }

    /** Fills the panel, which can be up to {@code room} pixels across. */
    protected abstract void fill(FlowLayout panel, int room);

    private void fill() {
        this.filledWidth = this.width;
        var panel = this.uiRoot.child().child();
        panel.clearChildren();
        this.fill(panel, (int) (this.width / this.ratio()) - 2 * (MARGIN + PADDING));
    }

    private double ratio() {
        return ScaledContainer.ratio(this.size);
    }

    /** Fills the panel again if the window was resized. */
    @Override
    protected void init() {
        if (this.uiRoot != null && this.filledWidth != this.width) this.fill();
        super.init();
    }

    // Containers clip to whole GUI pixels, which would shave the edges off what is drawn smaller than
    // that. Nothing here needs clipping but the scroller, so these don't.

    static FlowLayout column() {
        var column = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        column.allowOverflow(true);
        return column;
    }

    static FlowLayout row() {
        var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.allowOverflow(true);
        row.verticalAlignment(VerticalAlignment.CENTER);
        return row;
    }

    @Override
    protected ScaledContainer<ScrollContainer<FlowLayout>> createRoot() {
        var panel = column();
        panel.padding(Insets.of(PADDING));
        panel.surface(Surface.DARK_PANEL);
        panel.margins(Insets.of(MARGIN));

        var scroller = UIContainers.verticalScroll(Sizing.fill(), Sizing.fill(), panel)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroller.horizontalAlignment(HorizontalAlignment.CENTER);
        scroller.verticalAlignment(VerticalAlignment.CENTER);
        return new ScaledContainer<>(scroller, this::ratio);
    }

    @Override
    protected void build(ScaledContainer<ScrollContainer<FlowLayout>> root) {
        root.surface(Surface.VANILLA_TRANSLUCENT);
        this.fill();
    }

    protected void open(Holder<Enchantment> enchantment) {
        this.minecraft.gui.setScreen(new EnchantmentInfoMenu(enchantment, this));
    }

    @Override
    public void onClose() {
        // The server may have closed the chest meanwhile, say because it was broken.
        boolean gone = this.parent instanceof AbstractContainerScreen<?> container
            && (this.minecraft.player == null || this.minecraft.player.containerMenu != container.getMenu());
        this.minecraft.gui.setScreen(gone ? null : this.parent);
    }
}
