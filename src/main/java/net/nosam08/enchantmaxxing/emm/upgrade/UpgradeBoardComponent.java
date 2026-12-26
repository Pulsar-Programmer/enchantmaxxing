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
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Util;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentTooltips;
import net.nosam08.enchantmaxxing.emm.slots.RivalNames;
import net.nosam08.enchantmaxxing.emm.slots.ShortNames;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Cell;
import net.nosam08.enchantmaxxing.emm.upgrade.BoardLayout.Row;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;
import net.nosam08.enchantmaxxing.info.EnchantmentIcon;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * Draws an {@link UpgradeBoard} as rows of diamonds, one per enchantment. A line between two diamonds
 * means they go together, a gap means one or the other. Clicks go to the {@link Listener}; levels live in the {@link LevelPopup}.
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
    /** Letters that tell enchantments without an icon apart. One on its own has its name beside it instead. */
    private final Map<Option<Holder<Enchantment>>, String> codes = new HashMap<>();
    private BoardLayout layout;

    @Nullable private Cell hit;
    /** The pop-up floating over the rows, or null. What it covers doesn't light up. */
    @Nullable private LevelPopup cover;
    /** Ticks left of the pick burst, by option. */
    private final Map<Option<Holder<Enchantment>>, Float> bursts = new HashMap<>();
    /** When each option was last picked by hand, in milliseconds. */
    private final Map<Option<Holder<Enchantment>>, Long> pickedAt = new HashMap<>();

    UpgradeBoardComponent(UpgradeBoard<Holder<Enchantment>> board, Listener listener) {
        super(Sizing.fill(), Sizing.content());
        this.board = board;
        this.listener = listener;
        for (var tier : board.tiers()) {
            if (tier.options.size() == 1) continue;
            var plain = tier.options.stream().filter(o -> !EnchantmentIcon.exists(o.key)).toList();
            var codes = ShortNames.codes(plain.stream().map(o -> name(o).getString()).toList());
            for (var option : plain) this.codes.put(option, codes.get(name(option).getString()));
        }
        this.layout = BoardLayout.of(board, 0, false);
    }

    /** Width is settled before height, so the rows can wrap to the real width here. */
    @Override
    protected int determineVerticalContentSize() {
        this.layout = BoardLayout.of(this.board, this.width, EnchantifyClient.CONFIG.do_afterfuse);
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
        this.pickedAt.put(option, Util.getMillis());
    }

    void cover(@Nullable LevelPopup popup) {
        this.cover = popup;
    }

    /** Whether this pick would be lost to the enchantment under the mouse, or the one whose levels are open. */
    boolean losing(Option<Holder<Enchantment>> option) {
        var rival = this.cover != null ? this.cover.option : this.hit != null ? this.option(this.hit) : null;
        return rival != null && this.board.drops(rival, option);
    }

    /** Whether a point on the screen is on this option's diamond. */
    boolean is_over(Option<Holder<Enchantment>> option, double mx, double my) {
        Cell cell = this.isInBoundingBox(mx, my) ? this.layout.at(mx - this.x, my - this.y) : null;
        return cell != null && this.option(cell) == option;
    }

    /** The enchantment under the mouse, or null. */
    @Nullable
    Holder<Enchantment> hovered_enchantment() {
        return this.hit == null ? null : this.option(this.hit).key;
    }

    /** One line about the diamond under the mouse. */
    record Detail(String text, int color) {}

    /**
     * What the diamond under the mouse is, or nothing when the mouse is
     * elsewhere. Shown next to the item instead of as a tooltip, which would cover the row.
     */
    List<Detail> details() {
        if (this.hit == null) return List.of();
        var option = this.option(this.hit);
        int level = option.level();

        var lines = new ArrayList<Detail>();
        lines.add(new Detail(full_name(option, level), option.key.is(EnchantmentTags.CURSE) ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.WHITE));

        Component description = EnchantmentTooltips.description(EnchantifyClient.CONFIG, option.key);
        if (description != null) lines.add(new Detail(description.getString(), UpgradeArt.TEXT_DIM));
        Component maxLevel = EnchantmentTooltips.maxLevel(EnchantifyClient.CONFIG, option.key);
        if (maxLevel != null) lines.add(new Detail(maxLevel.getString(), UpgradeArt.TEXT_DIM));

        var rivals = this.board.rivals(option);
        if (!rivals.isEmpty()) {
            String names = RivalNames.of(rivals, Option::picked, o -> this.board.same_tier(option, o), o -> name(o).getString());
            lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.conflicts", names).getString(), UpgradeArt.CURSE_BRIGHT));
        }
        if (option.finished()) {
            lines.add(new Detail(Component.translatable("gui.enchantify.upgrade.owned").getString(), UpgradeArt.OWNED));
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
        int left = this.x + row.x();
        context.fill(left, top - 2, left + row.width(), top + row.height(), hot ? 0x26E8912D : UpgradeArt.STRIPE);

        if (row.lone() || !this.layout.packed) this.draw_label(context, row, tier, picked);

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
            left = this.x + row.cells().get(0).x() + BoardLayout.DIAMOND_W + (this.layout.packed ? 6 : 9);
            top = this.y + row.cells_y() + (BoardLayout.DIAMOND_H - 7) / 2;
        }
        int room = this.x + row.x() + row.width() - 3 - left;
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
            color = this.layout.packed && this.board.blocked(tier.options.getFirst()) ? UpgradeArt.TEXT_DIM : UpgradeArt.TEXT;
        }
        if (this.layout.packed && font.width(text) > room) {
            // Beside a diamond there is height for two lines.
            var lines = font.split(text, room);
            for (int i = 0; i < Math.min(2, lines.size()); i++) context.text(font, lines.get(i), left, top - 5 + i * 10, color, true);
            return;
        }
        context.text(font, UpgradeArt.fit(text, room), left, top, color, true);
    }

    /** A line joins two diamonds that go together. Nothing between them means one or the other. */
    private void draw_link(GuiGraphicsExtractor context, Cell from, Cell to) {
        if (this.board.conflict(this.option(from), this.option(to))) return;
        int cy = this.y + from.y() + BoardLayout.DIAMOND_H / 2;
        context.fill(this.x + from.x() + BoardLayout.DIAMOND_W - 2, cy - 1, this.x + to.x() + 2, cy + 1, UpgradeArt.LINK);
    }

    private void draw_cell(GuiGraphicsExtractor context, Cell cell) {
        var option = this.option(cell);
        boolean curse = option.key.is(EnchantmentTags.CURSE);
        boolean hot = this.hit != null && this.hit.equals(cell);
        int cx = this.x + cell.x(), cy = this.y + cell.y();

        boolean chosen = option.picked();

        UpgradeArt.Look look;
        if (option.finished()) look = UpgradeArt.Look.OWNED;
        else if (this.losing(option)) look = UpgradeArt.Look.LOSING;
        else if (chosen) look = curse ? UpgradeArt.Look.CURSE_PICKED : UpgradeArt.Look.PICKED;
        else if (hot) look = curse ? UpgradeArt.Look.CURSE_HOVER : UpgradeArt.Look.HOVER;
        else if (this.board.blocked(option)) look = UpgradeArt.Look.BLOCKED;
        else look = curse ? UpgradeArt.Look.CURSE : UpgradeArt.Look.IDLE;
        UpgradeArt.diamond(context, option.key, this.codes.getOrDefault(option, ""), cx, cy, look, this.layout.packed ? 0.4f : 0.6f, Util.getMillis() - this.pickedAt.getOrDefault(option, 0L));

        Float burst = this.bursts.get(option);
        if (chosen && burst != null) {
            float t = 1f - burst / BURST_TICKS;
            UpgradeArt.ring(context, cx, cy, 1 + Math.round(t * 9f), UpgradeArt.alpha(UpgradeArt.GOLD, 0.9f * (1f - t)));
        }
    }
}
