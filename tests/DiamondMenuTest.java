import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

import org.junit.jupiter.api.*;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.afterfuse.Afterfuse;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentButton;
import net.nosam08.enchantmaxxing.emm.diamond.DiamondMenu;
import net.nosam08.enchantmaxxing.emm.diamond.DiamondMenuAfterfuse;
import net.nosam08.enchantmaxxing.emm.ds.*;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.*;

/** The Diamond menus, on the enchantments of {@link AfterfuseMenuTest}: the chain d-a-b-c-e. */
class DiamondMenuTest {

    private static final int SIZE = 36;

    private EnchantifyConfig configBefore;
    private boolean iconsBefore;

    /** The menus only open up their layout to subclasses. */
    private interface Opened {
        ParentUIComponent root();
        void lay();
    }

    private static class Plain extends DiamondMenu implements Opened {
        Plain(ArrayList<BucketGroup> groups) {
            super(new ItemStack(Items.DIAMOND_SWORD), groups);
            lay();
        }
        @Override public ParentUIComponent root() { return uiRoot; }
        @Override public void lay() { width = 800; height = 400; init(); tick(); init(); }
        @Override public void animate_button(EnchantmentButton button) { button.select(); }
    }

    private static class Fused extends DiamondMenuAfterfuse implements Opened {
        Fused(EnchantmaxBuilder.AfterfusePlan plan) {
            super(new ItemStack(Items.DIAMOND_SWORD), plan);
            lay();
        }
        @Override public ParentUIComponent root() { return uiRoot; }
        @Override public void lay() { width = 800; height = 400; init(); tick(); init(); }
        @Override public void animate_button(EnchantmentButton button) { button.select(); }
    }

    @BeforeAll
    static void joinWorld() throws ReflectiveOperationException {
        AfterfuseMenuTest.joinWorld();
    }

    @AfterAll
    static void leaveWorld() throws ReflectiveOperationException {
        AfterfuseMenuTest.leaveWorld();
    }

    @BeforeEach
    void levelMode() {
        configBefore = EnchantifyClient.CONFIG;
        iconsBefore = LabsConfig.icon_buttons;
        EnchantifyClient.CONFIG = new EnchantifyConfig();
        EnchantifyClient.CONFIG.toggle_max_level = false;
        LabsConfig.icon_buttons = false;
    }

    @AfterEach
    void restoreConfig() {
        EnchantifyClient.CONFIG = configBefore;
        LabsConfig.icon_buttons = iconsBefore;
    }

    /** One group: a and c together, or b. */
    private static Plain plain() {
        var group = new BucketGroup();
        for (var names : List.of(List.of("a", "c"), List.of("b"))) {
            var bucket = new ArrayList<Enchantment>();
            for (String name : names) bucket.add(AfterfuseMenuTest.enchants.ref(name).value());
            group.inner.add(new Bucket(bucket));
        }
        return new Plain(new ArrayList<>(List.of(group)));
    }

    private static Fused fused() {
        var registry = AfterfuseMenuTest.enchants.registry;
        Set<String> clashes = Set.of("da", "ad", "ab", "ba", "bc", "cb", "ce", "ec");
        BiPredicate<Enchantment, Enchantment> incompatible =
            (x, y) -> clashes.contains(registry.getKey(x).getPath() + registry.getKey(y).getPath());
        var groups = Afterfuse.plan(registry.stream().toList(), incompatible, java.util.Comparator.comparingInt(registry::getId));
        return new Fused(new EnchantmaxBuilder.AfterfusePlan(groups, incompatible));
    }

    private static List<EnchantmentButton> buttons(Opened menu) {
        List<EnchantmentButton> out = new ArrayList<>();
        collect(menu.root(), out);
        return out;
    }

    private static void collect(UIComponent node, List<EnchantmentButton> out) {
        if (node instanceof EnchantmentButton button) out.add(button);
        if (node instanceof ParentUIComponent parent) parent.children().forEach(c -> collect(c, out));
    }

    private static EnchantmentButton button(Opened menu, String name) {
        return buttons(menu).stream().filter(b -> b.enchantment.getRegisteredName().equals("minecraft:" + name)).findFirst().orElseThrow();
    }

    private static ParentUIComponent levels(EnchantmentButton button) {
        return (ParentUIComponent) button.parent().children().get(1);
    }

    @Test
    void theDiamondStaysWhileItsRibbonShowsTheLevels() {
        for (Opened menu : List.of(plain(), fused())) {
            var a = button(menu, "a");
            assertTrue(a.width() > SIZE, "the name is on the ribbon");
            a.onPress();
            relayout(menu);
            assertEquals(SIZE, a.width());
            assertEquals(SIZE, a.height());
            assertTrue(levels(a).width() > 0);
            assertTrue(levels(a).x() >= a.x() + a.width());
            var slot = a.parent().parent();
            assertTrue(levels(a).x() + levels(a).width() <= slot.x() + slot.width(), "the level row must fit its cell");
        }
    }

    private static void relayout(Opened menu) {
        menu.root().inflate(Size.of(800, 400));
        menu.root().moveTo(0, 0);
    }

    @Test
    void pickingALevelClosesTheRibbon() {
        for (Opened menu : List.of(plain(), fused())) {
            var a = button(menu, "a");
            a.onPress();
            ((ButtonComponent) levels(a).children().get(2)).onPress();
            relayout(menu);
            assertTrue(a.enchanted && a.active());
            assertEquals(2, a.level);
            assertEquals(0, levels(a).width());
        }
    }

    @Test
    void toggleMaxLevelSwapsRivals() {
        EnchantifyClient.CONFIG.toggle_max_level = true;
        for (Opened menu : List.of(plain(), fused())) {
            button(menu, "a").onPress();
            assertTrue(button(menu, "a").enchanted && button(menu, "a").level == 3);
            button(menu, "b").onPress();
            assertFalse(button(menu, "a").enchanted);
            assertTrue(button(menu, "b").enchanted);
            button(menu, "b").onPress();
            assertFalse(button(menu, "b").enchanted);
        }
    }

    @Test
    void rowsOfDiamondsNeverOverlap() {
        for (boolean toggle : new boolean[] { true, false }) {
            EnchantifyClient.CONFIG.toggle_max_level = toggle;
            for (Opened menu : List.of(plain(), fused())) {
                var all = buttons(menu);
                for (var x : all) for (var y : all) {
                    if (x == y) continue;
                    assertTrue(x.x() + x.width() <= y.x() || y.x() + y.width() <= x.x()
                        || x.y() + x.height() <= y.y() || y.y() + y.height() <= x.y());
                }
            }
        }
    }

    @Test
    void theEmptyCornersDoNotCount() {
        var a = button(plain(), "a");
        assertFalse(a.isInBoundingBox(a.x() + 1, a.y() + 1));
        assertFalse(a.isInBoundingBox(a.x() + a.width() - 2, a.y() + 1));
        assertTrue(a.isInBoundingBox(a.x() + SIZE / 2.0, a.y() + SIZE / 2.0));
        assertTrue(a.isInBoundingBox(a.x() + a.width() - 2, a.y() + SIZE / 2.0), "the ribbon counts");
    }
}
