package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.builds.BuildBook;
import net.nosam08.enchantmaxxing.config.CurseOrderOptions;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmentChooser;
import net.nosam08.enchantmaxxing.emm.slots.Slots;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Option;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeBoard.Tier;
import net.nosam08.enchantmaxxing.profiles.DefaultProfiles;
import net.nosam08.enchantmaxxing.profiles.Profiles;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Positioning;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.TextBoxComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The Enchantment Modification Menu as an upgrade screen, in the spirit of Deep Rock Galactic's gear
 * modifications: the item large on the left with a readout of the build, rows of linked diamonds to
 * pick from on the right, and saved profiles as loadout slots along the top. It applies the same
 * {@link EnchantmaxProfile} as the classic {@link net.nosam08.enchantmaxxing.emm.EnchantmaxMenu}.
 */
public class UpgradeMenu extends BaseUIScreen<FlowLayout> implements EnchantmentChooser {

    private final ItemStack item;
    private final UpgradeBoard<Holder<Enchantment>> board;

    private FlowLayout board_panel;
    private UpgradeBoardComponent rows;
    private ShowcaseComponent showcase;
    private LoadoutBar loadouts;

    /** The active user profile, or null for None and Default. */
    @Nullable private String active_profile = null;
    private boolean default_active = false;
    /** The open name entry, or null. */
    @Nullable private FlowLayout naming_row;
    @Nullable private TextBoxComponent naming_box;
    /** The open level pop-up, or null. */
    @Nullable private LevelPopup levels;

    public UpgradeMenu(ItemStack item, List<Holder<Enchantment>> entries) {
        this.item = item;
        this.board = build_board(item, entries);

        var task = BuildBook.newest_build(new ItemStackKey(item));
        if (task != null) {
            for (EnchantmentInstance goal : task.profile) this.select(goal.enchantment().getRegisteredName(), goal.level());
        }
    }

    /**
     * The rows. Groups with a real choice come first, then the enchantments on their own; curses follow
     * the config. With Afterfuse on, a tangled group takes several rows (see {@link Slots}).
     */
    static UpgradeBoard<Holder<Enchantment>> build_board(ItemStack item, List<Holder<Enchantment>> entries) {
        Registry<Enchantment> registry = EnchantmaxBuilder.all_enchantments();
        var levels = EnchantmaxBuilder.levels_map(item);
        var order = EnchantifyClient.CONFIG.curse_order;

        var groups = new ArrayList<List<Tier<Holder<Enchantment>>>>();
        for (var slots : Slots.of(entries, EnchantmaxBuilder::actually_exclusive, EnchantifyClient.CONFIG.do_afterfuse)) {
            var tiers = new ArrayList<Tier<Holder<Enchantment>>>();
            var sorted = slots.stream().map(slot -> slot.stream().sorted(Comparator.comparingInt(entries::indexOf)).toList()).toList();
            for (var row : BoardRows.of(sorted, EnchantmaxBuilder::actually_exclusive)) {
                var options = row.stream().map(key ->
                    new Option<>(key, levels.getOrDefault(registry.getKey(key.value()), 0), key.value().getMaxLevel())).toList();
                tiers.add(new Tier<>(options, !tiers.isEmpty()));
            }
            groups.add(tiers);
        }

        // One modded curse doesn't take the enchantments it clashes with along.
        Comparator<List<Tier<Holder<Enchantment>>>> sort = Comparator.comparingInt(tiers -> {
            boolean cursed = tiers.stream().allMatch(tier -> tier.options.stream().allMatch(o -> o.key.is(EnchantmentTags.CURSE)));
            if (!cursed || order == CurseOrderOptions.RANDOM) return 0;
            return order == CurseOrderOptions.TOP ? -1 : 1;
        });
        groups.sort(sort
            .thenComparing(tiers -> tiers.getFirst().options.size() < 2)
            .thenComparing(tiers -> -Math.min(5, tiers.getFirst().options.getFirst().max))
            .thenComparing(tiers -> registry.getId(tiers.getFirst().options.getFirst().key.value())));
        return new UpgradeBoard<>(groups.stream().flatMap(List::stream).toList(), EnchantmaxBuilder::actually_exclusive);
    }

