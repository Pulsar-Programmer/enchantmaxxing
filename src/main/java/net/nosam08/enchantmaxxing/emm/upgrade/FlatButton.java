package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.CursorStyle;

/** A button in the upgrade screen's colors: solid orange for the main action, dark with an orange edge otherwise. */
class FlatButton extends ButtonComponent {

    private final boolean solid;

    FlatButton(Component message, boolean solid, Consumer<ButtonComponent> onPress) {
        super(message, onPress);
        this.solid = solid;
        this.cursorStyle(CursorStyle.HAND);
    }

    @Override
    protected int determineHorizontalContentSize() {
        return super.determineHorizontalContentSize() + 4;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int right = this.x + this.width, bottom = this.y + this.height;
        int edge = this.hovered ? UpgradeArt.GOLD : UpgradeArt.ORANGE;
        context.fill(this.x, this.y, right, bottom, edge);
        if (!this.solid) context.fill(this.x + 1, this.y + 1, right - 1, bottom - 1, UpgradeArt.LOCKED);
        context.fill(this.x, bottom - 2, right, bottom, 0x50000000);

        var font = Minecraft.getInstance().font;
        int text_y = this.y + (this.height - this.lines.size() * font.lineHeight + 1) / 2;
        for(var line : this.lines){
            int text_x = this.x + (this.width - font.width(line)) / 2;
            context.text(font, line, text_x, text_y, this.solid ? UpgradeArt.INK : edge, !this.solid);
            text_y += font.lineHeight;
        }
    }
}
