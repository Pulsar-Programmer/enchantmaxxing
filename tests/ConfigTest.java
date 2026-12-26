import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;

import org.junit.jupiter.api.Test;
import net.nosam08.enchantmaxxing.config.*;

class ConfigTest {

    @Test
    void curseOrderOptionsHaveTranslationKeysAndColors() {
        assertEquals("option.enchantify.top", CurseOrderOptions.TOP.toString());
        assertEquals("option.enchantify.bottom", CurseOrderOptions.BOTTOM.toString());
        assertEquals("option.enchantify.off", CurseOrderOptions.OFF.toString());
        assertEquals("option.enchantify.random", CurseOrderOptions.RANDOM.toString());

        var colors = new HashSet<Integer>();
        for (var o : CurseOrderOptions.values()) {
            assertEquals(0, o.getColor() & 0xFF000000, o + " color is plain RGB");
            colors.add(o.getColor());
        }
        assertEquals(CurseOrderOptions.values().length, colors.size(), "each option has its own color");
    }

    @Test
    void defaults() {
        var c = new EnchantifyConfig();
        assertFalse(c.defaultX);
        assertTrue(c.toggle_max_level);
        assertFalse(c.is_static);
        assertFalse(c.force_combinable);
        assertFalse(c.do_afterfuse);
        assertFalse(c.anvil_apply_sound);
        assertEquals(MenuStyle.CLASSIC, c.menu_style, "X opens the classic menu until a player picks another");
        assertFalse(net.nosam08.enchantmaxxing.labs.LabsConfig.technical_graph);
        assertFalse(net.nosam08.enchantmaxxing.labs.LabsConfig.inline);
        assertFalse(net.nosam08.enchantmaxxing.labs.LabsConfig.autocheck);
        assertFalse(net.nosam08.enchantmaxxing.labs.LabsConfig.vivid);
        assertEquals(net.nosam08.enchantmaxxing.labs.GlintStyle.DEFAULT, net.nosam08.enchantmaxxing.labs.LabsConfig.glint);
        assertTrue(net.nosam08.enchantmaxxing.labs.LabsConfig.icon_buttons);
        assertTrue(c.enchant_tooltips);
        assertFalse(c.tooltip_name);
        assertTrue(c.tooltip_description);
        assertFalse(c.tooltip_max_level);
        assertTrue(c.tooltip_icon);
        assertEquals(CurseOrderOptions.BOTTOM, c.curse_order);
        assertEquals(0xFFA500, c.hoverColor.getRGB() & 0xFFFFFF);
    }
}
