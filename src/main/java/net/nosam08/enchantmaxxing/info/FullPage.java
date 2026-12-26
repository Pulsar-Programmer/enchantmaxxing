package net.nosam08.enchantmaxxing.info;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Size;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** The regular page: everything known about the enchantment, spelled out. */
final class FullPage extends EnchantmentPage {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MOD_BLUE = 0xFF7A8CFF;
    private static final int GAP = 16;

    FullPage(Holder<Enchantment> enchantment, Consumer<Holder<Enchantment>> open) {
        super(enchantment, open);
    }

    @Override
    void fill(FlowLayout panel, int room) {
        panel.child(header());
        description(panel);

        var stats = section("enchantify.info.stats", stats());
        var clashes = section("enchantify.info.incompatible", clashes());
        // Side by side where both fit.
        stats.inflate(Size.zero());
        clashes.inflate(Size.zero());
        if (stats.width() + GAP + clashes.width() <= room) {
            clashes.margins(Insets.left(GAP));
            var both = ViewerScreen.row();
            both.verticalAlignment(VerticalAlignment.TOP);
            panel.child(both.child(stats).child(clashes));
        } else {
            panel.child(stats).child(clashes);
        }

        panel.child(section("enchantify.info.table_costs", tableCosts()));
        panel.child(section("enchantify.info.applies_to", items()));
    }

    /** The icon, with the name, id, mod and tags beside it. */
    private UIComponent header() {
        var text = ViewerScreen.column();
        text.child(UIComponents.label(EnchantmaxMenu.enchantment_text(this.enchantment, 0)).shadow(true));
        text.child(text(this.enchantment.getRegisteredName(), GRAY).margins(Insets.top(3)));
        text.child(text(EnchantmentFacts.modName(EnchantmentFacts.namespace(this.enchantment)), MOD_BLUE).margins(Insets.top(3)));

        var tags = ViewerScreen.row();
        for (var flag : EnchantmentFacts.flags(this.enchantment)) {
            var tag = ViewerScreen.row();
            tag.child(label(flag.key(), flag.color()));
            tag.padding(Insets.of(2, 1, 3, 3));
            tag.surface(Surface.outline(flag.color()));
            tag.margins(Insets.right(3));
            tags.child(tag);
        }
        tags.margins(Insets.top(4));
        text.child(tags);
        text.margins(Insets.left(8));

        var row = ViewerScreen.row();
        row.child(new EnchantmentSpriteComponent(this.enchantment, 48)).child(text);
        row.margins(Insets.bottom(4));
        return row;
    }

    /** Names on the left, values on the right. */
    private FlowLayout stats() {
        var e = this.enchantment;
        int max = e.value().getMaxLevel();
        int weight = e.value().definition().weight();
        var names = ViewerScreen.column();
        var values = ViewerScreen.column();
        values.margins(Insets.left(10));

        stat(names, values, "max_level", level(max));
        stat(names, values, "weight", weight + " (" + tr(EnchantmentFacts.rarityKey(weight)) + ")");
        stat(names, values, "anvil_cost", EnchantmentFacts.bookCostPerLevel(e) + " " + tr("enchantify.info.book")
            + " / " + e.value().getAnvilCost() + " " + tr("enchantify.info.item"));
        stat(names, values, "max_book_cost", Integer.toString(EnchantmentFacts.bookCost(e)));
        stat(names, values, "slots", String.join(", ", EnchantmentFacts.slots(e)));
        e.value().definition().primaryItems().ifPresent(primary ->
            stat(names, values, "primary_items", Integer.toString(primary.size())));

        var both = ViewerScreen.row();
        return both.child(names).child(values);
    }

    private static void stat(FlowLayout names, FlowLayout values, String key, String value) {
        names.child(label("enchantify.info." + key, GRAY).margins(Insets.bottom(2)));
        values.child(text(value, WHITE).margins(Insets.bottom(2)));
    }

    private FlowLayout clashes() {
        List<Holder<Enchantment>> clashes = EnchantmentFacts.incompatible(this.enchantment);
        if (clashes.isEmpty()) {
            return ViewerScreen.column().child(label("enchantify.info.none", GRAY));
        }
        return entries(clashes, 1, clashes.stream().mapToInt(EnchantmentEntry::widthFor).max().orElse(0));
    }

    /** "I 1–21, II 12–32, ...": the enchanting table levels that can give each level. */
    private FlowLayout tableCosts() {
        var value = this.enchantment.value();
        var costs = new ArrayList<String>();
        for (int level = 1; level <= value.getMaxLevel(); level++) {
            costs.add(level(level) + " " + value.getMinCost(level) + "–" + value.getMaxCost(level));
        }
        var lines = ViewerScreen.column();
        paragraph(lines, Component.literal(String.join(", ", costs)));
        return lines;
    }

    // ---------------------------------------------------------------- helpers

    private static FlowLayout section(String key, UIComponent content) {
        var section = ViewerScreen.column();
        section.child(UIComponents.label(Component.translatable(key))
            .color(Color.ofArgb(ViewerScreen.HEADING)).shadow(true).margins(Insets.of(6, 3, 0, 0)));
        return section.child(content);
    }

    private static UIComponent label(String key, int color) {
        return UIComponents.label(Component.translatable(key)).color(Color.ofArgb(color));
    }

    /** Vanilla's Roman numeral, or the plain number where it has none. */
    private static String level(int level) {
        String key = "enchantment.level." + level;
        return Language.getInstance().has(key) ? tr(key) : Integer.toString(level);
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
