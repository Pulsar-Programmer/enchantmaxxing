package net.nosam08.enchantmaxxing.info;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ItemComponent;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * Detail view for one enchantment (issue #38): its sprite with an animated glint, name, id, the mod
 * that adds it, a description when a language file has one, the anvil and enchanting-table numbers,
 * what it can't be combined with (click one to view it) and the items it applies to. Closing returns
 * to the screen it was opened from.
 */
public class EnchantmentInfoMenu extends BaseUIScreen<FlowLayout> {

    /** Widest the text column may get before the description wraps. */
    private static final int TEXT_WIDTH = 240;
    /** Item icons per row in "Applies to". */
    private static final int ITEMS_PER_ROW = 12;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int HEADING = 0xFFFFD866;
    private static final int MOD_BLUE = 0xFF7A8CFF;

    private final Holder<Enchantment> enchantment;
    @Nullable private final Screen parent;

    public EnchantmentInfoMenu(Holder<Enchantment> enchantment, @Nullable Screen parent) {
        this.enchantment = enchantment;
        this.parent = parent;
        EnchantmentSprites.clearCache();
    }

    /** Opens the info menu for an enchantment; closing it returns to {@code parent}. */
    public static EnchantmentInfoMenu open(Holder<Enchantment> enchantment, @Nullable Screen parent) {
        EnchantmentInfoMenu menu = new EnchantmentInfoMenu(enchantment, parent);
        Minecraft.getInstance().gui.setScreen(menu);
        return menu;
    }

    public Holder<Enchantment> enchantment() {
        return this.enchantment;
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
            .verticalAlignment(VerticalAlignment.TOP);

        FlowLayout content = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        content.horizontalAlignment(HorizontalAlignment.LEFT);
        content.margins(Insets.right(6)); // room for the scrollbar
        content.child(header());

        Component description = EnchantmentFacts.description(this.enchantment);
        if (description != null) {
            content.child(paragraph(description.getString(), 0xFFD0D0D0, 6));
        }

        content.child(heading("enchantify.info.stats"));
        content.child(stats());

        content.child(heading("enchantify.info.table_costs"));
        content.child(tableCosts());

        content.child(heading("enchantify.info.incompatible"));
        content.child(incompatible());

        content.child(heading("enchantify.info.applies_to"));
        content.child(appliesTo());

        var scroller = UIContainers.verticalScroll(Sizing.content(), Sizing.expand(), content)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroller.horizontalAlignment(HorizontalAlignment.LEFT);
        scroller.verticalAlignment(VerticalAlignment.TOP);

        var back = UIComponents.button(Component.translatable("option.enchantify.enchantmax.back"), button -> this.onClose());
        back.verticalSizing(Sizing.fixed(20));
        back.margins(Insets.top(6));

        FlowLayout padder = UIContainers.verticalFlow(Sizing.content(), Sizing.fill(90));
        padder.child(scroller);
        padder.child(back);
        padder.padding(Insets.of(8));
        padder.surface(Surface.DARK_PANEL);
        padder.horizontalAlignment(HorizontalAlignment.CENTER);
        padder.verticalAlignment(VerticalAlignment.TOP);
        padder.margins(Insets.vertical(5));

        rootComponent.child(padder);
    }

    // ---------------------------------------------------------------- sections

    /** Sprite in an inset frame, then name, id, mod and flag tags beside it. */
    private UIComponent header() {
        FlowLayout frame = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        frame.child(new GlintSprite(this.enchantment, 64));
        frame.padding(Insets.of(2));
        frame.surface(Surface.PANEL_INSET);

        FlowLayout text = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        text.horizontalAlignment(HorizontalAlignment.LEFT);
        text.margins(Insets.left(8));

        LabelComponent name = UIComponents.label(EnchantmaxMenu.enchantment_text(this.enchantment, 0)).shadow(true);
        text.child(name);

        LabelComponent id = UIComponents.label(Component.literal(EnchantmentFacts.id(this.enchantment)))
            .color(Color.ofArgb(GRAY));
        id.margins(Insets.top(3));
        text.child(id);

        LabelComponent mod = UIComponents.label(Component.literal(EnchantmentFacts.modName(this.enchantment)))
            .color(Color.ofArgb(MOD_BLUE));
        mod.margins(Insets.top(3));
        text.child(mod);

        List<EnchantmentFacts.Flag> flags = EnchantmentFacts.flags(this.enchantment);
        if (!flags.isEmpty()) {
            FlowLayout tags = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            tags.margins(Insets.top(5));
            for (EnchantmentFacts.Flag flag : flags) {
                FlowLayout tag = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
                tag.child(UIComponents.label(flag.label()).color(Color.ofArgb(flag.color())));
                tag.padding(Insets.of(2, 1, 3, 3));
                tag.surface(Surface.outline(flag.color()));
                tag.margins(Insets.right(3));
                tags.child(tag);
            }
            text.child(tags);
        }

        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.child(frame);
        row.child(text);
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.margins(Insets.bottom(6));
        return row;
    }

    /** Two aligned columns: stat names on the left, values on the right. */
    private UIComponent stats() {
        Holder<Enchantment> e = this.enchantment;
        int weight = EnchantmentFacts.weight(e);

        List<String> keys = new ArrayList<>();
        List<String> values = new ArrayList<>();

        keys.add("enchantify.info.max_level");
        values.add(levelName(EnchantmentFacts.maxLevel(e)) + " (" + EnchantmentFacts.maxLevel(e) + ")");

        keys.add("enchantify.info.weight");
        values.add(weight + " (" + tr(EnchantmentFacts.rarityKey(weight)) + ")");

        keys.add("enchantify.info.anvil_cost");
        values.add(EnchantmentFacts.bookMultiplier(e) + " " + tr("enchantify.info.book")
            + " / " + EnchantmentFacts.itemMultiplier(e) + " " + tr("enchantify.info.item"));

        keys.add("enchantify.info.max_book_cost");
        values.add(Integer.toString(EnchantmentFacts.maxBookCost(e)));

        List<String> slots = EnchantmentFacts.slots(e);
        keys.add("enchantify.info.slots");
        values.add(slots.isEmpty() ? tr("enchantify.info.none") : String.join(", ", slots));

        int primary = EnchantmentFacts.primaryItemCount(e);
        if (primary >= 0) {
            keys.add("enchantify.info.primary_items");
            values.add(Integer.toString(primary));
        }

        FlowLayout names = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        FlowLayout vals = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        vals.margins(Insets.left(10));
        for (int i = 0; i < keys.size(); i++) {
            LabelComponent k = UIComponents.label(Component.translatable(keys.get(i))).color(Color.ofArgb(GRAY));
            k.margins(Insets.bottom(2));
            names.child(k);
            LabelComponent v = UIComponents.label(Component.literal(values.get(i))).color(Color.ofArgb(WHITE));
            v.margins(Insets.bottom(2));
            vals.child(v);
        }

        FlowLayout grid = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        grid.child(names);
        grid.child(vals);
        grid.margins(Insets.bottom(4));
        return grid;
    }

    /** "I 1–21, II 11–31, ..." wrapped to the text width. */
    private UIComponent tableCosts() {
        List<String> parts = new ArrayList<>();
        for (EnchantmentFacts.CostRange range : EnchantmentFacts.tableCosts(this.enchantment)) {
            parts.add(levelName(range.level()) + " " + range.min() + "–" + range.max());
        }
        String text = String.join(", ", parts);
        return paragraph(text, WHITE, 4);
    }

    /** One clickable row per incompatible enchantment; clicking opens its own info menu. */
    private UIComponent incompatible() {
        FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        list.margins(Insets.bottom(4));

        List<Holder<Enchantment>> others = EnchantmentFacts.incompatible(this.enchantment);
        if (others.isEmpty()) {
            list.child(UIComponents.label(Component.translatable("enchantify.info.none")).color(Color.ofArgb(GRAY)));
            return list;
        }

        for (Holder<Enchantment> other : others) {
            FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            EnchantmentSpriteComponent icon = new EnchantmentSpriteComponent(other, 16);
            LabelComponent name = UIComponents.label(EnchantmaxMenu.enchantment_text(other, 0)).shadow(true);
            name.margins(Insets.left(4));
            // The hovered component is the deepest one, so the children carry the cursor and tooltip too.
            for (UIComponent part : List.of(icon, name)) {
                part.cursorStyle(CursorStyle.HAND);
                part.tooltip(Component.translatable("enchantify.info.view"));
            }
            row.child(icon);
            row.child(name);
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.margins(Insets.bottom(1));
            row.cursorStyle(CursorStyle.HAND);
            row.tooltip(Component.translatable("enchantify.info.view"));
            row.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
                if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                    if (this.minecraft != null) {
                        this.minecraft.gui.setScreen(new EnchantmentInfoMenu(other, this.parent));
                    }
                    return true;
                }
                return false;
            });
            list.child(row);
        }
        return list;
    }

    /** Item icons with their own tooltips, {@link #ITEMS_PER_ROW} to a row. */
    private UIComponent appliesTo() {
        FlowLayout grid = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        grid.margins(Insets.bottom(4));

        List<ItemStack> items = EnchantmentFacts.applicableItems(this.enchantment);
        if (items.isEmpty()) {
            grid.child(UIComponents.label(Component.translatable("enchantify.info.none")).color(Color.ofArgb(GRAY)));
            return grid;
        }

        FlowLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % ITEMS_PER_ROW == 0) {
                row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
                grid.child(row);
            }
            ItemComponent icon = UIComponents.item(items.get(i)).setTooltipFromStack(true);
            icon.margins(Insets.of(1));
            row.child(icon);
        }

        int total = EnchantmentFacts.applicableItemCount(this.enchantment);
        if (total > items.size()) {
            LabelComponent more = UIComponents.label(Component.literal("+" + (total - items.size()) + " "
                + tr("enchantify.info.more"))).color(Color.ofArgb(GRAY));
            more.margins(Insets.top(2));
            grid.child(more);
        }
        return grid;
    }

    // ---------------------------------------------------------------- helpers

    private static UIComponent heading(String key) {
        LabelComponent label = UIComponents.label(Component.translatable(key)).color(Color.ofArgb(HEADING)).shadow(true);
        label.margins(Insets.of(4, 3, 0, 0));
        return label;
    }

    /** Word-wraps plain text into one label per line, no wider than {@link #TEXT_WIDTH}. */
    private static UIComponent paragraph(String text, int color, int bottomMargin) {
        FlowLayout lines = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        for (String line : wrap(text, TEXT_WIDTH)) {
            LabelComponent label = UIComponents.label(Component.literal(line)).color(Color.ofArgb(color));
            label.margins(Insets.bottom(1));
            lines.child(label);
        }
        lines.margins(Insets.bottom(bottomMargin));
        return lines;
    }

    /** Greedy word wrap by rendered width. A single word wider than the limit gets its own line. */
    private static List<String> wrap(String text, int maxWidth) {
        var font = Minecraft.getInstance().font;
        List<String> lines = new ArrayList<>();
        for (String hardLine : text.split("\n")) {
            StringBuilder current = new StringBuilder();
            for (String word : hardLine.split(" ")) {
                if (word.isEmpty()) continue;
                String candidate = current.length() == 0 ? word : current + " " + word;
                if (current.length() > 0 && font.width(Component.literal(candidate)) > maxWidth) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(candidate);
                }
            }
            lines.add(current.toString());
        }
        return lines;
    }

    /** Roman numeral from the vanilla {@code enchantment.level.N} keys, or the plain number past them. */
    private static String levelName(int level) {
        String key = "enchantment.level." + level;
        return Language.getInstance().has(key) ? Component.translatable(key).getString() : Integer.toString(level);
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    /** Escape / close returns to the screen this was opened from. */
    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    // ---------------------------------------------------------------- glint sprite

    /**
     * The enchantment sprite with the scrolling enchantment glint drawn over it. Same additive GLINT
     * pipeline as {@link net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton}, under its
     * own location.
     */
    private static class GlintSprite extends EnchantmentSpriteComponent {

        private static final GuiPipeline INFO_GLINT_PIPELINE = GuiPipeline.of(() -> RenderPipeline
            .builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.GLINT))
            .withLocation(Identifier.fromNamespaceAndPath("enchantify", "pipeline/enchant_info_glint"))
            .build());

        private float glintOffset = 0f;

        GlintSprite(Holder<Enchantment> enchantment, int size) {
            super(enchantment, size);
        }

        @Override
        public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
            super.draw(context, mouseX, mouseY, partialTicks, delta);

            // delta is in game ticks; scroll the glint about 8 texture pixels a second.
            int texSize = this.size * 2;
            this.glintOffset += delta * 0.4f;
            if (this.glintOffset > texSize) this.glintOffset -= texSize;

            context.blit(
                INFO_GLINT_PIPELINE,
                ItemFeatureRenderer.ENCHANTED_GLINT_ITEM,
                this.x, this.y,
                this.glintOffset, this.glintOffset,
                this.size, this.size,
                texSize, texSize,
                0x1AD4FFFF
            );
        }
    }
}
