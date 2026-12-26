package net.nosam08.enchantmaxxing.info;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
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

    protected static final int PADDING = 8;
    protected static final int MARGIN = 10;

    @Nullable private final Screen parent;

    protected ViewerScreen(Component title, @Nullable Screen parent) {
        super(title);
        this.parent = parent;
    }

    /** Fills the panel. */
    protected abstract void fill(FlowLayout panel);

    @Override
    protected ScaledContainer<ScrollContainer<FlowLayout>> createRoot() {
        var panel = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        panel.padding(Insets.of(PADDING));
        panel.surface(Surface.DARK_PANEL);
        panel.margins(Insets.of(MARGIN));

        var scroller = UIContainers.verticalScroll(Sizing.fill(), Sizing.fill(), panel)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroller.horizontalAlignment(HorizontalAlignment.CENTER);
        scroller.verticalAlignment(VerticalAlignment.CENTER);
        return new ScaledContainer<>(scroller, ScaledContainer::compactRatio);
    }

    @Override
    protected void build(ScaledContainer<ScrollContainer<FlowLayout>> root) {
        root.surface(Surface.VANILLA_TRANSLUCENT);
        this.fill(root.child().child());
    }

    protected void open(Holder<Enchantment> enchantment) {
        this.minecraft.gui.setScreen(new EnchantmentInfoMenu(enchantment, this));
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }
}
