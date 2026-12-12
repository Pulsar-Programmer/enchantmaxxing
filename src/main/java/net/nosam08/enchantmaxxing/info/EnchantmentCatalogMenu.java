package net.nosam08.enchantmaxxing.info;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.StreamSupport;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The Enchantment Viewer: every enchantment in the world's registry as a tile (sprite above name),
 * grouped by the mod or data pack (namespace) that adds it. Clicking a tile opens its
 * {@link EnchantmentInfoMenu}; Escape returns to whatever screen opened the viewer.
 */
public class EnchantmentCatalogMenu extends BaseUIScreen<FlowLayout> {

    private static final int TILE_WIDTH = 72;
    private static final int TILE_HEIGHT = 54;
    private static final int TILE_MARGIN = 2;
    private static final int SPRITE_SIZE = 32;
    private static final int CURSE_COLOR = 0xFFFA655D;

    @Nullable
    private final Screen parent;

    /** The tile area inside the scroller; refilled when the window width changes. */
    private FlowLayout body;
    /** The window width the tile rows were laid out for. */
    private int built_width = -1;

    public EnchantmentCatalogMenu(@Nullable Screen parent) {
        super(Component.translatable("enchantify.viewer.title"));
        this.parent = parent;
        // A resource pack may have been added or removed since the last time a viewer opened.
        EnchantmentSprites.clearCache();
    }

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    /** Re-flows the tile rows if the window was resized since they were built. */
    @Override
    protected void init() {
        if (this.body != null && this.built_width != this.width) {
            fill_body();
        }
        super.init();
    }

    @Override
    protected void build(FlowLayout rootComponent) {
        rootComponent
            .surface(Surface.VANILLA_TRANSLUCENT)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .verticalAlignment(VerticalAlignment.TOP);

        FlowLayout header = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        header.child(UIComponents.label(Component.translatable("enchantify.viewer.heading"))
            .color(Color.ofArgb(0xFFFFFFFF)).shadow(true));
        header.horizontalAlignment(HorizontalAlignment.CENTER);
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(6));

        FlowLayout padder = UIContainers.verticalFlow(Sizing.fill(90), Sizing.fill(90));
        padder.child(header);
        padder.padding(Insets.of(8));
        padder.surface(Surface.DARK_PANEL);
        padder.horizontalAlignment(HorizontalAlignment.CENTER);
        padder.verticalAlignment(VerticalAlignment.TOP);
        padder.margins(Insets.vertical(5));
        rootComponent.child(padder);

        List<Holder<Enchantment>> all = all_holders();
        if (all == null) {
            // Not in a world: there is no registry to read.
            padder.child(UIComponents.label(Component.translatable("enchantify.viewer.no_world"))
                .color(Color.ofArgb(0xFFFF6060)).shadow(true));
            return;
        }

        header.child(UIComponents.label(Component.literal(all.size() + " "
                + Component.translatable("enchantify.viewer.count").getString()))
            .color(Color.ofArgb(0xFFA0A0A0)).shadow(true).margins(Insets.top(2)));

        this.body = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        this.body.horizontalAlignment(HorizontalAlignment.LEFT);
        this.body.verticalAlignment(VerticalAlignment.TOP);
        fill_body();

