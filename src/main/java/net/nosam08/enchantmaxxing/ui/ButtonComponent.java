package net.nosam08.enchantmaxxing.ui;

import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;
import net.nosam08.enchantmaxxing.menus.skin.SkinPainter;

/**
 * A button drawn in the player's menu skin: vanilla's own button sprites with the classic skin, a
 * resource pack's sprites, or flat colors, whatever the skin says.
 *
 * <p>When the message is wider than the button can be (its {@link #maxWidth(int)}, or a fixed or
 * fill width), the text wraps onto more lines, breaking at spaces, and the button grows taller to
 * fit them instead of letting the text spill over its edges.
 */
public class ButtonComponent extends UIComponent {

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
        boolean shadow = MenuSkins.current().button().textShadow();
        int textY = this.y + (this.height - this.lines.size() * font.lineHeight) / 2 + 1;
        for (FormattedCharSequence line : this.lines) {
            int textX = this.x + (this.width - font.width(line)) / 2;
            context.text(font, line, textX, textY, color, shadow);
            textY += font.lineHeight;
        }
    }
}
