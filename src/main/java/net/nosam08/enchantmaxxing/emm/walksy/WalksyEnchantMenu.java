package net.nosam08.enchantmaxxing.emm.walksy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3x2fStack;

import main.walksy.lib.api.config.option.Option;
import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import main.walksy.lib.core.gui.WLScreen;
import main.walksy.lib.core.gui.WalksyLibPanelScreen;
import main.walksy.lib.core.gui.liquid.LiquidProfile;
import main.walksy.lib.core.gui.liquid.LiquidRect;
import main.walksy.lib.core.gui.liquid.LiquidTransition;
import main.walksy.lib.core.gui.modal.PopoverHost;
import main.walksy.lib.core.gui.style.Theme;
import main.walksy.lib.core.gui.style.Type;
import main.walksy.lib.core.gui.widget.CategoryHolder;
import main.walksy.lib.core.gui.widget.ResetButton;
import main.walksy.lib.core.gui.widget.ScrollPanel;
import main.walksy.lib.core.gui.widget.SidebarActionRow;
import main.walksy.lib.core.gui.widget.WLButton;
import main.walksy.lib.core.gui.widget.options.OptionWidgetFactory;
import main.walksy.lib.core.gui.widget.options.RowContext;
import main.walksy.lib.core.render.WLGraphics2D;
import main.walksy.lib.core.render.WLRenderSystem;
import main.walksy.lib.core.render.font.Fonts;
import main.walksy.lib.core.render.texture.Icons;
import main.walksy.lib.core.utils.ColorUtils;
import main.walksy.lib.core.utils.MathUtils;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.ds.BucketGroup;
import net.nosam08.enchantmaxxing.profiles.DefaultProfiles;
import net.nosam08.enchantmaxxing.profiles.Profiles;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;

/**
 * Prototype of the Enchantmax menu drawn with WalksyLib's own widgets, so it matches the config
 * screen and follows the player's WalksyLib style, theme, accent and scale. Opened instead of
 * {@link net.nosam08.enchantmaxxing.emm.EnchantmaxMenu} when "Fancy Menu" is on.
 *
 * <p>The widgets live in {@code main.walksy.lib.core}, which is not WalksyLib's public API, so an
 * update to the library can break this class.
 */
public class WalksyEnchantMenu extends WLScreen {

    /** Same share of the window as WalksyLib's config panel. */
    private static final float PANEL_FRACTION = 0.6085F;

    private static final Comparator<Option<?>> BY_NAME = Comparator.comparing(Option::getName);

    private final ItemStack item;
    private final List<BucketGroup> groups;
    /** Every enchantment on offer, keyed by id, in display order. */
    private final Map<String, Holder<Enchantment>> offered = new LinkedHashMap<>();
    private final Map<String, Integer> base_levels = new LinkedHashMap<>();
    /** Chosen levels above the item's current one. */
    private final Map<String, Integer> selected = new LinkedHashMap<>();
    private final List<OptionGroup> option_groups = new ArrayList<>();

    /** Active user profile, or {@code null} for None/Default. */
    private String active_profile = null;
    private boolean default_active = false;

    private final LiquidTransition transition = new LiquidTransition(LiquidProfile.smooth(), 0.5F);
    private final PopoverHost popover = new PopoverHost();
    private boolean opened = false;
    private WLButton apply_button;

    private float scale = 1.0F;
    private int panel_x, panel_y, panel_w, panel_h;
    private int side_x, side_y, side_w, side_h;
    private int content_x, content_w;

    public WalksyEnchantMenu(ItemStack item, ArrayList<BucketGroup> groups) {
        super(null, item.getHoverName().getString());
        this.item = item;
        this.groups = EnchantmaxBuilder.to_vec_curses(groups, EnchantmaxBuilder.all_enchantments());
        this.build_options();
    }

    /// --- Model ---