        var scroller = UIContainers.verticalScroll(Sizing.content(), Sizing.expand(), this.body)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroller.horizontalAlignment(HorizontalAlignment.CENTER);
        scroller.verticalAlignment(VerticalAlignment.TOP);
        padder.child(scroller);
    }

    /** Every enchantment in the registry, or {@code null} if no world is loaded. */
    @Nullable
    private static List<Holder<Enchantment>> all_holders() {
        if (Minecraft.getInstance().getConnection() == null) {
            return null;
        }
        try {
            Registry<Enchantment> reg = EnchantmaxBuilder.all_enchantments();
            List<Holder<Enchantment>> list = new ArrayList<>();
            StreamSupport.stream(reg.spliterator(), false).forEach(e -> list.add(reg.wrapAsHolder(e)));
            return list;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The namespace part of an enchantment id, e.g. {@code minecraft} for {@code minecraft:sharpness}. */
    private static String namespace_of(Holder<Enchantment> holder) {
        String id = holder.getRegisteredName();
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft" : id.substring(0, colon);
    }

    /** (Re)builds the group headers and tile rows to fit the current window width. */
    private void fill_body() {
        List<Holder<Enchantment>> all = all_holders();
        if (this.body == null || all == null) {
            return;
        }
        this.body.clearChildren();
        this.built_width = this.width;

        // Panel is 90% of the window minus its padding; leave room for the scrollbar.
        int usable = (int) (this.width * 0.9) - 16 - 10;
        int per_row = Math.max(1, usable / (TILE_WIDTH + 2 * TILE_MARGIN));

        // minecraft first, then the other namespaces alphabetically.
        TreeMap<String, List<Holder<Enchantment>>> groups = new TreeMap<>((a, b) -> {
            if (a.equals(b)) return 0;
            if (a.equals("minecraft")) return -1;
            if (b.equals("minecraft")) return 1;
            return a.compareTo(b);
        });
        for (Holder<Enchantment> holder : all) {
            groups.computeIfAbsent(namespace_of(holder), k -> new ArrayList<>()).add(holder);
        }

        boolean first = true;
        for (var group : groups.entrySet()) {
            List<Holder<Enchantment>> members = group.getValue();
            members.sort(Comparator.comparing((Holder<Enchantment> h) -> display_name(h).getString().toLowerCase())
                .thenComparing(Holder::getRegisteredName));

            LabelComponent title = UIComponents.label(Component.literal(group.getKey() + " (" + members.size() + ")"))
                .color(Color.ofArgb(0xFFFFFF80)).shadow(true);
            title.margins(Insets.of(first ? 0 : 8, 3, TILE_MARGIN, 0));
            this.body.child(title);
            first = false;

            FlowLayout row = null;
            for (int i = 0; i < members.size(); i++) {
                if (i % per_row == 0) {
                    row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
                    row.verticalAlignment(VerticalAlignment.TOP);
                    row.horizontalAlignment(HorizontalAlignment.LEFT);
                    this.body.child(row);
                }
                row.child(tile(members.get(i)));
            }
        }
    }

    /** The enchantment's display name, red for curses (as in the Enchantmaxxing menu). */
    private static Component display_name(Holder<Enchantment> holder) {
        return EnchantmaxMenu.enchantment_text(holder, 0);
    }

    /** Cuts the name down with an ellipsis so it fits inside a tile. */
    private static Component fitted_name(Holder<Enchantment> holder, int max_width) {
        var font = Minecraft.getInstance().font;
        String full = display_name(holder).getString();
        String text = full;
        if (font.width(Component.literal(text)) > max_width) {
            while (text.length() > 1 && font.width(Component.literal(text + "…")) > max_width) {
                text = text.substring(0, text.length() - 1);
            }
            text = text + "…";
        }
        return holder.is(EnchantmentTags.CURSE)
            ? Component.literal(text).withColor(CURSE_COLOR & 0xFFFFFF)
            : Component.literal(text);
    }

    /** One clickable tile: the 32x32 sprite above the (possibly shortened) name. */
    private UIComponent tile(Holder<Enchantment> holder) {
        List<Component> tooltip = List.of(
            display_name(holder),
            Component.literal(holder.getRegisteredName()).withColor(0x808080)
        );

        var sprite = new EnchantmentSpriteComponent(holder, SPRITE_SIZE);
        sprite.cursorStyle(CursorStyle.HAND);
        sprite.tooltip(tooltip);
        sprite.margins(Insets.bottom(4));

        var name = UIComponents.label(fitted_name(holder, TILE_WIDTH - 6)).shadow(true);
        name.cursorStyle(CursorStyle.HAND);
        name.tooltip(tooltip);

        FlowLayout tile = UIContainers.verticalFlow(Sizing.fixed(TILE_WIDTH), Sizing.fixed(TILE_HEIGHT));
        tile.child(sprite);
        tile.child(name);
        tile.padding(Insets.top(5));
        tile.surface(Surface.DARK_PANEL);
        tile.horizontalAlignment(HorizontalAlignment.CENTER);
        tile.verticalAlignment(VerticalAlignment.TOP);
        tile.margins(Insets.of(TILE_MARGIN));
        tile.cursorStyle(CursorStyle.HAND);
        tile.tooltip(tooltip);
        tile.mouseEnter().subscribe(() -> tile.surface(Surface.DARK_PANEL.and(Surface.outline(0xFFFFFFFF))));
        tile.mouseLeave().subscribe(() -> tile.surface(Surface.DARK_PANEL));
        tile.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && this.minecraft != null) {
                this.minecraft.gui.setScreen(new EnchantmentInfoMenu(holder, this));
                return true;
            }
            return false;
        });
        return tile;
    }

    /** Escape returns to the screen that opened the viewer (or the game). */
    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
