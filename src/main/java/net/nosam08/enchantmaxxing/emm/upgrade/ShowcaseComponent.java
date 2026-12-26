package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoardComponent.Detail;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** The left side of the screen: the item, large and floating, over a readout of the build so far. */
class ShowcaseComponent extends UIComponent {

    private static final int LINE = 11;
    private static final int PAD = 7;
    private static final int TITLE_H = 30;

    private final ItemStack item;
    private final UpgradeBoard<Holder<Enchantment>> board;
    private final Supplier<List<Detail>> details;
    private final Predicate<Option<Holder<Enchantment>>> losing;

    private float time = 0f;
    /** Ticks left of the flash that answers a new pick. */
    private float flash = 0f;
    private static final float FLASH_TICKS = 9f;

    /**
     * @param details what to say about the diamond under the mouse, asked every frame
     * @param losing whether a pick would be lost to the diamond under the mouse
     */
    ShowcaseComponent(ItemStack item, UpgradeBoard<Holder<Enchantment>> board, Supplier<List<Detail>> details,
                      Predicate<Option<Holder<Enchantment>>> losing) {
        super(Sizing.fill(), Sizing.fill());
        this.item = item;
        this.board = board;
        this.details = details;
        this.losing = losing;
    }

    void flash() {
        this.flash = FLASH_TICKS;
    }

    /** Everything on the item once this build is done: what it has, and what's picked. */
    private List<Option<Holder<Enchantment>>> build() {
        return this.board.all().stream().filter(o -> o.level() > 0).toList();
    }

    private int readout_height(int lines) {
        return lines * LINE + PAD * 2 - 2;
    }

    /** The space between the title and the readout. */
    private int stage_bottom() {
        int lines = Math.max(1, Math.min(this.max_lines(), this.build().size()));
        return this.y + this.height - this.readout_height(lines) - 4;
    }

    /** At most this many readout lines, so the item always keeps some room. */
    private int max_lines() {
        return Math.max(2, (int) ((this.height - TITLE_H) * 0.5f - PAD * 2) / LINE);
    }

    @Override
    @Nullable
    public List<Component> tooltip() {
        return Screen.getTooltipFromItem(Minecraft.getInstance(), this.item);
    }

    /** Only the item itself has a tooltip, not the whole panel. */
    @Override
    @Nullable
    public UIComponent childAt(double mouseX, double mouseY) {
        double dx = mouseX - (this.x + this.width / 2.0);
        double dy = mouseY - (this.y + TITLE_H + this.stage_bottom()) / 2.0;
        return Math.abs(dx) < 32 && Math.abs(dy) < 32 ? super.childAt(mouseX, mouseY) : null;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.time += delta;
        this.flash = Math.max(0f, this.flash - delta);

        UpgradeArt.panel(context, this.x, this.y, this.width, this.height);
        this.draw_title(context);
        this.draw_stage(context);
        this.draw_readout(context);
        this.draw_details(context);
    }

    /** A note over the foot of the stage about the diamond under the mouse. */
    private void draw_details(GuiGraphicsExtractor context) {
        var font = Minecraft.getInstance().font;
        int width = this.width - PAD * 2 - 6;
        record Line(FormattedCharSequence text, int color) {}
        var lines = new ArrayList<Line>();
        for (Detail detail : this.details.get()) {
            for (var line : font.split(Component.literal(detail.text()), width)) lines.add(new Line(line, detail.color()));
        }
        if (lines.isEmpty()) return;

        int height = lines.size() * LINE + 7;
        int bottom = this.stage_bottom() - 3, top = Math.max(this.y + 3, bottom - height);
        // In a small window a long note covers the readout rather than running into its text.
        bottom = Math.max(bottom, top + height);
        int readout = this.stage_bottom() + PAD - 2;
        if (bottom > readout) {
            // Never through the middle of a line.
            int covered = (bottom - readout + LINE - 1) / LINE;
            bottom = Math.min(readout + covered * LINE, this.y + this.height - 4);
        }
        context.fill(this.x + 4, top, this.x + this.width - 4, bottom, 0xF0120E08);
        context.fill(this.x + 4, top, this.x + this.width - 4, top + 1, UpgradeArt.GOLD);
        int y = top + 5;
        for (Line line : lines) {
            context.text(font, line.text(), this.x + PAD + 4, y, line.color(), true);
            y += LINE;
        }
    }

