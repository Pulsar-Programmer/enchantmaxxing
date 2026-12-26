import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentTooltips;

class EnchantmentTooltipsTest {

    private static Holder<Enchantment> sharpness;

    @BeforeAll
    static void setup() {
        var enchants = new Mc.Enchants();
        sharpness = enchants.add("sharpness", 1, 5);
        enchants.withEmptyTags();
    }

    @Test
    void descriptionKeyUsesCommunityConvention() {
        assertEquals("enchantment.minecraft.sharpness.desc", EnchantmentTooltips.descriptionKey(sharpness));
    }

    @Test
    void iconButtonAlwaysIncludesName() {
        var cfg = new EnchantifyConfig();
        cfg.tooltip_name = false;
        cfg.tooltip_description = false;
        cfg.tooltip_max_level = false;

        List<Component> lines = EnchantmentTooltips.lines(cfg, sharpness, 5, true);
        assertEquals(1, lines.size());
        assertFalse(lines.get(0).getString().isEmpty());
    }

    @Test
    void maxLevelLineIncludedWhenEnabled() {
        var cfg = new EnchantifyConfig();
        cfg.tooltip_name = false;
        cfg.tooltip_description = false;
        cfg.tooltip_max_level = true;

        List<Component> lines = EnchantmentTooltips.lines(cfg, sharpness, 0, false);
        assertEquals(1, lines.size());
    }

    @Test
    void returnsEmptyWhenNothingEnabled() {
        var cfg = new EnchantifyConfig();
        cfg.tooltip_name = false;
        cfg.tooltip_description = false;
        cfg.tooltip_max_level = false;

        assertTrue(EnchantmentTooltips.lines(cfg, sharpness, 0, false).isEmpty());
    }
}
