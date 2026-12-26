package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * The strip of small square slots along the top: None, Default, one per saved profile, then the
 * buttons to add, save and delete. The same profiles as the classic menu, one click each.
 */
class LoadoutBar extends UIComponent {

    /** One square. {@code active} fills it in orange. */
    record Slot(Component mark, Component tooltip, int color, boolean active, Runnable press) {}

    private static final int SIZE = 17, STEP = 20;

    private List<Slot> slots = List.of();
    /** First slot shown when there are more than fit; the mouse wheel moves it. */
    private int first = 0;
    private int hot = -1;

    LoadoutBar() {
        super(Sizing.fill(), Sizing.fixed(SIZE + 2));
    }

    void slots(List<Slot> slots) {
        this.slots = new ArrayList<>(slots);
    }

    private int shown() {
        return Math.max(1, Math.min(this.slots.size(), this.width / STEP));
    }

    private int first() {
        this.first = Math.max(0, Math.min(this.slots.size() - this.shown(), this.first));
        return this.first;
    }

    private int left() {
        return this.x + (this.width - this.shown() * STEP + STEP - SIZE) / 2;
    }

    private int slot_at(double mx, double my) {
        if (this.slots.isEmpty() || !this.isInBoundingBox(mx, my)) return -1;
        double dx = mx - this.left();
        int column = (int) Math.floor(dx / STEP);
        return column >= 0 && column < this.shown() && dx - column * STEP < SIZE ? this.first() + column : -1;
    }

    @Override
    public void updateHover(double mouseX, double mouseY, boolean reachable) {
        super.updateHover(mouseX, mouseY, reachable);
        this.hot = reachable ? this.slot_at(mouseX, mouseY) : -1;
    }

    @Override
    public CursorStyle cursorStyle() {
        return this.hot >= 0 ? CursorStyle.HAND : CursorStyle.NONE;
    }

    @Override
    @Nullable
    public List<Component> tooltip() {
        return this.hot >= 0 && this.hot < this.slots.size() ? List.of(this.slots.get(this.hot).tooltip()) : null;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        int slot = this.slot_at(click.x(), click.y());
        if (slot < 0 || click.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.onMouseDown(click, doubled);
        this.slots.get(slot).press().run();
        return true;
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        this.first -= (int) Math.signum(amount);
        this.first();
        return true;
    }

    /** The first letter of a profile's name, for its slot. */
    static Component letter(String name) {
        return Component.literal(name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT));
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        var font = Minecraft.getInstance().font;
        int first = this.first(), left = this.left(), top = this.y + 1;
        for (int i = 0; i < this.shown() && first + i < this.slots.size(); i++) {
            Slot slot = this.slots.get(first + i);
            int sx = left + i * STEP;
            boolean hover = first + i == this.hot;
            int edge = slot.active() || hover ? UpgradeArt.GOLD : UpgradeArt.ORANGE_DEEP;
            context.fill(sx, top, sx + SIZE, top + SIZE, edge);
            context.fill(sx + 1, top + 1, sx + SIZE - 1, top + SIZE - 1, slot.active() ? UpgradeArt.ORANGE : UpgradeArt.LOCKED);
            context.text(font, slot.mark(), sx + (SIZE - font.width(slot.mark()) + 1) / 2, top + 5, slot.active() ? UpgradeArt.INK : slot.color(), false);
        }
    }
}