    /** Sorts the bucket groups into cards: free picks, one card per exclusive set, then curses. */
    private void build_options() {
        var registry = EnchantmaxBuilder.all_enchantments();
        var levels = EnchantmaxBuilder.levels_map(this.item);

        List<Option<?>> free = new ArrayList<>();
        List<Option<?>> curses = new ArrayList<>();
        List<List<Option<?>>> exclusive = new ArrayList<>();

        for (BucketGroup group : this.groups) {
            boolean pick_one = group.inner.size() > 1;
            List<Option<?>> card = new ArrayList<>();
            for (var bucket : group.inner) {
                for (Enchantment enchantment : bucket.to_vec_curses(registry)) {
                    Holder<Enchantment> holder = registry.wrapAsHolder(enchantment);
                    String id = holder.getRegisteredName();
                    // Overlapping buckets repeat an enchantment; one row each is enough here.
                    if (this.offered.putIfAbsent(id, holder) != null) continue;
                    this.base_levels.put(id, levels.getOrDefault(registry.getKey(enchantment), 0));

                    Option<?> row = this.row(id, holder);
                    if (pick_one) {
                        card.add(row);
                    } else if (holder.is(EnchantmentTags.CURSE)) {
                        curses.add(row);
                    } else {
                        free.add(row);
                    }
                }
            }
            if (!card.isEmpty()) exclusive.add(card);
        }

        exclusive.forEach(card -> card.sort(BY_NAME));
        exclusive.sort(Comparator.comparing(card -> card.get(0).getName()));
        exclusive.forEach(card -> this.add_card("Pick One", card));
        this.add_card("Enchantments", free);
        this.add_card("Curses", curses);
    }

    /** Buckets are hash sets, so rows are sorted to keep their place every time the menu opens. */
    private void add_card(String title, List<Option<?>> rows) {
        if (rows.isEmpty()) return;
        rows.sort(BY_NAME);
        var card = OptionGroup.builder(title);
        rows.forEach(card::option);
        this.option_groups.add(card.build());
    }

    /** A toggle when there is a single level to gain, otherwise a slider from the current level to the max. */
    private Option<?> row(String id, Holder<Enchantment> holder) {
        String name = holder.value().description().getString();
        int base = this.base_levels.get(id);
        int max = holder.value().getMaxLevel();
        if (max - base <= 1) {
            return Options.ofBoolean(max > 1 ? name + " " + max : name,
                    () -> this.level(id) > base, false, on -> this.choose(id, on ? max : base))
                .availability(() -> max > base, "")
                .build();
        }
        return Options.<Integer>ofNumber(name, () -> this.level(id), base, level -> this.choose(id, level))
            .range(base, max, 1)
            .build();
    }

    private int level(String id) {
        return this.selected.getOrDefault(id, this.base_levels.get(id));
    }

    /** Sets a level, dropping whatever can't share the item with it. */
    private void choose(String id, int level) {
        if (level <= this.base_levels.get(id)) {
            this.selected.remove(id);
            return;
        }
        if (!EnchantifyClient.CONFIG.force_combinable) {
            var blocked = EnchantifyClient.GLOBAL_ARCHETYPES.exclusive_set(this.offered.get(id).value());
            this.selected.keySet().removeIf(other ->
                !other.equals(id) && blocked.contains(this.offered.get(other).value()));
        }
        this.selected.put(id, level);
    }

    private void load(List<Profiles.Entry> entries) {
        this.selected.clear();
        for (Profiles.Entry entry : entries) {
            Holder<Enchantment> holder = this.offered.get(entry.id());
            if (holder != null && entry.level() <= holder.value().getMaxLevel()) {
                this.choose(entry.id(), entry.level());
            }
        }
    }

