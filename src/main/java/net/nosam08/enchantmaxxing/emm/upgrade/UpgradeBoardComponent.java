package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Cell;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Row;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * Draws an {@link UpgradeBoard} as rows of diamonds, one per enchantment. A bar between two diamonds
 * means one or the other. Clicks go to the {@link Listener}; levels live in the {@link LevelPopup}.
 */
class UpgradeBoardComponent extends UIComponent {

    /** Hears about every click on a diamond that can still be upgraded. */
    interface Listener {
        void clicked(Option<Holder<Enchantment>> option, Cell cell, boolean right);
    }

    /** How long the ring that bursts out of a freshly picked diamond lasts. */
    private static final float BURST_TICKS = 7f;

    private final UpgradeBoard<Holder<Enchantment>> board;
    private final Listener listener;
    private BoardLayout layout;

    @Nullable private Cell hit;
    /** The pop-up floating over the rows, or null. What it covers doesn't light up. */
    @Nullable private UIComponent cover;
    /** Ticks left of the pick burst, by option. */
    private final Map<Option<Holder<Enchantment>>, Float> bursts = new HashMap<>();

    UpgradeBoardComponent(UpgradeBoard<Holder<Enchantment>> board, Listener listener) {
        super(Sizing.fill(), Sizing.content());
        this.board = board;
        this.listener = listener;
        this.layout = BoardLayout.of(board, 0);
    }

    /** Width is settled before height, so the rows can wrap to the real width here. */
    @Override
    protected int determineVerticalContentSize() {
        this.layout = BoardLayout.of(this.board, this.width);
        return this.layout.height;
    }

    private Option<Holder<Enchantment>> option(Cell cell) {
        return this.board.tiers().get(cell.tier()).options.get(cell.option());
    }

