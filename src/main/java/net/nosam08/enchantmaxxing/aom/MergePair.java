package net.nosam08.enchantmaxxing.aom;

import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * Two things to combine in the anvil, boxed together. The box color shows the merge step: pairs in
 * the first color hold only plain items, so they can be merged right away, and each box around them
 * uses the next color. Padding keeps a nested box from touching the one around it. The colors are
 * muted unless Labs "Vivid" is on.
 */
public class MergePair extends FlowLayout {

    /** Border and fill colors by step, first merge first. Steps past the end keep the last color. */
    private record Palette(int[] borders, int[] fills) {
        Surface surface(int step) {
            int i = Math.min(step, this.borders.length) - 1;
            return fill(this.fills[i]).and(Surface.outline(this.borders[i]));
        }
    }

    /** Sand, slate, mauve, gray. The fills stay lighter than {@link Surface#GRAY}, which means finished. */
    private static final Palette MUTED = new Palette(
        new int[] {0xFFD9CFA8, 0xFFA9BBC4, 0xFFB3A6B8, 0xFF9C9C9C},
        new int[] {0xFF8C8468, 0xFF66737A, 0xFF6B6070, 0xFF5C5C5C}
    );

    /** Gold, aqua, pink, white. */
    private static final Palette VIVID = new Palette(
        new int[] {0xFFFFD83D, 0xFF4FE3FF, 0xFFFF7AE0, 0xFFFFFFFF},
        new int[] {0xFF66500F, 0xFF174652, 0xFF4F2046, 0xFF454545}
    );

    private final int step;

    public MergePair(UIComponent left, UIComponent right) {
        super(Sizing.content(), Sizing.content(), Algorithm.HORIZONTAL);
        this.step = 1 + Math.max(stepOf(left), stepOf(right));

        this.child(left);
        this.child(right);
        this.surface((LabsConfig.vivid ? VIVID : MUTED).surface(this.step));
        this.padding(Insets.of(2));
        this.margins(Insets.horizontal(1));
        this.verticalAlignment(VerticalAlignment.CENTER);
        this.horizontalAlignment(HorizontalAlignment.CENTER);
    }

    /** 1 for a pair of plain items, otherwise one more than the latest pair inside it. */
    public int step() {
        return this.step;
    }

    private static int stepOf(UIComponent component) {
        return component instanceof MergePair pair ? pair.step : 0;
    }

    private static Surface fill(int color) {
        return (context, component) -> context.fill(
            component.x(), component.y(), component.x() + component.width(), component.y() + component.height(), color
        );
    }
}
