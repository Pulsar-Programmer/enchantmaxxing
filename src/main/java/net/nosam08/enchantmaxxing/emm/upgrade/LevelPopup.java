package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoardComponent.Detail;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Positioning;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * The levels of one enchantment, popped up under its diamond as a grid of square chips, with a red
 * chip to take the enchantment off again. It floats over the rows and follows its diamond.
 */
class LevelPopup extends UIComponent {

    /** Where the diamond is right now, and the space the pop-up has to stay inside. */
    interface Anchor {
        int center_x();
        int top();
        int bottom();
        int screen_width();
        int screen_height();
    }

    /** The chip that unpicks. */
    private static final int REMOVE = -1;

    private static final int CHIP = 20, STEP = 23, PAD = 6, TITLE_H = 12, PER_LINE = 5, ARROW = 5;
    /** Most chips for levels; higher maximums show evenly spaced levels and the wheel reaches the rest. */
    private static final int MAX_CHIPS = 10;

    final Option<Holder<Enchantment>> option;
    private final Anchor anchor;
    private final List<Integer> levels;
    /** Told the level that was clicked, or the option's base level to take it off. */
    private final Consumer<Integer> choose;
    private final Consumer<Integer> preview;

    private int hot = 0;

    /**
     * @param choose  gets the clicked level, or the level already on the item for "take it off"
     * @param preview gets the level the mouse wheel stepped to, which leaves the pop-up open
     */
    LevelPopup(Option<Holder<Enchantment>> option, Anchor anchor, Consumer<Integer> choose, Consumer<Integer> preview) {
        super(Sizing.content(), Sizing.content());
        this.option = option;
        this.anchor = anchor;
        this.choose = choose;
        this.preview = preview;
        this.levels = UpgradeBoard.level_stops(option.max, MAX_CHIPS);
        this.positioning = Positioning.absolute(0, 0);
    }

    private int columns() {
        return Math.min(PER_LINE, this.levels.size()) + 1;
    }

    @Override
    protected int determineHorizontalContentSize() {
        int title = Minecraft.getInstance().font.width(this.title());
        return PAD * 2 + Math.max(title, this.columns() * STEP - (STEP - CHIP));
    }

    @Override
    protected int determineVerticalContentSize() {
        int lines = (this.levels.size() + PER_LINE - 1) / PER_LINE;
        return PAD * 2 + TITLE_H + lines * STEP - (STEP - CHIP);
    }

    private Component title() {
        return UpgradeBoardComponent.name(this.option);
    }

    /** Below the diamond, or above it when the screen ends first. */
    private boolean below() {
        return this.anchor.bottom() + ARROW + this.height <= this.anchor.screen_height() - 2;
    }

    private void follow() {
        int px = Math.max(2, Math.min(this.anchor.screen_width() - this.width - 2, this.anchor.center_x() - this.width / 2));
        this.moveTo(px, this.below() ? this.anchor.bottom() + ARROW : this.anchor.top() - ARROW - this.height);
    }

    private int chip_x(int index) {
        return this.x + PAD + index % PER_LINE * STEP;
    }

    private int chip_y(int index) {
        return this.y + PAD + TITLE_H + index / PER_LINE * STEP;
    }

    private int remove_x() {
        return this.x + PAD + (this.columns() - 1) * STEP;
    }

    private static boolean on_chip(double mx, double my, int x, int y) {
        return mx >= x && mx < x + CHIP && my >= y && my < y + CHIP;
    }

    /** The level under a point, {@link #REMOVE}, or 0. Levels already on the item don't answer. */
    private int chip_at(double mx, double my) {
        if (this.option.picked() && on_chip(mx, my, this.remove_x(), this.chip_y(0))) return REMOVE;
        for (int i = 0; i < this.levels.size(); i++) {
            if (this.levels.get(i) > this.option.base && on_chip(mx, my, this.chip_x(i), this.chip_y(i))) return this.levels.get(i);
        }
        return 0;
    }

