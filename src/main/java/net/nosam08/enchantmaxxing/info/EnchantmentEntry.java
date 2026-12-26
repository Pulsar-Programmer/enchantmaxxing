package net.nosam08.enchantmaxxing.info;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** An enchantment's icon and name on one line. Pressing it opens the enchantment's page. */
class EnchantmentEntry extends UIComponent {

    static final int HEIGHT = 20;
    private static final int ICON = 16;
    private static final int PAD = 2;
    private static final int GAP = 4;

    private final EnchantmentIcon icon;
    private final Component name;
    private final Runnable onPress;
    /** Focused by a click, which leaves no highlight behind; only keyboard focus shows. */
    private boolean clicked = false;

    EnchantmentEntry(Holder<Enchantment> enchantment, int width, Runnable onPress) {
        super(Sizing.fixed(width), Sizing.fixed(HEIGHT));
        this.icon = new EnchantmentIcon(enchantment);
        this.name = name(enchantment);
        this.onPress = onPress;
        this.cursorStyle(CursorStyle.HAND);
    }

    /** The width that fits this enchantment's whole name. */
    static int widthFor(Holder<Enchantment> enchantment) {
        return PAD + ICON + GAP + Minecraft.getInstance().font.width(name(enchantment)) + GAP;
    }

    private static Component name(Holder<Enchantment> enchantment) {
        return EnchantmaxMenu.enchantment_text(enchantment, 0);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        if (this.hovered || (this.focused && !this.clicked)) {
            context.fill(this.x, this.y, this.x + this.width, this.y + this.height, 0x30FFFFFF);
        }
        this.icon.draw(context, this.x + PAD, this.y + PAD, ICON);
        var font = Minecraft.getInstance().font;
        context.text(font, this.name, this.x + PAD + ICON + GAP, this.y + (this.height - font.lineHeight) / 2 + 1, 0xFFFFFFFF, true);
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        this.clicked = false;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        this.clicked = true;
        this.onPress.run();
        return true;
    }

    @Override
    public boolean onKeyPress(KeyEvent event) {
        if (!event.isSelection()) return false;
        this.onPress.run();
        return true;
    }
}
