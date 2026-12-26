package net.nosam08.enchantmaxxing.menus.quick;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.menus.api.MenuAction;
import net.nosam08.enchantmaxxing.menus.api.MenuActionContext;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;
import net.nosam08.enchantmaxxing.menus.skin.SkinPainter;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;

/**
 * A skinned button with an optional icon (an item, or a GUI sprite from any resource pack) to the
 * left of its text, or alone in a small square when {@code iconOnly}. Used for quick-menu buttons,
 * the hub, and buttons other mods pin into FTT's menus.
 */
public class MenuButtonComponent extends ButtonComponent {

    private static final int ICON = 16;
    private static final int PAD = 4;

    private ItemStack itemIcon = ItemStack.EMPTY;
    @Nullable private Identifier spriteIcon;
    private boolean iconOnly = false;
    @Nullable private Integer textColor;

    public MenuButtonComponent(Component message, MenuAction action, MenuActionContext context) {
        super(message, button -> action.run(context));
    }

    /** {@code "minecraft:diamond"} draws that item; {@code "sprite:ns:path"} draws a GUI sprite. Unknown items draw nothing. */
    public MenuButtonComponent iconId(@Nullable String icon) {
        if (icon == null || icon.isBlank()) return this;
        if (icon.startsWith("sprite:")) {
            this.spriteIcon = SkinPainter.sprite(icon.substring("sprite:".length()));
        } else {
            Identifier id = Identifier.tryParse(icon);
            var item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
            if (item != Items.AIR) this.itemIcon = new ItemStack(item);
        }
        this.markDirty();
        return this;
    }

    public MenuButtonComponent icon(ItemStack stack) {
        this.itemIcon = stack == null ? ItemStack.EMPTY : stack;
        this.markDirty();
        return this;
    }

    public MenuButtonComponent iconOnly(boolean iconOnly) {
        this.iconOnly = iconOnly && this.hasIcon();
        this.markDirty();
        return this;
    }

    public MenuButtonComponent textColor(@Nullable Integer argb) {
        this.textColor = argb;
        return this;
    }

    /** Sets the hover text: the extra tooltip, plus the label when only the icon shows, plus a problem in red. */
    public MenuButtonComponent describe(@Nullable Component tooltip, @Nullable String problem) {
        List<Component> lines = new ArrayList<>();
        if (this.iconOnly) lines.add(this.message);
        if (tooltip != null) lines.add(tooltip);
        if (problem != null) {
            lines.add(Component.literal("⚠ " + problem).withStyle(ChatFormatting.RED));
            this.active(false);
        }
        if (!lines.isEmpty()) this.tooltip(lines);
        return this;
    }

    private boolean hasIcon() {
        return !this.itemIcon.isEmpty() || this.spriteIcon != null;
    }

    /** The width this button wants for its own text and icon, before a menu evens its buttons out. */
    public int naturalWidth() {
        if (this.iconOnly) return 20;
        int text = Minecraft.getInstance().font.width(this.message);
        return text + PAD * 2 + (this.hasIcon() ? ICON + PAD : 0);
    }

    @Override
    protected int determineHorizontalContentSize() {
        return this.naturalWidth();
    }

    @Override
    protected int determineVerticalContentSize() {
        return 20;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        int color = SkinPainter.button(context, this.x, this.y, this.width, this.height, this.active, this.hovered);
        if (this.textColor != null && this.active) color = this.textColor;

        int iconY = this.y + (this.height - ICON) / 2;
        if (this.iconOnly) {
            this.drawIcon(context, this.x + (this.width - ICON) / 2, iconY);
            return;
        }

        Font font = Minecraft.getInstance().font;
        int left = this.x + PAD;
        if (this.hasIcon()) {
            this.drawIcon(context, left, iconY);
            left += ICON + PAD;
        }
        int textX = left + (this.x + this.width - PAD - left - font.width(this.message)) / 2;
        int textY = this.y + (this.height - font.lineHeight) / 2 + 1;
        context.text(font, this.message, textX, textY, color, MenuSkins.current().button().textShadow());
    }

    private void drawIcon(GuiGraphicsExtractor context, int x, int y) {
        if (!this.itemIcon.isEmpty()) {
            context.item(this.itemIcon, x, y);
        } else if (this.spriteIcon != null) {
            context.blitSprite(GuiPipeline.TEXTURED, this.spriteIcon, x, y, ICON, ICON);
        }
    }
}
