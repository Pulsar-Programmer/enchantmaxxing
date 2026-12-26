package net.nosam08.enchantmaxxing.emm.component_data;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;

/**
 * Builds the text lines of an enchantment button's tooltip (issue #84), following the Tooltips
 * settings. Descriptions come from the {@code enchantment.<namespace>.<path>.desc} lang key, the same
 * key the Enchantment Descriptions mod uses, so modded enchantments that ship one show it here and a
 * resource pack can reword any of them.
 */
public final class EnchantmentTooltips {

    /** Widest a description line gets before it wraps, in GUI pixels. */
    public static final int DESCRIPTION_WIDTH = 180;

    private EnchantmentTooltips() {}

    /** The lang key holding the enchantment's description, e.g. {@code enchantment.minecraft.sharpness.desc}. */
    public static String descriptionKey(Holder<Enchantment> enchantment) {
        String id = enchantment.getRegisteredName();
        int colon = id.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : id.substring(0, colon);
        String path = colon < 0 ? id : id.substring(colon + 1);
        return "enchantment." + namespace + "." + path.replace('/', '.') + ".desc";
    }

    /**
     * The tooltip lines for an enchantment button showing {@code level}. The name is always included
     * when the button shows an icon instead of its name. Returns an empty list when nothing is enabled.
     */
    public static List<Component> lines(EnchantifyConfig cfg, Holder<Enchantment> enchantment, int level, boolean iconButton) {
        List<Component> lines = new ArrayList<>();

        if (cfg.tooltip_name || iconButton) {
            lines.add(EnchantmaxMenu.enchantment_text(enchantment, level));
        }

        Component description = description(cfg, enchantment);
        if (description != null) {
            for (String line : wrap(description.getString(), DESCRIPTION_WIDTH)) {
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            }
        }

        Component maxLevel = maxLevel(cfg, enchantment);
        if (maxLevel != null) lines.add(maxLevel.copy().withStyle(ChatFormatting.DARK_GRAY));

        return lines;
    }

    /** What the enchantment does, or {@code null} if it has no description or the settings hide them. */
    @Nullable
    public static Component description(EnchantifyConfig cfg, Holder<Enchantment> enchantment) {
        String key = descriptionKey(enchantment);
        return cfg.enchant_tooltips && cfg.tooltip_description && Language.getInstance().has(key) ? Component.translatable(key) : null;
    }

    /** The enchantment's highest level, or {@code null} if the settings hide it. */
    @Nullable
    public static Component maxLevel(EnchantifyConfig cfg, Holder<Enchantment> enchantment) {
        if (!cfg.enchant_tooltips || !cfg.tooltip_max_level) return null;
        return Component.translatable("tooltip.enchantify.max_level",
            Component.translatable("enchantment.level." + enchantment.value().getMaxLevel()));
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
