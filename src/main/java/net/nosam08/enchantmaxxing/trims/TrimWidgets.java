package net.nosam08.enchantmaxxing.trims;

import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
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

    /** A checkbox with a name. */
    static UIComponent toggle(String key, boolean on, Runnable action) {
        var toggle = row();
        toggle.child(new TrimCheck(on ? Status.READY : Status.NEEDED, action));
        toggle.child(link(Component.translatable(key), WHITE, action).margins(Insets.left(4)));
        return toggle;
    }

    /** A symbol to press that changes color under the mouse, like the ones beside an anvil task. */
    static LabelComponent icon(String symbol, int hover, String tooltip, Runnable action) {
        var icon = link(Component.literal(symbol), WHITE, action);
        icon.tooltip(Component.translatable(tooltip));
        icon.mouseEnter().subscribe(() -> icon.color(Color.ofArgb(hover)));
        icon.mouseLeave().subscribe(() -> icon.color(Color.ofArgb(WHITE)));
        return icon;
    }

    static UIComponent materials(String picked, Consumer<String> pick, Pointed pointed, int columns) {
        return grid(TrimCatalog.materials().keySet().stream().map(material -> new TrimCell(TrimCatalog.materialItem(material))
            .picked(material.equals(picked)).onLeft(() -> pick.accept(material)).pointing(pointed, material)).toList(), columns);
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
