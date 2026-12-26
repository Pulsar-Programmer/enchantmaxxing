import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import main.walksy.lib.api.config.value.WLKeyMapping;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.nosam08.enchantmaxxing.config.*;

class FttControlsTest {

    @BeforeAll
    static void registerKeybinds() throws ReflectiveOperationException {
        Mc.boot();
        // Fabric only registers keybinds while Minecraft exists but has not loaded its options yet.
        // Stand in an empty Minecraft for that moment, then put back what was there.
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        var instance = Minecraft.class.getDeclaredField("instance");
        instance.setAccessible(true);
        var before = instance.get(null);
        instance.set(null, unsafe.allocateInstance(Minecraft.class));
        try {
            FttControls.openMenu();
        } finally {
            instance.set(null, before);
        }
    }

    @Test
    void keybindsKeepTheirNamesAndDefaults() {
        // The names are the keys in options.txt: renaming one would lose players' bindings.
        assertKey(FttControls.openMenu(), "key.enchantify.opengui", InputConstants.KEY_X);
        assertKey(FttControls.ordering(), "key.enchantify.ordering", InputConstants.KEY_Y);
        assertKey(FttControls.graph(), "key.enchantify.graph", InputConstants.UNKNOWN.getValue());
        assertKey(FttControls.viewer(), "key.enchantify.viewer", InputConstants.KEY_I);
        assertKey(FttControls.trims(), "key.enchantify.trims", InputConstants.KEY_J);
    }

    private static void assertKey(KeyMapping key, String name, int defaultKey) {
        assertEquals(name, key.getName());
        assertEquals(defaultKey, key.getDefaultKey().getValue());
    }

    @Test
    void controlsCategoryListsEveryKeybind() {
        var controls = new EnchantifyConfigDefinition().define().categories().stream()
            .filter(c -> c.name().equals("Controls"))
            .findFirst().orElseThrow();

        var listed = controls.allOptions()
            .map(o -> ((WLKeyMapping) o.getValue()).name())
            .toList();
        assertEquals(List.of("key.enchantify.opengui", "key.enchantify.ordering", "key.enchantify.graph", "key.enchantify.viewer", "key.enchantify.trims"), listed);
    }
}