    @Override
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        this.follow();
        super.updateHover(mouseX, mouseY, reachable);
        this.hot = this.hovered ? this.chip_at(mouseX, mouseY) : 0;
    }

    @Override
    public CursorStyle cursorStyle() {
        return this.hot != 0 ? CursorStyle.HAND : CursorStyle.NONE;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        int chip = this.chip_at(click.x(), click.y());
        if (chip != 0 && click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.choose.accept(chip == REMOVE ? this.option.base : chip);
        }
        return true;
    }

    /** One level per notch, never past the ends. */
    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        int level = Math.max(this.option.base + 1, Math.min(this.option.max, this.option.level() + (int) Math.signum(amount)));
        if (amount != 0 && level != this.option.level()) this.preview.accept(level);
        return true;
    }

    /** What the chip under the mouse does, or null when the mouse is elsewhere. */
    @Nullable
    List<Detail> details() {
        if (!this.hovered) return null;
        if (this.hot == 0) return List.of(new Detail(this.title().getString(), UpgradeArt.WHITE));
        int level = this.hot == REMOVE ? this.option.level() : this.hot;
        return List.of(
            new Detail(UpgradeBoardComponent.full_name(this.option, level), UpgradeArt.WHITE),
            new Detail(Component.translatable(this.hot == REMOVE ? "gui.enchantify.upgrade.remove" : "gui.enchantify.upgrade.pick").getString(), UpgradeArt.ORANGE));
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.follow();
        int right = this.x + this.width, bottom = this.y + this.height;
        context.fill(this.x + 2, this.y + 2, right + 2, bottom + 2, 0x70000000);
        context.fill(this.x, this.y, right, bottom, UpgradeArt.GOLD);
        context.fill(this.x + 1, this.y + 1, right - 1, bottom - 1, UpgradeArt.LOCKED);
        this.draw_arrow(context);

        var font = Minecraft.getInstance().font;
        context.text(font, this.title(), this.x + PAD, this.y + PAD, UpgradeArt.TEXT, true);

        for (int i = 0; i < this.levels.size(); i++) this.draw_chip(context, i);
        if (this.option.picked()) {
            boolean aimed = this.hot == REMOVE;
            int cx = this.remove_x(), cy = this.chip_y(0);
            context.fill(cx, cy, cx + CHIP, cy + CHIP, aimed ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.CURSE);
            context.fill(cx + 1, cy + 1, cx + CHIP - 1, cy + CHIP - 1, aimed ? UpgradeArt.CURSE : UpgradeArt.LOCKED);
            this.draw_mark(context, Component.literal("✕"), cx, cy, aimed ? UpgradeArt.WHITE : UpgradeArt.CURSE_BRIGHT);
        }
    }

    private void draw_chip(GuiGraphicsExtractor context, int index) {
        int level = this.levels.get(index), cx = this.chip_x(index), cy = this.chip_y(index);
        boolean owned = level <= this.option.base;
        boolean lit = level <= this.option.level();
        boolean chosen = this.option.picked() && level == this.option.level();
        boolean aimed = this.hot == level;

        if (chosen) context.fill(cx - 1, cy - 1, cx + CHIP + 1, cy + CHIP + 1, UpgradeArt.WHITE);
        int color = owned ? UpgradeArt.OWNED : lit ? UpgradeArt.GOLD : UpgradeArt.ORANGE;
        if (aimed) color = UpgradeArt.mix(color, UpgradeArt.WHITE, 0.5f);
        context.fill(cx, cy, cx + CHIP, cy + CHIP, color);
        context.fill(cx, cy + CHIP - 2, cx + CHIP, cy + CHIP, 0x40000000);
        this.draw_mark(context, UpgradeArt.numeral(level), cx, cy, UpgradeArt.INK);
    }

    private void draw_mark(GuiGraphicsExtractor context, Component mark, int cx, int cy, int color) {
        var font = Minecraft.getInstance().font;
        context.text(font, mark, cx + (CHIP - font.width(mark) + 1) / 2, cy + 6, color, false);
    }

    /** A small stepped arrow joining the pop-up to its diamond. */
    private void draw_arrow(GuiGraphicsExtractor context) {
        int ax = Math.max(this.x + ARROW + 2, Math.min(this.x + this.width - ARROW - 2, this.anchor.center_x()));
        for (int i = 0; i < ARROW; i++) {
            int row = this.below() ? this.y - i : this.y + this.height - 1 + i;
            context.fill(ax - ARROW + i, row, ax + ARROW - i, row + 1, UpgradeArt.GOLD);
            if (i < ARROW - 1) context.fill(ax - ARROW + i + 1, row, ax + ARROW - i - 1, row + 1, UpgradeArt.LOCKED);
        }
    }
}
