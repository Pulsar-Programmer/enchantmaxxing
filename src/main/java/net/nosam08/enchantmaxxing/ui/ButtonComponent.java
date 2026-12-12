package net.nosam08.enchantmaxxing.ui;

import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/** A vanilla-looking button, drawn with the game's own button sprites. */
public class ButtonComponent extends UIComponent {

    private static final Identifier SPRITE = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier SPRITE_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final Identifier SPRITE_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");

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
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
        this.onPress();
        return true;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        Identifier sprite = !this.active ? SPRITE_DISABLED : this.hovered ? SPRITE_HIGHLIGHTED : SPRITE;
        context.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.x, this.y, this.width, this.height);

        Font font = Minecraft.getInstance().font;
        int textX = this.x + (this.width - font.width(this.message)) / 2;
        int textY = this.y + (this.height - font.lineHeight) / 2 + 1;
        context.text(font, this.message, textX, textY, this.active ? 0xFFFFFFFF : 0xFFA0A0A0, true);
    }
}
