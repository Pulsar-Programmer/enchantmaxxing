package net.nosam08.enchantmaxxing.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A text field. Wraps vanilla's {@link EditBox}; the screen routes keys to it while it has focus. */
public class TextBoxComponent extends UIComponent {

    protected final EditBox box;

    protected TextBoxComponent(Sizing horizontalSizing) {
        super(horizontalSizing, Sizing.content());
        this.box = new EditBox(Minecraft.getInstance().font, 0, 0, 0, 20, Component.empty());
    }

    public TextBoxComponent setMaxLength(int length) {
        this.box.setMaxLength(length);
        return this;
    }

    public String getValue() {
        return this.box.getValue();
    }

    public TextBoxComponent setValue(String value) {
        this.box.setValue(value);
        return this;
    }

    @Override
    public boolean canFocus() {
        return true;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        this.box.setFocused(focused);
    }

    @Override
    public boolean isFocused() {
        return this.box.isFocused();
    }

    @Override
    protected int determineVerticalContentSize() {
        return 20;
    }

    private void syncBounds() {
        this.box.setX(this.x);
        this.box.setY(this.y);
        if (this.box.getWidth() != this.width) {
            this.box.setWidth(this.width);
            // Text set before the box had its width is scrolled out of sight. Placing the cursor scrolls it back.
            this.box.setCursorPosition(this.box.getCursorPosition());
        }
        this.box.setHeight(this.height);
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        this.syncBounds();
        this.setFocused(true);
        this.box.mouseClicked(click, doubled);
        super.onMouseDown(click, doubled);
        return true;
    }

    @Override
    public boolean onKeyPress(KeyEvent event) {
        return this.box.keyPressed(event);
    }

    @Override
    public boolean onCharTyped(CharacterEvent event) {
        return this.box.charTyped(event);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.syncBounds();
        this.box.extractRenderState(context); // 26.4: the extractor carries the mouse position
    }
}