    @Override
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        super.updateHover(mouseX, mouseY, reachable);
        boolean covered = this.cover != null && this.cover.isInBoundingBox(mouseX, mouseY);
        this.hit = this.hovered && !covered ? this.layout.at(mouseX - this.x, mouseY - this.y) : null;
    }

    @Override
    public CursorStyle cursorStyle() {
        return this.hit != null && !this.option(this.hit).finished() ? CursorStyle.HAND : CursorStyle.NONE;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        Cell target = this.layout.at(click.x() - this.x, click.y() - this.y);
        boolean right = click.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (target == null || !right && click.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.onMouseDown(click, doubled);
        var option = this.option(target);
        if (!option.finished()) this.listener.clicked(option, target, right);
        return true;
    }

    /** Starts the ring that bursts out of a freshly picked diamond. */
    void burst(Option<Holder<Enchantment>> option) {
        this.bursts.put(option, BURST_TICKS);
    }

    void cover(@Nullable UIComponent popup) {
        this.cover = popup;
    }

    /** Whether a point on the screen is on this option's diamond. */
    boolean is_over(Option<Holder<Enchantment>> option, double mx, double my) {
        Cell cell = this.isInBoundingBox(mx, my) ? this.layout.at(mx - this.x, my - this.y) : null;
        return cell != null && this.option(cell) == option;
    }

    /** One line about the diamond under the mouse. */
    record Detail(String text, int color) {}

    /**
     * What the diamond under the mouse is and what a click does, or nothing when the mouse is
     * elsewhere. Shown next to the item instead of as a tooltip, which would cover the row.
     */
    List<Detail> details() {
        if (this.hit == null) return List.of();
        var option = this.option(this.hit);
        int level = option.level();

        var lines = new ArrayList<Detail>();
        lines.add(new Detail(full_name(option, level), option.key.is(EnchantmentTags.CURSE) ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.WHITE));

        String description = "enchantment." + option.key.getRegisteredName().replace(':', '.') + ".desc";
        if (Language.getInstance().has(description)) {
            lines.add(new Detail(Component.translatable(description).getString(), UpgradeArt.TEXT_DIM));
        }

        var rivals = this.board.rivals(option);
        if (!rivals.isEmpty()) {
            String names = rivals.stream().map(o -> name(o).getString()).collect(Collectors.joining(", "));
            lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.conflicts", names).getString(), UpgradeArt.CURSE_BRIGHT));
        }
        if (option.finished()) {
            lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.owned").getString(), UpgradeArt.OWNED));
            return lines;
        }
        String click = option.max > 1 ? "gui.enchantify.upgrade.levels" : option.picked() ? "gui.enchantify.upgrade.remove" : "gui.enchantify.upgrade.pick";
        lines.add(new Detail(Component.translatable(click).getString(), UpgradeArt.ORANGE));
        if (option.max > 1 && option.picked()) {
            lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.drop").getString(), UpgradeArt.TEXT_DIM));
        }
        return lines;
    }

    /** "Sharpness V", or just the name at level 0 and for enchantments with a single level. */
    static String full_name(Option<Holder<Enchantment>> option, int level) {
        String name = name(option).getString();
        return level > 0 && option.max > 1 ? name + " " + UpgradeArt.numeral(level).getString() : name;
    }

    static Component name(Option<Holder<Enchantment>> option) {
        return option.key.value().description();
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.bursts.replaceAll((option, ticks) -> ticks - delta);
        this.bursts.values().removeIf(ticks -> ticks <= 0);

        for (Row row : this.layout.rows) this.draw_row(context, row);
    }

    private void draw_row(GuiGraphicsExtractor context, Row row) {
        Tier<Holder<Enchantment>> tier = this.board.tiers().get(row.tier());
        var picked = tier.picked();
        int top = this.y + row.y();

        boolean hot = this.hit != null && this.hit.tier() == row.tier();
        context.fill(this.x + 2, top - 2, this.x + this.width - 7, top + row.height(), hot ? 0x26E8912D : UpgradeArt.STRIPE);

        this.draw_label(context, row, tier, picked);

        int badge_x = this.x + BoardLayout.PAD, badge_y = this.y + row.cells_y();
        var shown = picked.isEmpty() ? tier.options.get(0) : picked.get(0);
        if (!picked.isEmpty() || shown.finished()) {
            UpgradeArt.diamond(context, badge_x, badge_y, UpgradeArt.WHITE);
            UpgradeArt.glyph(context, shown.key, badge_x, badge_y, UpgradeArt.INK);
        } else {
            UpgradeArt.hollow(context, badge_x, badge_y, UpgradeArt.TEXT_DIM);
            UpgradeArt.glyph(context, shown.key, badge_x, badge_y, UpgradeArt.TEXT_DIM);
        }

        Cell previous = null;
        for (Cell cell : row.cells()) {
            if (cell.linked() && previous != null) this.draw_link(context, previous, cell);
            previous = cell;
        }
        for (Cell cell : row.cells()) this.draw_cell(context, cell);
    }

    private void draw_label(GuiGraphicsExtractor context, Row row, Tier<Holder<Enchantment>> tier, List<Option<Holder<Enchantment>>> picked) {
        var font = Minecraft.getInstance().font;
        int left = this.x + BoardLayout.PAD, top = this.y + row.y();
        if (row.lone()) {
            left = this.x + row.cells().get(0).x() + BoardLayout.DIAMOND_W + 9;
            top = this.y + row.cells_y() + (BoardLayout.DIAMOND_H - 7) / 2;
        }
        int room = this.x + this.width - BoardLayout.RIGHT_PAD - left;
        Component text;
        int color;
        if (!picked.isEmpty()) {
            text = Component.literal(picked.stream()
                .map(o -> full_name(o, o.level())).collect(Collectors.joining(" + ")));
            color = UpgradeArt.GOLD;
        } else {
            var names = new StringBuilder();
            for (int i = 0; i < tier.options.size(); i++) {
                if (i > 0) names.append(this.board.conflict(tier.options.get(i - 1), tier.options.get(i)) ? " / " : " + ");
                names.append(full_name(tier.options.get(i), tier.options.get(i).base));
            }
            text = Component.literal(names.toString());
            color = UpgradeArt.TEXT;
        }
        context.text(font, UpgradeArt.fit(text, room), left, top, color, true);
    }

    /** Between two diamonds: a bar when they exclude each other, a "+" when they go together. */
    private void draw_link(GuiGraphicsExtractor context, Cell from, Cell to) {
        int x1 = this.x + from.x() + BoardLayout.DIAMOND_W - 2, x2 = this.x + to.x() + 2;
        int cy = this.y + from.y() + BoardLayout.DIAMOND_H / 2;
        if (this.board.conflict(this.option(from), this.option(to))) {
            context.fill(x1, cy - 2, x2, cy + 2, UpgradeArt.LINK);
        } else {
            int cx = (x1 + x2) / 2;
            context.fill(cx - 2, cy, cx + 3, cy + 1, UpgradeArt.GOLD);
            context.fill(cx, cy - 2, cx + 1, cy + 3, UpgradeArt.GOLD);
        }
    }

    private void draw_cell(GuiGraphicsExtractor context, Cell cell) {
        var option = this.option(cell);
        boolean curse = option.key.is(EnchantmentTags.CURSE);
        boolean hot = this.hit != null && this.hit.equals(cell);
        int cx = this.x + cell.x(), cy = this.y + cell.y();

        boolean owned = option.finished();
        boolean chosen = option.picked();

        int color;
        int ink = UpgradeArt.INK;
        if (owned) {
            color = UpgradeArt.OWNED;
        } else if (chosen) {
            color = curse ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.GOLD;
        } else {
            color = curse ? UpgradeArt.CURSE : UpgradeArt.ORANGE;
        }

        if (this.board.blocked(option) && !owned) {
            int edge = hot ? color : UpgradeArt.mix(color, UpgradeArt.LOCKED, 0.4f);
            UpgradeArt.hollow(context, cx, cy, edge);
            ink = edge;
        } else {
            UpgradeArt.diamond(context, cx, cy, hot && !owned ? UpgradeArt.mix(color, UpgradeArt.WHITE, 0.3f) : color);
        }

        UpgradeArt.glyph(context, option.key, cx, cy, ink);

        if (chosen) UpgradeArt.ring(context, cx, cy, 0, UpgradeArt.WHITE);
        else if (hot && !owned) UpgradeArt.ring(context, cx, cy, 0, UpgradeArt.alpha(UpgradeArt.WHITE, 0.45f));

        Float burst = this.bursts.get(option);
        if (chosen && burst != null) {
            float t = 1f - burst / BURST_TICKS;
            UpgradeArt.ring(context, cx, cy, 1 + Math.round(t * 9f), UpgradeArt.alpha(UpgradeArt.GOLD, 0.9f * (1f - t)));
        }
    }
}
