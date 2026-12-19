package net.nosam08.enchantmaxxing.menus.quick;

import java.util.List;

import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIContainers;

/** Lays buttons out in rows of equal-width buttons, so a menu reads as a tidy grid. */
public final class MenuGrid {
    private MenuGrid() {}

    /** Widest a grid button gets, so one long label can't stretch the whole menu off screen. */
    public static final int MAX_BUTTON_WIDTH = 160;

    public static FlowLayout of(List<MenuButtonComponent> buttons, int columns) {
        int width = 20;
        for (MenuButtonComponent button : buttons) {
            width = Math.max(width, Math.min(MAX_BUTTON_WIDTH, button.naturalWidth()));
        }

        FlowLayout rows = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        FlowLayout row = null;
        int inRow = 0;
        for (MenuButtonComponent button : buttons) {
            if (row == null || inRow == columns) {
                row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
                row.horizontalAlignment(HorizontalAlignment.CENTER);
                rows.child(row);
                inRow = 0;
            }
            // Icon-only buttons stay square; the rest share one width.
            if (button.naturalWidth() > 20) button.horizontalSizing(Sizing.fixed(width));
            button.margins(Insets.of(1));
            row.child(button);
            inRow++;
        }
        rows.horizontalAlignment(HorizontalAlignment.CENTER);
        return rows;
    }

    /** Lays a single row out, for bars. */
    public static FlowLayout row(List<? extends UIComponent> components) {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        for (UIComponent component : components) {
            component.margins(Insets.horizontal(1));
            row.child(component);
        }
        return row;
    }
}
