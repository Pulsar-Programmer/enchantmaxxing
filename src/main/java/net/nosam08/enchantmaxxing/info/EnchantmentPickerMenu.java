package net.nosam08.enchantmaxxing.info;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * Opened by the Enchantment Viewer key over an item or book with several enchantments: one row per
 * enchantment (sprite, name and level, in the item's own order). Clicking a row opens its info page,
 * whose Back returns here; Escape here returns to the screen the key was pressed on.
 */
public class EnchantmentPickerMenu extends BaseUIScreen<FlowLayout> {

    private static final int ROW_WIDTH = 200;
    private static final int SPRITE_SIZE = 16;

    private final ItemStack item;
    private final List<Holder<Enchantment>> enchantments;
    private final ItemEnchantments levels;
    @Nullable private final Screen parent;

    public EnchantmentPickerMenu(ItemStack item, ItemEnchantments levels, @Nullable Screen parent) {
        super(Component.translatable("enchantify.viewer.pick.title"));
        this.item = item.copy();
        this.levels = levels;
        this.enchantments = List.copyOf(levels.keySet());
        this.parent = parent;
        EnchantmentSprites.clearCache();
    }

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void build(FlowLayout rootComponent) {
        rootComponent
            .surface(Surface.VANILLA_TRANSLUCENT)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .verticalAlignment(VerticalAlignment.CENTER);

        FlowLayout header = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        header.child(UIComponents.item(this.item).margins(Insets.right(6)));
        header.child(UIComponents.label(Component.translatable("enchantify.viewer.pick.heading"))
            .color(Color.ofArgb(0xFFFFFFFF)).shadow(true));
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(6));

        FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        for (Holder<Enchantment> holder : this.enchantments) {
            list.child(row(holder));
        }

        var scroller = UIContainers.verticalScroll(Sizing.content(), Sizing.content(), list)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());

        FlowLayout panel = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        panel.child(header);
        panel.child(scroller);
        panel.padding(Insets.of(8));
        panel.surface(Surface.DARK_PANEL);
        panel.horizontalAlignment(HorizontalAlignment.CENTER);
        rootComponent.child(panel);
    }

    /** One clickable row: the enchantment's sprite, then its name and level as on the item. */
    private UIComponent row(Holder<Enchantment> holder) {
        int level = this.levels.getLevel(holder);
        Component name = EnchantmaxMenu.enchantment_text(holder, Math.max(level, 0));

        FlowLayout row = UIContainers.horizontalFlow(Sizing.fixed(ROW_WIDTH), Sizing.content());
        row.child(new EnchantmentSpriteComponent(holder, SPRITE_SIZE).margins(Insets.right(6)));
        row.child(UIComponents.label(name).shadow(true));
        row.padding(Insets.of(3));
        row.margins(Insets.vertical(1));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.surface(Surface.DARK_PANEL);
        row.cursorStyle(CursorStyle.HAND);
        row.tooltip(List.of(name, Component.literal(holder.getRegisteredName()).withColor(0x808080)));
        row.mouseEnter().subscribe(() -> row.surface(Surface.DARK_PANEL.and(Surface.outline(0xFFFFFFFF))));
        row.mouseLeave().subscribe(() -> row.surface(Surface.DARK_PANEL));
        row.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && this.minecraft != null) {
                this.minecraft.gui.setScreen(new EnchantmentInfoMenu(holder, this));
                return true;
            }
            return false;
        });
        return row;
    }

    /** Escape returns to the screen the key was pressed on (or the game). */
    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