    private void draw_title(GuiGraphicsExtractor context) {
        var font = Minecraft.getInstance().font;
        Component name = UpgradeArt.fit(this.item.getHoverName(), this.width - PAD * 2);
        context.text(font, name, this.x + (this.width - font.width(name)) / 2, this.y + 8, UpgradeArt.ORANGE, true);
        int picked = this.board.picked().size();
        if (picked == 0) return;
        Component line = UpgradeArt.fit(Component.translatable("gui.enchantify.upgrade.picked", picked), this.width - PAD * 2);
        context.text(font, line, this.x + (this.width - font.width(line)) / 2, this.y + 19, UpgradeArt.TEXT, true);
    }

    private void draw_stage(GuiGraphicsExtractor context) {
        int top = this.y + TITLE_H, bottom = this.stage_bottom();
        int room = Math.min(bottom - top, this.width);
        if (room < 16) return;
        int cx = this.x + this.width / 2, cy = (top + bottom) / 2;

        context.enableScissor(this.x, top, this.x + this.width, bottom);
        int reach = Math.max(24, room * 2 / 3);
        for (int i = 0; i < 4; i++) {
            float t = ((this.time / 160f) + i / 4f) % 1f;
            float fade = Math.min(1f, t * 5f) * (1f - t);
            UpgradeArt.outline(context, cx, cy, 10 + Math.round(reach * t), UpgradeArt.alpha(UpgradeArt.ORANGE, 0.4f * fade));
        }
        if (this.flash > 0f) {
            float t = 1f - this.flash / FLASH_TICKS;
            UpgradeArt.outline(context, cx, cy, 14 + Math.round(reach * 0.7f * t), UpgradeArt.alpha(UpgradeArt.GOLD, 1f - t));
        }

        int scale = Math.max(1, Math.min(12, room / 2 / 16));
        float bob = (float) Math.sin(this.time / 16f) * 2f;
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(cx - 8f * scale, cy - 8f * scale + bob);
        matrices.scale(scale, scale);
        context.item(this.item, 0, 0);
        matrices.popMatrix();
        context.disableScissor();
    }

    private void draw_readout(GuiGraphicsExtractor context) {
        var font = Minecraft.getInstance().font;
        var build = this.build();
        int max = this.max_lines();
        // Picks about to be lost must not hide behind the "+3" of a long build.
        if (build.size() > max) build = build.stream().sorted(Comparator.comparing(o -> !this.losing.test(o))).toList();
        int lines = Math.max(1, Math.min(max, build.size()));
        int box_h = this.readout_height(lines);
        int left = this.x + PAD, right = this.x + this.width - PAD;
        int top = this.y + this.height - box_h - 4;
        context.fill(this.x + 4, top, this.x + this.width - 4, top + box_h, UpgradeArt.PANEL_DARK);
        context.fill(this.x + 4, top, this.x + 6, top + box_h, UpgradeArt.ORANGE_DEEP);

        int y = top + PAD - 1;
        if (build.isEmpty()) {
            context.text(font, Component.literal("-"), left + 4, y, UpgradeArt.TEXT_DIM, true);
            return;
        }
        for (int i = 0; i < lines; i++, y += LINE) {
            if (i == max - 1 && build.size() > max) {
                context.text(font, Component.literal("+" + (build.size() - i)), left + 4, y, UpgradeArt.TEXT_DIM, true);
                return;
            }
            var option = build.get(i);
            Component value = option.max > 1 ? UpgradeArt.numeral(option.level()) : Component.literal("+");
            boolean picked = option.picked();
            boolean losing = this.losing.test(option);
            int color = !picked ? UpgradeArt.OWNED : losing || option.key.is(EnchantmentTags.CURSE) ? UpgradeArt.CURSE_BRIGHT : UpgradeArt.GOLD;
            int value_x = right - 3 - font.width(value);
            context.text(font, value, value_x, y, color, true);
            int name_room = value_x - left - 10;
            if (picked && option.base > 0) {
                Component from = Component.empty().append(UpgradeArt.numeral(option.base)).append(" > ");
                int from_x = value_x - font.width(from);
                context.text(font, from, from_x, y, UpgradeArt.TEXT_DIM, true);
                name_room = from_x - left - 10;
            }
            context.text(font, UpgradeArt.fit(UpgradeBoardComponent.name(option), name_room), left + 4, y, losing ? UpgradeArt.CURSE_BRIGHT : picked ? UpgradeArt.TEXT : UpgradeArt.TEXT_DIM, true);
        }
    }
}