    /** Picks an enchantment by id, if this item can take it and doesn't have it that high already. */
    private void select(String id, int level) {
        for (var option : this.board.all()) {
            if (option.key.getRegisteredName().equals(id) && level > option.base && level <= option.max) {
                this.board.pick(option, level);
            }
        }
    }

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void init() {
        this.close_levels();
        super.init();
        this.fit_panels();
    }

    /** The board needs a little over five diamonds of width; the item gets the rest of the window. */
    private void fit_panels() {
        int wanted = Math.max(278, Math.min(350, this.width / 2));
        this.board_panel.horizontalSizing(Sizing.fixed(Math.min(wanted, (int) (this.width * 0.66f))));
    }

    @Override
    protected void build(FlowLayout root) {
        UpgradeArt.clear_cache();

        root.surface(Surface.VANILLA_TRANSLUCENT)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .padding(Insets.of(5, 5, 6, 6));

        this.loadouts = new LoadoutBar();
        root.child(this.loadouts.margins(Insets.bottom(4)));

        this.rows = new UpgradeBoardComponent(this.board, this::on_click);
        this.showcase = new ShowcaseComponent(this.item, this.board, this::details, this.rows::losing);
        var stage = UIContainers.verticalFlow(Sizing.expand(), Sizing.fill());
        stage.child(this.showcase);

        var body = UIContainers.horizontalFlow(Sizing.fill(), Sizing.expand());
        body.child(stage);
        body.child(this.board_panel().margins(Insets.left(5)));
        root.child(body);

        root.child(this.footer());
        this.refresh_loadouts();
    }

