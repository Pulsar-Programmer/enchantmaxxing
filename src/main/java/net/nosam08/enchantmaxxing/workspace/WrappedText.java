package net.nosam08.enchantmaxxing.workspace;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** Plain text that wraps to the width its parent gives it. */
final class WrappedText extends UIComponent {

    private static final int LINE_GAP = 1;

    private final String text;
    private final int color;
    private List<String> lines = List.of();

    WrappedText(String text, int color) {
        super(Sizing.fill(), Sizing.content());
        this.text = text == null ? "" : text;
        this.color = color;
    }

    @Override
    protected int determineHorizontalContentSize() {
        return WorkspaceUi.width(this.text);
    }

    /** Runs after the width is known, so the wrap uses the final width. */
    @Override
    protected int determineVerticalContentSize() {
        this.lines = wrap(this.text, Math.max(20, this.width));
        int lineHeight = WorkspaceUi.font().lineHeight;
        return this.lines.size() * (lineHeight + LINE_GAP);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int lineHeight = WorkspaceUi.font().lineHeight + LINE_GAP;
        for (int i = 0; i < this.lines.size(); i++) {
            context.text(WorkspaceUi.font(), Component.literal(this.lines.get(i)), this.x, this.y + i * lineHeight, this.color, true);
        }
    }

    /** Greedy word wrap; a word wider than the line is broken by characters. */
    static List<String> wrap(String text, int max) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (WorkspaceUi.width(candidate) <= max) {
                line.setLength(0);
                line.append(candidate);
                continue;
            }
            if (!line.isEmpty()) {
                out.add(line.toString());
                line.setLength(0);
            }
            // The word alone may still be too wide.
            String rest = word;
            while (WorkspaceUi.width(rest) > max && rest.length() > 1) {
                int cut = rest.length() - 1;
                while (cut > 1 && WorkspaceUi.width(rest.substring(0, cut)) > max) cut--;
                out.add(rest.substring(0, cut));
                rest = rest.substring(cut);
            }
            line.append(rest);
        }
        if (!line.isEmpty() || out.isEmpty()) out.add(line.toString());
        return out;
    }
}
