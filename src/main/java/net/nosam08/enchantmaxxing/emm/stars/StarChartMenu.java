package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.builds.BuildBook;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmentChooser;
import net.nosam08.enchantmaxxing.emm.ds.Bucket;
import net.nosam08.enchantmaxxing.emm.ds.BucketGroup;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Box;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;
import net.nosam08.enchantmaxxing.profiles.Profiles;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.Positioning;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The Enchantmax menu as a star chart, used when Menu Style in Labs is STAR_CHART. The item is
 * in the middle, each enchantment has its own ray, and further out is a higher level. Lines join the
 * chosen levels.
 */
public class StarChartMenu extends BaseUIScreen<FlowLayout> implements EnchantmentChooser {

    /** See-through panel that lets the sky show behind the corner controls. */
    static final Surface GLASS = ((Surface) (context, c) ->
        context.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), 0xC8120C24)).and(Surface.outline(0xFF4B3F78));

    private final ItemStack item;
    private final StarChart chart;
    private final Map<String, Holder<Enchantment>> holders = new HashMap<>();

    private StarChartComponent sky;
    private ProfileBar profiles;
    private FlowLayout actions;
    private ButtonComponent clear, apply;
    private FlowLayout pager;
    private LabelComponent pageLabel;

    public StarChartMenu(ItemStack item, List<BucketGroup> groups) {
        this.item = item;
        this.chart = this.readChart(groups);
        var task = BuildBook.newest_build(new ItemStackKey(item));
        // Reopening an item that already has a build shows that build, ready to change.
        if (task != null) {
            for (EnchantmentInstance goal : task.profile) this.light(goal.enchantment().getRegisteredName(), goal.level());
        }
    }

    private StarChart readChart(List<BucketGroup> groups) {
        Registry<Enchantment> registry = EnchantmaxBuilder.all_enchantments();
        var levels = EnchantmaxBuilder.levels_map(this.item);
        List<Enchantment> found = new ArrayList<>();
        for (BucketGroup group : groups) {
            for (Bucket bucket : group.inner) {
                for (Enchantment enchantment : bucket.inner) if (!found.contains(enchantment)) found.add(enchantment);
            }
        }
        // Buckets are hash sets; the registry's order keeps every star in the same place each time.
        found.sort(Comparator.comparingInt(registry::getId));

        List<StarChart.Seed> seeds = new ArrayList<>();
        for (Enchantment enchantment : found) {
            Holder<Enchantment> holder = registry.wrapAsHolder(enchantment);
            String id = holder.getRegisteredName();
            this.holders.put(id, holder);
            seeds.add(new StarChart.Seed(id, levels.getOrDefault(registry.getKey(enchantment), 0),
                enchantment.getMaxLevel(), holder.is(EnchantmentTags.CURSE)));
        }
        StarChart.Curses curses = switch (EnchantifyClient.CONFIG.curse_order) {
            case TOP -> StarChart.Curses.TOP;
            case BOTTOM -> StarChart.Curses.BOTTOM;
            default -> StarChart.Curses.MIXED;
        };
        return new StarChart(seeds, (a, b) -> EnchantmaxBuilder.actually_exclusive(this.holders.get(a), this.holders.get(b)), curses,
            EnchantifyClient.CONFIG.toggle_max_level);
    }

    /** Lights a star by id, skipping enchantments and levels this item can't take. */
    private void light(String id, int level) {
        Star star = this.chart.star(id);
        if (star != null && level <= star.max) this.chart.choose(star, level);
    }

    public StarChart chart() {
        return this.chart;
    }

    public StarChartComponent sky() {
        return this.sky;
    }

    @Override
    @Nullable
    public Holder<Enchantment> hovered_enchantment() {
        return this.sky.hovered_enchantment();
    }

    // ---------------------------------------------------------------- screen

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void build(FlowLayout root) {
        this.sky = new StarChartComponent(this.item.copy(), this.chart, this.holders, this::refresh);
        this.sky.positioning(Positioning.absolute(0, 0));

        this.clear = UIComponents.button(Component.translatable("option.enchantify.enchantmax.clear"), button -> {
            this.chart.clear();
            this.sky.refresh();
        });
        this.apply = UIComponents.button(Component.translatable("option.enchantify.enchantmax.apply"), button -> this.apply());
        this.actions = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        this.actions.child(UIComponents.button(Component.translatable("option.enchantify.enchantmax.back"), button -> minecraft.gui.setScreen(null)));
        this.actions.child(this.clear.margins(Insets.horizontal(3)));
        this.actions.child(this.apply);
        this.actions.positioning(Positioning.relative(0, 100));
        this.actions.margins(Insets.of(5));

        this.profiles = new ProfileBar(this.item, this::entries, this::load, this::focusTextBox);
        this.profiles.positioning(Positioning.relative(100, 100));
        this.profiles.margins(Insets.of(5));

        this.pageLabel = UIComponents.label(Component.empty());
        this.pageLabel.color(Color.ofRgb(0xB9ACE0)).shadow(true);
        this.pageLabel.margins(Insets.horizontal(5));
        this.pager = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        this.pager.verticalAlignment(VerticalAlignment.CENTER);
        this.pager.child(UIComponents.button(Component.literal("<"), button -> this.sky.turnPage(-1)));
        this.pager.child(this.pageLabel);
        this.pager.child(UIComponents.button(Component.literal(">"), button -> this.sky.turnPage(1)));
        this.pager.positioning(Positioning.relative(100, 0));
        this.pager.margins(Insets.of(5));

        root.child(this.sky).child(this.actions);
        if (this.chart.pages().size() > 1) root.child(this.pager);
        root.child(this.profiles);
        this.refresh();
    }

    /** Brings the corner controls in line with the chart. */
    private void refresh() {
        boolean any = this.chart.chosenCount() > 0;
        this.clear.active(any);
        // Applying nothing takes an existing build off the item.
        this.apply.active(any || !BuildBook.builds(this.item).isEmpty());
        this.pageLabel.text(Component.literal((this.sky.page() + 1) + " / " + this.chart.pages().size()));
    }

    @Override
    public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor context) {
        List<Box> controls = new ArrayList<>();
        for (FlowLayout control : List.of(this.actions, this.profiles.bar, this.pager)) {
            if (control.width() > 0) controls.add(new Box(control.x(), control.y(), control.width(), control.height()));
        }
        this.sky.keepClear(controls);
        super.extractRenderState(context);
    }

    // ---------------------------------------------------------------- actions

    private void load(List<Profiles.Entry> entries) {
        this.chart.clear();
        for (Profiles.Entry entry : entries) this.light(entry.id(), entry.level());
        this.sky.refresh();
    }

    private List<Profiles.Entry> entries() {
        List<Profiles.Entry> entries = new ArrayList<>();
        for (Star star : this.chart.stars()) if (star.chosen()) entries.add(new Profiles.Entry(star.id, star.goal()));
        return entries;
    }

    private void apply() {
        var profile = new EnchantmaxProfile();
        for (Star star : this.chart.stars()) {
            if (star.chosen()) profile.profile.add(new EnchantmentInstance(this.holders.get(star.id), star.goal()));
        }
        minecraft.player.playSound(EnchantifyClient.CONFIG.anvil_apply_sound ? SoundEvents.ANVIL_USE : SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
        minecraft.gui.setScreen(null);
        Enchantips.start_tooltips(this.item, profile);
    }
}
