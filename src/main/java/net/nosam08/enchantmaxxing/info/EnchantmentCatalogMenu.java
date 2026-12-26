package net.nosam08.enchantmaxxing.info;

import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.ScaledContainer;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;

/** The Enchantment Viewer: every enchantment in the world, under the mod that adds it. */
public class EnchantmentCatalogMenu extends ViewerScreen {

    /** The window width the columns were counted for. */
    private int filledWidth;

    public EnchantmentCatalogMenu(@Nullable Screen parent) {
        super(Component.translatable("key.enchantify.viewer"), parent);
    }

    /** Counts the columns again if the window was resized. */
    @Override
    protected void init() {
        if (this.uiRoot != null && this.filledWidth != this.width) {
            var panel = this.uiRoot.child().child();
            panel.clearChildren();
            this.fill(panel);
        }
        super.init();
    }

    @Override
    protected void fill(FlowLayout panel) {
        this.filledWidth = this.width;
        var groups = EnchantmentFacts.byMod();

        int room = (int) (this.width / ScaledContainer.compactRatio()) - 2 * (MARGIN + PADDING);
        int widest = groups.values().stream().flatMap(List::stream).mapToInt(EnchantmentEntry::widthFor).max().orElse(1);
        int columns = Math.max(1, room / widest);

        groups.forEach((mod, enchantments) -> {
            // With one mod there is nothing to tell apart.
            if (groups.size() > 1) {
                panel.child(UIComponents.label(Component.literal(EnchantmentFacts.modName(mod)))
                    .color(Color.ofArgb(0xFFA0A0A0)).margins(Insets.of(4, 2, 2, 0)));
            }
            grid(panel, enchantments, columns, widest);
        });
    }

    /** Adds the enchantments in rows of {@code columns}, alphabetically. */
    private void grid(FlowLayout panel, List<Holder<Enchantment>> enchantments, int columns, int width) {
        var sorted = enchantments.stream().sorted(Comparator.comparing(e -> e.value().description().getString())).toList();
        for (int i = 0; i < sorted.size(); i += columns) {
            var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
            for (var enchantment : sorted.subList(i, Math.min(i + columns, sorted.size()))) {
                row.child(new EnchantmentEntry(enchantment, width, () -> this.open(enchantment)));
            }
            panel.child(row);
        }
    }
}
