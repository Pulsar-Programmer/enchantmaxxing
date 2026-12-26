package net.nosam08.enchantmaxxing.ui;

import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/**
 * A vanilla-looking button, drawn with the game's own button sprites.
 *
 * <p>When the message is wider than the button can be (its {@link #maxWidth(int)}, or a fixed or
 * fill width), the text wraps onto more lines, breaking at spaces, and the button grows taller to
 * fit them instead of letting the text spill over its edges.
 */
public class ButtonComponent extends UIComponent {

    private static final Identifier SPRITE = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier SPRITE_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final Identifier SPRITE_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");

    /** Widest a content-sized button grows before its text wraps, the width of vanilla's wide buttons. */
    public static final int DEFAULT_MAX_WIDTH = 200;
    /** Space between the text and the button's left and right edges. */
    private static final int TEXT_PADDING = 4;
    /** Height of a one-line button; each further line adds the font's line height. */
    private static final int SINGLE_LINE_HEIGHT = 20;

    /** Inactive buttons are greyed out and ignore clicks. */
    public boolean active = true;
    protected Component message;
    protected final Consumer<ButtonComponent> onPress;
    protected int maxWidth = DEFAULT_MAX_WIDTH;
    /** The message split into the lines that fit the button's width, worked out at layout time. */
    protected List<FormattedCharSequence> lines = List.of();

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

    /** Sets the widest this button grows to fit its text before the text wraps onto more lines. */
    public ButtonComponent maxWidth(int maxWidth) {
        if (maxWidth != this.maxWidth) {
            this.maxWidth = maxWidth;
            this.markDirty();
        }
        return this;
    }

    public int maxWidth() {
        return this.maxWidth;
    }

    /**
     * Works out the width first, then wraps the message to it, so the height can count the lines.
     * A wrapped button is never shorter than its lines, even when its height is fixed.
     */
    @Override
    protected void applySizing() {
        Font font = Minecraft.getInstance().font;
        this.width = Math.max(0, this.horizontalSizing.inflate(this.space.width(), this::determineHorizontalContentSize));
        this.lines = font.split(this.message, Math.max(1, this.width - TEXT_PADDING * 2));
        this.height = Math.max(0, this.verticalSizing.inflate(this.space.height(), this::determineVerticalContentSize));
        if (this.lines.size() > 1) this.height = Math.max(this.height, this.determineVerticalContentSize());
    }

    @Override
    protected int determineHorizontalContentSize() {
        int textWidth = Minecraft.getInstance().font.width(this.message);
        return Math.min(textWidth, Math.max(1, this.maxWidth - TEXT_PADDING * 2)) + TEXT_PADDING * 2;
    }

    /** Vanilla buttons are 20 pixels tall; the enchantment rows are laid out around that height. */
    @Override
    protected int determineVerticalContentSize() {
        int extraLines = Math.max(0, this.lines.size() - 1);
        return SINGLE_LINE_HEIGHT + extraLines * Minecraft.getInstance().font.lineHeight;
    }

    @Override
    public boolean canFocus() {
        return this.active;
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
    public boolean onKeyPress(KeyEvent event) {
        if (!this.active || !event.isSelection()) return false;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        this.onPress();
        return true;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        drawBackground(context);

        Font font = Minecraft.getInstance().font;
        int color = this.active ? 0xFFFFFFFF : 0xFFA0A0A0;
        int textY = this.y + (this.height - this.lines.size() * font.lineHeight) / 2 + 1;
        for (FormattedCharSequence line : this.lines) {
            int textX = this.x + (this.width - font.width(line)) / 2;
            context.text(font, line, textX, textY, color, true);
            textY += font.lineHeight;
        }
    }

    /** Whether the mouse or the keyboard is on this button, whichever was used last. */
    protected boolean highlighted() {
        InputType input = Minecraft.getInstance().getLastInputType();
        return input.isMouse() ? this.hovered : (input.isKeyboard() && this.focused);
    }

    protected void drawBackground(GuiGraphicsExtractor context) {
        Identifier sprite = !this.active ? SPRITE_DISABLED : highlighted() ? SPRITE_HIGHLIGHTED : SPRITE;
        context.blitSprite(GuiPipeline.TEXTURED, sprite, this.x, this.y, this.width, this.height);
    }
}
