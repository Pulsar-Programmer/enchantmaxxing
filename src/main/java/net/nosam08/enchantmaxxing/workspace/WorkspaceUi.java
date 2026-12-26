package net.nosam08.enchantmaxxing.workspace;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.nosam08.enchantmaxxing.sources.SourceHint;
import net.nosam08.enchantmaxxing.sources.SourceKind;
import net.nosam08.enchantmaxxing.ui.Surface;

/**
 * Colors, small drawing helpers and surfaces shared by the workspace screen's components. Kept in
 * this package because the UI layer's own panel helpers are package-private.
 */
final class WorkspaceUi {

    private WorkspaceUi() {}

    // ---------------------------------------------------------------- palette

    static final int WHITE = 0xFFFFFFFF;
    static final int GRAY = 0xFFAAAAAA;
    static final int DARK_GRAY = 0xFF555555;
    static final int HINT = 0xFF707070;
    static final int GOLD = 0xFFFFC83D;
    static final int SOFT_YELLOW = 0xFFFFFF55;
    static final int GREEN = 0xFF80FF20;
    static final int RED = 0xFFFF6060;
    static final int ORANGE = 0xFFFFB060;
    static final int HEADING = 0xFFE8D7A8;
    static final int WP_BLUE = 0xFF9FC4FF;
    static final int NEUTRAL_BORDER = 0xFF7A7A7A;
    static final int TASK_BORDER = 0xFFE0E0E0;

    /** Replaces a color's alpha. */
    static int alpha(int argb, int alpha) {
        return (alpha & 0xFF) << 24 | (argb & 0xFFFFFF);
    }

    /** The RGB part of a color, for {@code Component.withColor}. */
    static int rgb(int argb) {
        return argb & 0xFFFFFF;
    }

    /** A literal line in one color. */
    static Component line(String text, int argb) {
        return Component.literal(text).withColor(rgb(argb));
    }

    static Font font() {
        return Minecraft.getInstance().font;
    }

    static int width(String text) {
        return font().width(Component.literal(text));
    }

    static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }

    static int playerLevel() {
        var player = Minecraft.getInstance().player;
        return player != null ? player.experienceLevel : 0;
    }

    // ---------------------------------------------------------------- drawing

    /** A vanilla inventory slot: gray well, dark top-left edge, light bottom-right edge. */
    static void slot(GuiGraphicsExtractor context, int x, int y, int w, int h) {
        context.fill(x, y, x + w, y + h, 0xFF8B8B8B);
        context.fill(x, y, x + w - 1, y + 1, 0xFF373737);
        context.fill(x, y + 1, x + 1, y + h - 1, 0xFF373737);
        context.fill(x + 1, y + h - 1, x + w, y + h, 0xFFFFFFFF);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, 0xFFFFFFFF);
    }

    static void outline(GuiGraphicsExtractor context, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y + 1, x + 1, y + h - 1, color);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** A border made of 2-pixel dashes, for things you don't have yet. */
    static void dashed(GuiGraphicsExtractor context, int x, int y, int w, int h, int color) {
        for (int i = 0; i < w; i += 4) {
            int end = Math.min(x + i + 2, x + w);
            context.fill(x + i, y, end, y + 1, color);
            context.fill(x + i, y + h - 1, end, y + h, color);
        }
        for (int i = 0; i < h; i += 4) {
            int end = Math.min(y + i + 2, y + h);
            context.fill(x, y + i, x + 1, end, color);
            context.fill(x + w - 1, y + i, x + w, end, color);
        }
    }

    /** Text drawn at a smaller (or bigger) scale, with its top-left corner at x, y. */
    static void scaledText(GuiGraphicsExtractor context, String text, int x, int y, int color, float scale, boolean shadow) {
        var pose = context.pose();
        pose.pushMatrix();
        pose.translate((float) x, (float) y);
        pose.scale(scale, scale);
        context.text(font(), Component.literal(text), 0, 0, color, shadow);
        pose.popMatrix();
    }

    /** A tiny number badge with a dark backing, top-left corner at x, y. */
    static void badge(GuiGraphicsExtractor context, String text, int x, int y, int color) {
        float scale = 0.75f;
        int w = Math.round(width(text) * scale) + 2;
        int h = 7;
        context.fill(x, y, x + w, y + h, 0xE0101010);
        scaledText(context, text, x + 1, y + 1, color, scale, false);
    }

    // ---------------------------------------------------------------- surfaces

    /** A column's background: a slightly darker well with a thin rim. */
    static final Surface COLUMN = (context, c) -> {
        context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0x40000000);
        outline(context, c.x(), c.y(), c.width(), c.height(), 0xFF1C1C1C);
    };

    /** A step row: a soft band, with a gold left edge when the step goes onto the item. */
    static Surface stepRow(boolean ontoObject, boolean tooExpensive) {
        return (context, c) -> {
            int bg = c.hovered() ? 0x40FFFFFF : 0x28FFFFFF;
            context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), bg);
            if (tooExpensive) outline(context, c.x(), c.y(), c.width(), c.height(), alpha(RED, 0xA0));
            if (ontoObject) context.fill(c.x(), c.y(), c.x() + 2, c.y() + c.height(), GOLD);
        };
    }

    /** A clickable row that lights up under the mouse, with a colored rim when selected. */
    static Surface pickRow(boolean selected) {
        return (context, c) -> {
            int bg = c.hovered() ? 0x40FFFFFF : selected ? 0x30FFC83D : 0x18FFFFFF;
            context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), bg);
            if (selected) outline(context, c.x(), c.y(), c.width(), c.height(), GOLD);
        };
    }

    /** A thin horizontal rule. */
    static final Surface RULE = (context, c) ->
        context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF3A3A3A);

    // ---------------------------------------------------------------- source text

    /** Tooltip lines for one way to get something: the kind in its color, the place, and the tip. */
    static List<Component> hintLines(SourceHint hint) {
        List<Component> lines = new ArrayList<>();
        lines.add(line(hint.kind().glyph + " " + hint.kind().label, hint.kind().color));
        if (!hint.where().isBlank()) lines.add(line(hint.where(), WHITE));
        if (hint.hasNote()) lines.add(line(hint.note(), GRAY));
        return lines;
    }

    /** The color to draw something you still need in: its first source's color, or gray. */
    static int sourceColor(List<SourceHint> hints) {
        return hints.isEmpty() ? SourceKind.UNKNOWN.color : hints.get(0).kind().color;
    }
}
