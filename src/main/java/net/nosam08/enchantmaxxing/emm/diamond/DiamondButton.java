package net.nosam08.enchantmaxxing.emm.diamond;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.component_data.AfterfuseButton;
import net.nosam08.enchantmaxxing.emm.diamond.DiamondArt.Look;
import net.nosam08.enchantmaxxing.info.EnchantmentIcon;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;

/**
 * An enchantment as a diamond holding its icon and level. Its name follows on a ribbon, unless Icon Buttons
 * moves the name to the tooltip. While its levels are open they take the name's place on the ribbon.
 */
final class DiamondButton extends AfterfuseButton {

    private static final int ICON = 16;
    private static final int ICON_Y = 7;
    private static final int LEVEL_Y = 23;
    private static final int NAME_X = DiamondArt.SIZE + 2;
    private static final int UNSET_LEVEL = 0xFFB9A8D6;

    private final EnchantmentIcon icon;
    private final Component name;
    private final boolean curse;
    /** Draws the ribbon even without a name on it, to show how many Afterfuse columns this covers. */
    private boolean spans = false;

    DiamondButton(Component message, Holder<Enchantment> enchantment, int level, Consumer<ButtonComponent> onPress, int b_index, int bg_index) {
        super(message, enchantment, level, onPress, b_index, bg_index);
        this.icon = new EnchantmentIcon(enchantment);
        this.name = EnchantmaxMenu.enchantment_text(enchantment, 0);
        this.curse = enchantment.is(EnchantmentTags.CURSE);
    }

    void spans(boolean spans) {
        this.spans = spans;
    }

    /** Width of a closed button. The level is inside the diamond, so it never changes this. */
    static int widthFor(Holder<Enchantment> enchantment) {
        if (LabsConfig.icon_buttons && EnchantmentIcon.exists(enchantment)) return DiamondArt.SIZE;
        return NAME_X + Minecraft.getInstance().font.width(EnchantmaxMenu.enchantment_text(enchantment, 0)) + 2 + DiamondArt.TAIL;
    }

    /** The menus switch a button off while its levels are open. */
    private boolean open() {
        return !this.active;
    }

    private boolean ribboned() {
        return !iconMode() || this.spans;
    }

    /** A diamond on its own sits in the middle of whatever width it is given. */
    private int diamondX() {
        return open() || ribboned() ? this.x : this.x + (this.width - DiamondArt.SIZE) / 2;
    }

    private int ribbonY() {
        return this.y + (this.height - DiamondArt.RIBBON_HEIGHT) / 2;
    }

    @Override
    protected int determineHorizontalContentSize() {
        return open() ? DiamondArt.SIZE : widthFor(this.enchantment);
    }

    @Override
    protected int determineVerticalContentSize() {
        return DiamondArt.SIZE;
    }

    /** Only the shapes count, not the empty corners around them. */
    @Override
    public boolean isInBoundingBox(double mouseX, double mouseY) {
        if (!super.isInBoundingBox(mouseX, mouseY)) return false;
        if (DiamondArt.contains(mouseX - diamondX(), mouseY - this.y)) return true;
        return !open() && ribboned() && mouseX >= this.x + DiamondArt.HALF
            && mouseY >= ribbonY() && mouseY < ribbonY() + DiamondArt.RIBBON_HEIGHT;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        advanceGlint(delta);
        if (this.width <= 0) return;
        Look look = Look.of(this.curse, this.enchanted, open() || highlighted());
        drawRibbon(context, look);

        int left = diamondX(), top = this.y;
        DiamondArt.plate(context, left, top, look.plate);
        if (this.enchanted) DiamondArt.inside(context, left, top, () -> drawFire(context, left, top, DiamondArt.SIZE, DiamondArt.SIZE));
        drawContent(context, left, top);
        if (this.enchanted) DiamondArt.inside(context, left, top, () -> drawGlint(context, left, top, DiamondArt.SIZE, DiamondArt.SIZE));
        DiamondArt.edge(context, left, top, look.edge);
        if (dimmed()) DiamondArt.plate(context, left, top, DIM);
    }

    /** The icon over the level, or just the level for an enchantment without an icon. */
    private void drawContent(GuiGraphicsExtractor context, int left, int top) {
        Font font = Minecraft.getInstance().font;
        Component level = Component.translatable("enchantment.level." + this.level);
        int levelY = top + (this.icon.found() ? LEVEL_Y : (DiamondArt.SIZE - 7) / 2);
        if (this.icon.found()) this.icon.draw(context, left + (DiamondArt.SIZE - ICON) / 2, top + ICON_Y, ICON);
        context.text(font, level, left + (DiamondArt.SIZE - font.width(level) + 1) / 2, levelY, this.level == 0 ? UNSET_LEVEL : 0xFFFFFFFF, true);
    }

    private void drawRibbon(GuiGraphicsExtractor context, Look look) {
        int start = this.x + DiamondArt.HALF;
        if (open()) {
            // The part behind the diamond, up to the level row that carries on from here.
            DiamondArt.band(context, start, ribbonY(), this.width - DiamondArt.HALF + this.margins.right(), look.ribbon, look.edge);
            return;
        }
        if (!ribboned()) return;
        int length = this.width - DiamondArt.HALF;
        DiamondArt.ribbon(context, start, ribbonY(), length, look.ribbon, look.edge);
        if (!iconMode()) {
            context.text(Minecraft.getInstance().font, this.name, this.x + NAME_X, ribbonY() + 6, 0xFFFFFFFF, true);
        }
        if (dimmed()) DiamondArt.ribbon(context, start, ribbonY(), length, DIM, DIM);
    }
}