    private void apply() {
        EnchantmaxProfile profile = new EnchantmaxProfile();
        this.selected.forEach((id, level) ->
            profile.profile.add(new EnchantmentInstance(this.offered.get(id), level)));
        this.minecraft.player.playSound(EnchantifyClient.CONFIG.anvil_apply_sound
            ? SoundEvents.ANVIL_USE : SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
        Enchantips.start_tooltips(this.item, profile);
        this.onClose();
    }

    /// --- Layout ---

    private int px(float units) {
        return Math.round(units * this.scale);
    }

    @Override
    protected void init() {
        this.scale = WLScreen.uiScaleFactor();
        float fraction = Math.min(0.96F, PANEL_FRACTION * WLScreen.sizeMultiplier());
        this.panel_w = (int) (this.width * fraction);
        this.panel_h = (int) (this.height * fraction);
        this.panel_x = (this.width - this.panel_w) / 2;
        this.panel_y = (this.height - this.panel_h) / 2;

        int margin = this.px(8);
        float side_min = Math.min(128.0F * this.scale, this.panel_w * 0.32F);
        this.side_w = (int) MathUtils.clamp(this.panel_w * 0.208F, side_min, 208.0F * this.scale);
        this.side_x = this.panel_x + margin;
        this.side_y = this.panel_y + margin;
        this.side_h = this.panel_h - margin * 2;
        this.content_x = this.side_x + this.side_w + margin;
        this.content_w = this.panel_x + this.panel_w - margin - this.content_x;

        if (!this.opened) {
            this.opened = true;
            this.transition.reset();
        }
        this.transition.open(this.bounds());

        this.build_sidebar();
        this.build_actions();
        this.build_rows();
    }

    private void build_sidebar() {
        int padding = this.px(12);
        ScrollPanel side = new ScrollPanel(this.side_x + padding, this.side_y,
            this.side_w - padding * 2, Math.max(1, this.side_h));
        side.setContentInsetTop(this.px(18));
        side.setScrollbarInsets(14.0F, 9.0F);
        side.addChild(0, (x, y, w) -> new CategoryHolder(x, y, w, this.px(6), "Profiles",
            Type.SUBHEADLINE.size() * this.scale, Theme.get().secondaryLabel()));

        this.profile_row(side, 8, "None", Icons.MINUS, () -> {
            this.default_active = false;
            this.active_profile = null;
        }, () -> !this.default_active && this.active_profile == null);

        if (DefaultProfiles.has(this.item)) {
            this.profile_row(side, 2, "Default", Icons.CHECK, () -> {
                this.default_active = true;
                this.active_profile = null;
                this.load(DefaultProfiles.for_item(this.item));
            }, () -> this.default_active);
        }
        for (String name : Profiles.list()) {
            this.profile_row(side, 2, name, Icons.TEAM, () -> {
                this.default_active = false;
                this.active_profile = name;
                this.load(Profiles.load(name));
            }, () -> name.equals(this.active_profile));
        }
        side.relayout();
        this.addRenderableWidget(side);
    }

    private void profile_row(ScrollPanel side, int gap, String label, Icons.Icon icon, Runnable action,
                             java.util.function.BooleanSupplier active) {
        side.addChild(this.px(gap), (x, y, w) ->
            new SidebarActionRow(x, y, w, this.px(20), label, icon, action, active));
    }

    private void build_actions() {
        int h = this.px(18);
        int gap = this.px(8);
        int y = this.panel_y + this.px(8);
        int apply_w = ResetButton.preferredWidth("Apply", h) + this.px(10);
        int back_w = ResetButton.preferredWidth("Back", h) + this.px(10);
        int apply_x = this.content_x + this.content_w - apply_w;

        this.apply_button = new WLButton(apply_x, y, apply_w, h, "Apply", b -> this.apply());
        this.apply_button.setTextColor(Theme.get().onAccent());
        this.addRenderableWidget(this.apply_button);
        this.addRenderableWidget(new WLButton(apply_x - gap - back_w, y, back_w, h, "Back", b -> this.onClose()));
    }

    private void build_rows() {
        int top = this.side_y + this.px(Type.TITLE2.size() + 2 + Type.SUBHEADLINE.size() + 12);
        ScrollPanel rows = new ScrollPanel(this.content_x, top, this.content_w,
            Math.max(1, this.panel_y + this.panel_h - top));
        rows.setTopEdge(top);
        rows.setContentInsetTop(this.px(4));
        rows.setScrollbarInsets(10.0F, 0.0F);
        RowContext context = new RowContext(option -> {},
            (anchor, content) -> this.popover.open(anchor, this.width, this.height, content),
            (anchor, content) -> this.popover.openCentered(anchor, this.panel_x, this.panel_y, this.panel_w,
                this.panel_h, this.width, this.height, content),
            (anchor, x, y, content) -> this.popover.openAt(anchor, x, y, this.width, this.height, content),
            this.popover::close);
        OptionWidgetFactory.populateGroups(rows, this.option_groups, context, null);
        this.addRenderableWidget(rows);
    }

    private LiquidRect bounds() {
        return new LiquidRect(this.panel_x, this.panel_y, this.panel_w, this.panel_h, 18.0F * this.scale);
    }

    /// --- Drawing ---

    @Override
    protected void extractBackground(WLGraphics2D graphics, int mouseX, int mouseY, float delta) {
        this.extractScreenBlur(graphics, delta);
    }

    @Override
    protected void extractBlurredBackground(WLGraphics2D graphics) {
        WLRenderSystem.glassUniforms().requestGlassPass(graphics);
    }

    @Override
    protected void extractMenuBackground(WLGraphics2D graphics, int x, int y, int width, int height) {}

    @Override
    protected float contentOpacity() {
        return MathUtils.clamp(this.transition.value(), 0.0F, 1.0F);
    }

    @Override
    protected boolean isAnimating() {
        return !this.transition.isSettled();
    }

    @Override
    public void extract(WLGraphics2D graphics, int mouseX, int mouseY, float delta) {
        this.transition.update(delta);
        float alpha = this.contentOpacity();
        this.transition.emit(graphics,
            WalksyLibPanelScreen.panelStyle().scaled(this.scale).copy().opacity(this.transition.value()), 0);

        if (alpha > 0.001F) {
            var side = WalksyLibPanelScreen.sidebarPanelStyle().scaled(this.scale);
            graphics.glass()
                .dimensions(this.side_x, this.side_y, this.side_w, this.side_h)
                .cornerRadius(10.0F * this.scale)
                .style(side.copy().opacity(side.getOpacity() * alpha))
                .extract();
            ResetButton.lift(false, () -> this.draw_title(graphics, alpha));
        }
        boolean ready = !this.selected.isEmpty();
        this.apply_button.active = ready;
        this.apply_button.style().tint(Theme.get().accentRgb(), ready ? 0.95F : 0.25F);
        this.popover.extract(graphics, mouseX, mouseY, delta);
    }

    private void draw_title(WLGraphics2D graphics, float alpha) {
        float size = Type.TITLE2.size() * this.scale;
        float small = Type.SUBHEADLINE.size() * this.scale;
        float icon = size + 2.0F * this.scale + small;
        float text_x = this.content_x + icon + 6.0F * this.scale;

        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(this.content_x, this.side_y);
        pose.scale(icon / 16.0F, icon / 16.0F);
        graphics.item(this.item, 0, 0);
        pose.popMatrix();

        Fonts.SFPRO_DISPLAY_BOLD.extract(graphics, this.item.getHoverName().getString(), text_x, this.side_y, size,
            ColorUtils.withAlpha(Theme.get().label(), alpha));
        int count = this.selected.size();
        String status = count == 0 ? "Choose the enchantments you want"
            : count + (count == 1 ? " enchantment selected" : " enchantments selected");
        Fonts.SFPRO_DISPLAY.extract(graphics, status, text_x, this.side_y + size + 2.0F * this.scale, small,
            ColorUtils.withAlpha(Theme.get().secondaryLabel(), alpha));
    }
}
