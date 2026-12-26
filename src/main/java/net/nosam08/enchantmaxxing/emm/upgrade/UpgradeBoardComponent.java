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
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Cell;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Hit;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Row;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** Draws an {@link UpgradeBoard} as rows of linked diamonds and turns clicks into picks. */
class UpgradeBoardComponent extends UIComponent {

    /** Hears about every click that changed the board: the option, and the level it is at now. */
    interface Listener {
        void changed(Option<Holder<Enchantment>> option);
    }

    /** How long the ring that bursts out of a freshly picked diamond lasts. */
    private static final float BURST_TICKS = 7f;

    private final UpgradeBoard<Holder<Enchantment>> board;
    private final Listener listener;
    private BoardLayout layout;

    @Nullable private Hit hit;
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

    // ---------------------------------------------------------------- input

    @Override
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        super.updateHover(mouseX, mouseY, reachable);
        this.hit = this.hovered ? this.layout.at(this.board, mouseX - this.x, mouseY - this.y) : null;
    }

    @Override
    public CursorStyle cursorStyle() {
        return this.hit != null && !this.option(this.hit.cell()).finished() ? CursorStyle.HAND : CursorStyle.NONE;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        Hit target = this.layout.at(this.board, click.x() - this.x, click.y() - this.y);
        if (target == null) return super.onMouseDown(click, doubled);

        var option = this.option(target.cell());
        int before = option.level();
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int level = target.pip() > 0 ? target.pip() : target.cell().level();
            if (level == 0) {
                // The whole diamond: on at the highest level, or off.
                if (option.picked()) this.board.clear(option);
                else this.board.pick(option, option.max);
            } else if (level > option.base) {
                this.board.toggle(option, level);
            } else {
                this.board.clear(option); // A level the item already has: back to where it started.
            }
        } else if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            this.board.lower(option);
        } else {
            return false;
        }
        if (option.level() != before) {
            if (option.level() > before) this.bursts.put(option, BURST_TICKS);
            this.listener.changed(option);
        }
        return true;
    }

    // ---------------------------------------------------------------- details

    /** One line about the diamond under the mouse. */
    record Detail(String text, int color) {}

    /**
     * What the diamond under the mouse is and what a click does, or nothing when the mouse is
     * elsewhere. Shown next to the item instead of as a tooltip, which would cover the row.
     */
    List<Detail> details() {
        if (this.hit == null) return List.of();
        var option = this.option(this.hit.cell());
        int level = this.hit.pip() > 0 ? this.hit.pip() : this.hit.cell().level();
        if (level == 0) level = option.picked() ? option.level() : option.max;

        var lines = new ArrayList<Detail>();
        lines.add(new Detail(EnchantmaxMenu.enchantment_text(option.key, level).getString(),
            option.key.is(EnchantmentTags.CURSE) ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.WHITE));

        // Description mods all use this key, so their text shows up here by itself.
        String description = "enchantment." + option.key.getRegisteredName().replace(':', '.') + ".desc";
        if (Language.getInstance().has(description)) {
            lines.add(new Detail(Component.translatable(description).getString(), UpgradeArt.TEXT_DIM));
        }

        var rivals = this.board.rivals(option);
        if (!rivals.isEmpty()) {
            String names = rivals.stream().map(o -> name(o).getString()).collect(Collectors.joining(", "));
            lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.conflicts", names).getString(), UpgradeArt.CURSE_BRIGHT));
        }
        if (level <= option.base) {
            lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.owned").getString(), UpgradeArt.OWNED));
            return lines;
        }
        boolean on = option.picked() && option.level() == level;
        lines.add(new Detail(Component.translatable(on ? "gui.enchantify.upgrade.remove" : "gui.enchantify.upgrade.pick").getString(), UpgradeArt.ORANGE));
        if (on && option.max > 1) lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.lower").getString(), UpgradeArt.TEXT_DIM));
        return lines;
    }

    static Component name(Option<Holder<Enchantment>> option) {
        return option.key.value().description();
    }

    // ---------------------------------------------------------------- drawing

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

        // The strip behind the row; it warms up while the mouse is on it.
        boolean hot = this.hit != null && this.hit.cell().tier() == row.tier();
        context.fill(this.x + 2, top - 2, this.x + this.width - 7, top + row.height(), hot ? 0x26E8912D : UpgradeArt.STRIPE);

        this.draw_label(context, row, tier, picked);

        // The white tier diamond wears the glyph of what's picked, or a faded one while it's open.
        int badge_x = this.x + BoardLayout.PAD, badge_y = top + BoardLayout.LABEL_H;
        var shown = picked.isEmpty() ? tier.options.get(0) : picked.get(0);
        if (!picked.isEmpty() || shown.finished()) {
            UpgradeArt.diamond(context, badge_x, badge_y, UpgradeArt.WHITE);
            UpgradeArt.glyph(context, shown.key, badge_x, badge_y, UpgradeArt.INK);
        } else {
            UpgradeArt.hollow(context, badge_x, badge_y, UpgradeArt.TEXT_DIM);
            UpgradeArt.glyph(context, shown.key, badge_x, badge_y, UpgradeArt.TEXT_DIM);
        }

        // Bars first, so the diamonds sit on top of their ends.
        Cell previous = null;
        for (Cell cell : row.cells()) {
            if (cell.linked() && previous != null) this.draw_link(context, tier, previous, cell);
            previous = cell;
        }
        for (Cell cell : row.cells()) this.draw_cell(context, tier, cell);
    }

    private void draw_label(GuiGraphicsExtractor context, Row row, Tier<Holder<Enchantment>> tier, List<Option<Holder<Enchantment>>> picked) {
        var font = Minecraft.getInstance().font;
        int left = this.x + BoardLayout.PAD, top = this.y + row.y();
        int room = this.width - BoardLayout.PAD * 2 - 6;
        Component text;
        int color;
        if (!picked.isEmpty()) {
            text = Component.literal(picked.stream()
                .map(o -> EnchantmaxMenu.enchantment_text(o.key, o.level()).getString()).collect(Collectors.joining(" + ")));
            color = UpgradeArt.GOLD;
        } else {
            // Same marks as between the diamonds: "+" goes together, "/" is one or the other.
            var names = new StringBuilder();
            for (int i = 0; i < tier.options.size(); i++) {
                if (i > 0) names.append(this.board.conflict(tier.options.get(i - 1), tier.options.get(i)) ? " / " : " + ");
                names.append(name(tier.options.get(i)).getString());
            }
            text = Component.literal(names.toString());
            color = UpgradeArt.TEXT;
        }
        context.text(font, UpgradeArt.fit(text, room), left, top, color, true);
    }

    /** The bar between two diamonds: filled in along a level track, a "+" between enchantments that go together. */
    private void draw_link(GuiGraphicsExtractor context, Tier<Holder<Enchantment>> tier, Cell from, Cell to) {
        int x1 = this.x + from.x() + BoardLayout.DIAMOND_W - 2, x2 = this.x + to.x() + 2;
        int cy = this.y + from.y() + BoardLayout.DIAMOND_H / 2;
        if (tier.is_track()) {
            var option = tier.options.get(0);
            context.fill(x1, cy - 2, x2, cy + 2, UpgradeArt.LINK);
            if (option.level() >= to.level()) {
                boolean owned = option.base >= to.level();
                context.fill(x1, cy - 1, x2, cy + 1, owned ? UpgradeArt.OWNED : UpgradeArt.GOLD);
            }
        } else if (this.board.conflict(this.option(from), this.option(to))) {
            context.fill(x1, cy - 2, x2, cy + 2, UpgradeArt.LINK);
        } else {
            int cx = (x1 + x2) / 2;
            context.fill(cx - 2, cy, cx + 3, cy + 1, UpgradeArt.GOLD);
            context.fill(cx, cy - 2, cx + 1, cy + 3, UpgradeArt.GOLD);
        }
    }

    private void draw_cell(GuiGraphicsExtractor context, Tier<Holder<Enchantment>> tier, Cell cell) {
        var option = this.option(cell);
        boolean track = tier.is_track();
        boolean curse = option.key.is(EnchantmentTags.CURSE);
        boolean hot = this.hit != null && this.hit.cell().equals(cell);
        int cx = this.x + cell.x(), cy = this.y + cell.y();

        boolean owned = track ? cell.level() <= option.base : option.finished();
        boolean chosen = option.picked() && (!track || is_top_lit(tier, cell, option));
        boolean passed = track && option.picked() && cell.level() <= option.level();

        int color;
        int ink = UpgradeArt.INK;
        if (owned) {
            color = UpgradeArt.OWNED;
        } else if (chosen || passed) {
            color = curse ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.GOLD;
        } else {
            color = curse ? UpgradeArt.CURSE : UpgradeArt.ORANGE;
        }

        if (this.board.blocked(option) && !owned) {
            // Ruled out by another pick: goes dark, but a click still swaps to it.
            int edge = hot ? color : UpgradeArt.mix(color, UpgradeArt.LOCKED, 0.4f);
            UpgradeArt.hollow(context, cx, cy, edge);
            ink = edge;
        } else {
            UpgradeArt.diamond(context, cx, cy, hot && !owned ? UpgradeArt.mix(color, UpgradeArt.WHITE, 0.3f) : color);
        }

        if (track) UpgradeArt.centered(context, UpgradeArt.numeral(cell.level()), cx, cy, ink);
        else UpgradeArt.glyph(context, option.key, cx, cy, ink);

        if (chosen) UpgradeArt.ring(context, cx, cy, 0, UpgradeArt.WHITE);
        else if (hot && !owned) UpgradeArt.ring(context, cx, cy, 0, UpgradeArt.alpha(UpgradeArt.WHITE, 0.45f));

        Float burst = this.bursts.get(option);
        if (chosen && burst != null) {
            float t = 1f - burst / BURST_TICKS;
            UpgradeArt.ring(context, cx, cy, 1 + Math.round(t * 9f), UpgradeArt.alpha(UpgradeArt.GOLD, 0.9f * (1f - t)));
        }

        if (!track && option.max > 1) this.draw_levels(context, cell, option, curse);
    }

    /** Whether this is the last lit diamond of a track: the picked level, or the stop just below it. */
    private static boolean is_top_lit(Tier<Holder<Enchantment>> tier, Cell cell, Option<Holder<Enchantment>> option) {
        if (cell.level() > option.level()) return false;
        for (int stop : UpgradeBoard.track_levels(option.max, BoardLayout.MAX_TRACK)) {
            if (stop > cell.level()) return stop > option.level();
        }
        return true;
    }

    /** The level pips under a choice diamond, or "IV / X" when there are too many levels for pips. */
    private void draw_levels(GuiGraphicsExtractor context, Cell cell, Option<Holder<Enchantment>> option, boolean curse) {
        int py = this.y + BoardLayout.pips_y(cell);
        if (option.max > BoardLayout.MAX_PIPS) {
            var font = Minecraft.getInstance().font;
            Component text = option.level() > 0
                ? Component.empty().append(UpgradeArt.numeral(option.level())).append(" / ").append(UpgradeArt.numeral(option.max))
                : UpgradeArt.numeral(option.max);
            int tx = this.x + cell.x() + (BoardLayout.DIAMOND_W - font.width(text)) / 2;
            context.text(font, text, tx, py - 1, option.picked() ? UpgradeArt.GOLD : UpgradeArt.TEXT_DIM, true);
            return;
        }
        int px = this.x + BoardLayout.pips_x(cell, option.max);
        boolean here = this.hit != null && this.hit.cell().equals(cell);
        for (int level = 1; level <= option.max; level++) {
            boolean lit = level <= option.level();
            boolean aimed = here && this.hit.pip() >= level && level > option.base;
            int color = level <= option.base ? UpgradeArt.OWNED
                : lit ? (curse ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.GOLD)
                : aimed ? UpgradeArt.WHITE : UpgradeArt.TEXT_DIM;
            UpgradeArt.pip(context, px + (level - 1) * BoardLayout.PIP_STEP, py, lit || aimed, color);
        }
    }
}