    private FlowLayout board_panel() {
        var title = UIComponents.label(Component.translatable("gui.enchantify.upgrade.title"));
        title.color(Color.ofArgb(UpgradeArt.TEXT)).shadow(true).margins(Insets.of(7, 5, 0, 0));

        var scroller = UIContainers.verticalScroll(Sizing.fill(), Sizing.expand(), this.rows)
            .scrollbarThiccness(4)
            .scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(UpgradeArt.ORANGE_DEEP)));

        this.board_panel = UIContainers.verticalFlow(Sizing.fixed(278), Sizing.fill());
        this.board_panel.child(title).child(scroller);
        this.board_panel.horizontalAlignment(HorizontalAlignment.CENTER)
            .padding(Insets.bottom(2))
            .surface((context, c) -> UpgradeArt.panel(context, c.x(), c.y(), c.width(), c.height()));
        return this.board_panel;
    }

    private FlowLayout footer() {
        var back = new FlatButton(Component.translatable("option.enchantify.enchantmax.back"), false,
            button -> this.minecraft.gui.setScreen(null));
        var apply = new FlatButton(Component.translatable("option.enchantify.enchantmax.apply"), true, button -> this.apply());
        back.horizontalSizing(Sizing.fixed(90));
        apply.horizontalSizing(Sizing.fixed(90)).margins(Insets.left(8));

        var footer = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        footer.child(back).child(apply);
        footer.margins(Insets.top(5));
        return footer;
    }

    private EnchantmaxProfile to_profile() {
        var profile = new EnchantmaxProfile();
        for (var option : this.board.picked()) profile.profile.add(new EnchantmentInstance(option.key, option.level()));
        return profile;
    }

    private void apply() {
        this.play_sound(EnchantifyClient.CONFIG.anvil_apply_sound ? SoundEvents.ANVIL_USE : SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F);
        this.minecraft.gui.setScreen(null);
        Enchantips.start_tooltips(this.item, this.to_profile());
    }

    /**
     * With Toggle Max Level on, or for an enchantment with a single level, a left click switches a
     * diamond on at its highest level or off again. Otherwise it pops up the levels. A right click
     * always takes a pick off.
     */
    private void on_click(Option<Holder<Enchantment>> option, BoardLayout.Cell cell, boolean right) {
        if (right) {
            if (option.picked()) this.set_level(option, option.base);
            return;
        }
        if (option.max == 1 || EnchantifyClient.CONFIG.toggle_max_level) {
            this.set_level(option, option.picked() ? option.base : option.max);
            return;
        }
        this.play_click();
        this.levels = new LevelPopup(option, this.anchor(cell), level -> {
            this.set_level(option, level);
            this.close_levels();
        }, level -> this.set_level(option, level));
        this.uiRoot.child(this.levels);
        this.rows.cover(this.levels);
    }

    /** Picks an option at a level, or takes it off when that is the level the item already has. */
    private void set_level(Option<Holder<Enchantment>> option, int level) {
        if (level > option.base) {
            this.board.pick(option, level);
            this.rows.burst(option);
        } else {
            this.board.clear(option);
        }
        this.on_change(option);
    }

    /** Follows the diamond, since the rows can still be gliding after a scroll. */
    private LevelPopup.Anchor anchor(BoardLayout.Cell cell) {
        var rows = this.rows;
        boolean lone = this.board.tiers().get(cell.tier()).options.size() == 1;
        return new LevelPopup.Anchor() {
            @Override public boolean lone() { return lone; }
            @Override public int left() { return rows.x() + cell.x(); }
            @Override public int right() { return rows.x() + cell.x() + BoardLayout.DIAMOND_W; }
            @Override public int top() { return rows.y() + cell.y(); }
            @Override public int bottom() { return rows.y() + cell.y() + BoardLayout.DIAMOND_H; }
            @Override public int screen_width() { return UpgradeMenu.this.width; }
            @Override public int screen_height() { return UpgradeMenu.this.height; }
        };
    }

    private void close_levels() {
        if (this.levels == null) return;
        this.uiRoot.removeChild(this.levels);
        this.rows.cover(null);
        this.levels = null;
    }

    /** The pop-up's enchantment while the mouse is on it, otherwise the diamond's under the mouse. */
    @Override
    @Nullable
    public Holder<Enchantment> hovered_enchantment() {
        if (this.levels != null && this.levels.hovered()) return this.levels.option.key;
        return this.rows.hovered_enchantment();
    }

    /** The note beside the item: about the pop-up while the mouse is on it, about the rows otherwise. */
    private List<UpgradeBoardComponent.Detail> details() {
        if (!EnchantifyClient.CONFIG.enchant_tooltips) return List.of();
        var popup = this.levels == null ? null : this.levels.details();
        return popup != null ? popup : this.rows.details();
    }

    /** A click anywhere else closes the pop-up; a second click on its own diamond does only that. */
    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (this.levels != null && !this.levels.isInBoundingBox(click.x(), click.y())) {
            boolean same = this.rows.is_over(this.levels.option, click.x(), click.y());
            this.close_levels();
            if (same && click.button() == InputConstants.MOUSE_BUTTON_LEFT) return true;
        }
        return super.mouseClicked(click, doubled);
    }

    /** Scrolling the rows closes the pop-up; scrolling on the pop-up steps the level. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.levels != null && !this.levels.isInBoundingBox(mouseX, mouseY)) this.close_levels();
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    /** A pick plays the enchantment sound, higher for higher levels; taking one off is a plain click. */
    private void on_change(Option<Holder<Enchantment>> option) {
        if (!option.picked()) {
            this.play_click();
            return;
        }
        this.showcase.flash();
        float pitch = 0.8f + 0.8f * option.level() / option.max;
        this.play_sound(SoundEvents.ENCHANTMENT_TABLE_USE, pitch);
    }

    private void play_click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }

    private void play_sound(SoundEvent sound, float pitch) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), pitch, 1.0F));
    }

    private void refresh_loadouts() {
        var slots = new ArrayList<LoadoutBar.Slot>();
        slots.add(new LoadoutBar.Slot(Component.literal("-"), Component.translatable("gui.enchantify.profile.none"),
            UpgradeArt.TEXT, !this.default_active && this.active_profile == null, this::use_none));
        if (DefaultProfiles.has(this.item)) {
            var name = Component.translatable("gui.enchantify.profile.default");
            slots.add(new LoadoutBar.Slot(Component.literal("★"), name, UpgradeArt.TEXT, this.default_active, this::use_default));
        }
        for (String name : Profiles.list()) {
            slots.add(new LoadoutBar.Slot(LoadoutBar.letter(name), Component.literal(name), UpgradeArt.ORANGE,
                name.equals(this.active_profile), () -> this.use_profile(name)));
        }
        slots.add(new LoadoutBar.Slot(Component.literal("+"), Component.translatable("gui.enchantify.profile.add"),
            0xFF40FF40, false, this::toggle_naming));
        if (this.active_profile != null) {
            slots.add(new LoadoutBar.Slot(Component.literal("✔"), Component.translatable("gui.enchantify.profile.save"),
                0xFF55AAFF, false, this::save_active));
            slots.add(new LoadoutBar.Slot(Component.literal("✕"), Component.translatable("gui.enchantify.profile.delete"),
                0xFFFF5555, false, this::delete_active));
        }
        this.loadouts.slots(slots);
    }

    /** Lets go of the profile and keeps the picks, like the classic menu. */
    private void use_none() {
        this.switch_to(null, false, null);
    }

    private void use_default() {
        this.switch_to(null, true, DefaultProfiles.for_item(this.item));
    }

    private void use_profile(String name) {
        this.switch_to(name, false, Profiles.load(name));
    }

    /** Makes a profile the active one and, when it has entries, swaps the board over to them. */
    private void switch_to(@Nullable String name, boolean is_default, @Nullable List<Profiles.Entry> entries) {
        this.stop_naming();
        this.active_profile = name;
        this.default_active = is_default;
        if (entries != null) {
            this.board.clear_all();
            for (var entry : entries) this.select(entry.id(), entry.level());
            this.showcase.flash();
        }
        this.refresh_loadouts();
        this.play_click();
    }

    private void write_profile(String name) {
        var entries = new ArrayList<Profiles.Entry>();
        for (var option : this.board.picked()) entries.add(new Profiles.Entry(option.key.getRegisteredName(), option.level()));
        Profiles.save(name, entries);
    }

    private void save_active() {
        this.write_profile(this.active_profile);
        this.play_click();
    }

    private void delete_active() {
        Profiles.delete(this.active_profile);
        this.active_profile = null;
        this.refresh_loadouts();
        this.play_click();
    }

    /** Opens the name entry under the slots, or closes it when it's open. */
    private void toggle_naming() {
        this.play_click();
        if (this.naming_row != null) {
            this.stop_naming();
            return;
        }
        this.naming_box = UIComponents.textBox(Sizing.fixed(110)).setMaxLength(32);
        var create = new FlatButton(Component.literal("✔"), true, button -> this.finish_naming());
        create.tooltip(Component.translatable("gui.enchantify.profile.create"));

        this.naming_row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        this.naming_row.child(this.naming_box);
        this.naming_row.child(create.margins(Insets.left(4)));
        this.naming_row.padding(Insets.of(6, 5, 5, 5))
            .verticalAlignment(VerticalAlignment.CENTER)
            .surface((context, c) -> {
                context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF000000);
                UpgradeArt.panel(context, c.x(), c.y(), c.width(), c.height());
            })
            .positioning(Positioning.relative(50, 0))
            .margins(Insets.top(20));
        this.uiRoot.child(this.naming_row);
        this.focusTextBox(this.naming_box);
    }

    private void stop_naming() {
        if (this.naming_row != null) this.uiRoot.removeChild(this.naming_row);
        this.naming_row = null;
        this.naming_box = null;
    }

    /** Saves the picks as a new profile under the typed name and makes it the active one. */
    private void finish_naming() {
        String name = Profiles.sanitize(this.naming_box.getValue());
        if (name.isEmpty()) return;
        this.write_profile(name);
        this.switch_to(name, false, null);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (this.naming_row != null && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) {
            this.finish_naming();
            return true;
        }
        if (this.levels != null && key == InputConstants.KEY_ESCAPE) {
            this.close_levels();
            return true;
        }
        return super.keyPressed(event);
    }
}
