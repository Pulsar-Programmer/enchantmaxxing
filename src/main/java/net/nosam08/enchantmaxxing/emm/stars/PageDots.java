package net.nosam08.enchantmaxxing.emm.stars;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Page;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * A dot per page of the star chart, with a line under the open one. A page with picks is gold, or red
 * while the star under the mouse would put one of them out. A click opens the page.
 */
class PageDots extends UIComponent {

    private static final int STEP = 8, HEIGHT = 12;

    private final StarChart chart;
    private final StarChartComponent sky;

    PageDots(StarChart chart, StarChartComponent sky) {
        super(Sizing.fixed(chart.pages().size() * STEP), Sizing.fixed(HEIGHT));
        this.chart = chart;
        this.sky = sky;
        this.cursorStyle(CursorStyle.HAND);
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.onMouseDown(click, doubled);
        this.sky.turnPage((int) (click.x() - this.x) / STEP - this.sky.page());
        return true;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        for (int i = 0; i < this.chart.pages().size(); i++) {
            int x = this.x + i * STEP + STEP / 2, y = this.y + HEIGHT / 2;
            SkyPainter.dot(context, x, y, color(this.chart.pages().get(i), this.sky.pointed()));
            if (i == this.sky.page()) context.fill(x - 2, y + 4, x + 3, y + 5, StarChartComponent.IDLE);
        }
    }

    private static int color(Page page, @Nullable Star pointed) {
        boolean picks = false;
        for (Star star : page.stars()) {
            if (!star.chosen()) continue;
            if (pointed != null && pointed.rivals().contains(star)) return StarChartComponent.RIVAL;
            picks = true;
        }
        return picks ? StarChartComponent.GOLD : StarChartComponent.DIM;
    }
}
