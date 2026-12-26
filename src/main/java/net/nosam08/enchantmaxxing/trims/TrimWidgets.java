package net.nosam08.enchantmaxxing.trims;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** Small pieces the Trim Maxxing screens share. */
final class TrimWidgets {

    static final int WHITE = 0xFFFFFFFF;
    static final int MUTED = 0xFF8A8A8A;
    static final int GREEN = 0xFF55FF55;
    static final int GOLD = 0xFFFFAA00;
    static final int RED = 0xFFFF5555;

    private TrimWidgets() {}

    static LabelComponent label(Component text, int color) {
        return UIComponents.label(text).color(Color.ofArgb(color)).shadow(true);
    }

    static LabelComponent label(String text, int color) {
        return label(Component.literal(text), color);
    }

    static LabelComponent link(Component text, int color, Runnable action) {
        return onClick(label(text, color), action, null);
    }

    /** "☑ Found" or "☐ Found". */
    static LabelComponent toggle(String key, boolean on, Runnable action) {
        return link(Component.literal(on ? "☑ " : "☐ ").append(Component.translatable(key)), on ? GREEN : WHITE, action);
    }

    static FlowLayout row() {
        var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        return row;
    }

    static FlowLayout column() {
        return UIContainers.verticalFlow(Sizing.content(), Sizing.content());
    }

    static FlowLayout grid(List<? extends UIComponent> cells, int columns) {
        var grid = column();
        for (int i = 0; i < cells.size(); i += columns) {
            grid.child(row().children(cells.subList(i, Math.min(i + columns, cells.size()))));
        }
        return grid;
    }

    /** Pushes what follows it in a row to the right edge. */
    static UIComponent spacer() {
        return UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(0));
    }

    static UIComponent progress(int done, int total, int width) {
        var bar = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(5));
        bar.surface((context, c) -> {
            context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF000000);
            context.fill(c.x() + 1, c.y() + 1, c.x() + c.width() - 1, c.y() + c.height() - 1, 0xFF3A3A3A);
            int fill = total == 0 ? 0 : (c.width() - 2) * done / total;
            context.fill(c.x() + 1, c.y() + 1, c.x() + 1 + fill, c.y() + c.height() - 1, GREEN);
        });
        bar.tooltip(Component.literal(done + "/" + total));
        return bar;
    }

    /** Runs {@code left} or {@code right} (which may be null) when the component is clicked. */
    static <C extends UIComponent> C onClick(C component, Runnable left, Runnable right) {
        component.cursorStyle(CursorStyle.HAND);
        component.mouseDown().subscribe((MouseButtonEvent click, boolean doubled) -> {
            var action = click.button() == InputConstants.MOUSE_BUTTON_LEFT ? left
                : click.button() == InputConstants.MOUSE_BUTTON_RIGHT ? right : null;
            if (action == null) return false;
            clickSound();
            action.run();
            return true;
        });
        return component;
    }

    static void clickSound() {
        Minecraft.getInstance().player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
    }
}
