package net.nosam08.enchantmaxxing.emm.component_data;

import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.EnchantifyClient;

public class BucketGroupScroller<C extends UIComponent> extends ScrollContainer<C> {

    protected BucketGroupScroller(ScrollDirection direction, Sizing horizontalSizing, Sizing verticalSizing, C child) {
        super(direction, horizontalSizing, verticalSizing, child);
    }

    public static <C extends UIComponent> BucketGroupScroller<C> bucket_group_scroller(C child){

        BucketGroupScroller<C> h_scroller = new BucketGroupScroller<C>(ScrollDirection.HORIZONTAL, Sizing.fixed(0), Sizing.content(), child) ;
        
        return h_scroller;
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        if (!EnchantifyClient.hasShiftDown()) {
            return false;
        }
        return super.onMouseScroll(mouseX, mouseY, amount);
    }

    /** Updates the sizing for the child. */
    public void tick(int width){
        var size = Math.min(child.fullSize().width() + 5, (int)(0.85 * width));
        horizontalSizing(Sizing.fixed(size));
    }

}
