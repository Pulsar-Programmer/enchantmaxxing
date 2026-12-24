import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Build check only: loading each class makes Fabric apply FTT's mixins to it, or fail. */
class ScratchMixinTargetsTest {
    static Class<?> load(String name) throws Exception {
        return Class.forName(name, false, ScratchMixinTargetsTest.class.getClassLoader());
    }

    static boolean mixedIn(Class<?> c, String handler) {
        return Arrays.stream(c.getDeclaredMethods()).anyMatch(m -> m.getName().contains(handler));
    }

    @Test
    void mixinsApply() throws Exception {
        Mc.start();
        assertTrue(mixedIn(load("net.minecraft.world.inventory.AnvilMenu"), "onAnvil"));
        assertTrue(mixedIn(load("net.minecraft.world.inventory.AbstractContainerMenu"), "onSlotClick"));
        assertTrue(mixedIn(load("net.minecraft.world.inventory.GrindstoneMenu$4"), "onGrindOutputTaken"));
        assertTrue(mixedIn(load("net.minecraft.client.gui.screens.inventory.AbstractContainerScreen"),
                "enchantify$getHoveredSlot"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "net.nosam08.enchantmaxxing.emm.EnchantmaxMenu",
        "net.nosam08.enchantmaxxing.aom.AnvilMenu",
        "net.nosam08.enchantmaxxing.aom.graph.TaskGraphMenu",
        "net.nosam08.enchantmaxxing.EnchantifyClient"
    })
    void screensLink(String name) throws Exception {
        assertNotNull(load(name).getDeclaredMethods());
    }
}
