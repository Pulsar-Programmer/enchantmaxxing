package net.nosam08.enchantmaxxing.ui;

import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;
import net.nosam08.enchantmaxxing.menus.skin.SkinPainter;

/**
 * A button drawn in the player's menu skin: vanilla's own button sprites with the classic skin, a
 * resource pack's sprites, or flat colors, whatever the skin says.
 */
public class ButtonComponent extends UIComponent {

    /** Inactive buttons are greyed out and ignore clicks. */
    public boolean active = true;
    protected Component message;
    protected final Consumer<ButtonComponent> onPress;

    public ButtonComponent(Component message, Consumer<ButtonComponent> onPress) {
        super(Sizing.content(), Sizing.content());
        this.message = message;
        this.onPress = onPress;
    }

    /** Runs the button's action without a click sound, as a programmatic press. */
    public void onPress() {
        this.onPress.accept(this);
    }

    public ButtonComponent active(boolean active) {
        this.active = active;
        return this;
    }

    public boolean active() {
        return this.active;
    }

    public void setMessage(Component message) {
        this.message = message;
        this.markDirty();
    }

    public Component getMessage() {
        return this.message;
    }

    @Override
    protected int determineHorizontalContentSize() {
        return Minecraft.getInstance().font.width(this.message) + 8;
    }

    /** Vanilla buttons are 20 pixels tall; the enchantment rows are laid out around that height. */
    @Override
    protected int determineVerticalContentSize() {
        return 20;
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (super.onMouseDown(click, doubled)) return true;
        if (!this.active || click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        this.onPress();
        return true;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int color = SkinPainter.button(context, this.x, this.y, this.width, this.height, this.active, this.hovered);

        Font font = Minecraft.getInstance().font;
        int textX = this.x + (this.width - font.width(this.message)) / 2;
        int textY = this.y + (this.height - font.lineHeight) / 2 + 1;
        context.text(font, this.message, textX, textY, color, MenuSkins.current().button().textShadow());
    }
}
