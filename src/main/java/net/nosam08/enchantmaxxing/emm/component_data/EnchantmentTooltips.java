package net.nosam08.enchantmaxxing.emm.component_data;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.info.EnchantmentFacts;

/**
 * Builds the text lines of an enchantment button's tooltip (issue #84), following the Tooltips
 * settings. Descriptions come from {@link EnchantmentFacts#description}, which reads the
 * {@code enchantment.<namespace>.<path>.desc} lang key that the Enchantment Descriptions mod also uses,
 * so modded enchantments that ship one show it here and a resource pack can reword any of them.
 */
public final class EnchantmentTooltips {

    /** Widest a description line gets before it wraps, in GUI pixels. */
    public static final int DESCRIPTION_WIDTH = 180;

    private EnchantmentTooltips() {}

    /**
     * The tooltip lines for an enchantment button showing {@code level}. The name is always included
     * when the button shows an icon instead of its name. Returns an empty list when nothing is enabled.
     */
    public static List<Component> lines(EnchantifyConfig cfg, Holder<Enchantment> enchantment, int level, boolean iconButton) {
        List<Component> lines = new ArrayList<>();

        if (cfg.tooltip_name || iconButton) {
            lines.add(EnchantmaxMenu.enchantment_text(enchantment, level));
        }

        if (cfg.tooltip_description) {
            // Same lookup as the Enchantment Viewer page, so both always show the same text.
            Component description = EnchantmentFacts.description(enchantment);
            if (description != null) {
                for (String line : wrap(description.getString(), DESCRIPTION_WIDTH)) {
                    lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                }
            }
        }

        if (cfg.tooltip_max_level) {
            int max = enchantment.value().getMaxLevel();
            lines.add(Component.translatable("tooltip.enchantify.max_level",
                Component.translatable("enchantment.level." + max)).withStyle(ChatFormatting.DARK_GRAY));
        }

        return lines;
    }

    /** Splits text at spaces into lines no wider than {@code maxWidth}; a single over-long word gets its own line. */
    static List<String> wrap(String text, int maxWidth) {
        Font font = Minecraft.getInstance().font;
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.width(candidate) > maxWidth) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }
}
