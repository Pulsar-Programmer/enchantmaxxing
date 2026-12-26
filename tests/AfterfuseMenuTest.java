import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenuAfterfuse;
import net.nosam08.enchantmaxxing.emm.afterfuse.Afterfuse;
import net.nosam08.enchantmaxxing.emm.component_data.*;
import net.nosam08.enchantmaxxing.ui.*;

/** The Afterfuse menu itself, built on the chain d-a-b-c-e, which no column order can draw without a split. */
class AfterfuseMenuTest {

    private static Object realMinecraft;
    private static Mc.Enchants enchants;

    private boolean toggleBefore;
    private Menu menu;

    private static class Menu extends EnchantmaxMenuAfterfuse {
        Menu(EnchantmaxBuilder.AfterfusePlan plan, int width, int height) {
            super(new ItemStack(Items.DIAMOND_SWORD), plan);
            this.width = width;
            this.height = height;
            this.init();
            this.tick();
            this.init(); // Lays out again with the widths tick() gave the groups.
        }

        @Override
        public void animate_button(EnchantmentButton button) {
            button.select(); // No player to play the sound to.
        }

        <T extends UIComponent> List<T> all(Class<T> type) {
            List<T> out = new ArrayList<>();
            collect(uiRoot, type, out);
            return out;
        }

        private static <T> void collect(UIComponent node, Class<T> type, List<T> out) {
            if (type.isInstance(node)) out.add(type.cast(node));
            if (node instanceof ParentUIComponent parent) parent.children().forEach(c -> collect(c, type, out));
        }

        List<AfterfuseButton> buttons(String name) {
            return all(AfterfuseButton.class).stream()
                .filter(b -> b.enchantment.getRegisteredName().equals("minecraft:" + name)).toList();
        }

        void relayout() {
            this.init();
        }
    }

    private static void set(Class<?> owner, String field, Object target, Object value) throws ReflectiveOperationException {
        var f = owner.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    /** Stands in just enough of a joined client: a font six pixels a letter, and the enchantment registry. */
    @BeforeAll
    static void joinWorld() throws ReflectiveOperationException {
        enchants = new Mc.Enchants();
        enchants.add("a", 1, 3, "d", "b");
        enchants.add("b", 1, 3, "a", "c");
        enchants.add("c", 1, 3, "b", "e");
        enchants.add("d", 1, 3, "a");
        enchants.add("e", 1, 3, "c");
        enchants.withEmptyTags();

        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) f.get(null);

        var font = unsafe.allocateInstance(Font.class);
        set(Font.class, "splitter", font, new StringSplitter((codepoint, style) -> 6));
        var connection = unsafe.allocateInstance(ClientPacketListener.class);
        set(ClientPacketListener.class, "registryAccess", connection,
            new RegistryAccess.ImmutableRegistryAccess(Map.of(Registries.ENCHANTMENT, enchants.registry)).freeze());
        var player = unsafe.allocateInstance(LocalPlayer.class);
        set(LocalPlayer.class, "connection", player, connection);
        var client = unsafe.allocateInstance(Minecraft.class);
        set(Minecraft.class, "font", client, font);
        set(Minecraft.class, "player", client, player);

        var instance = Minecraft.class.getDeclaredField("instance");
        instance.setAccessible(true);
        realMinecraft = instance.get(null);
        instance.set(null, client);
    }

    @AfterAll
    static void leaveWorld() throws ReflectiveOperationException {
        set(Minecraft.class, "instance", null, realMinecraft);
    }

    @BeforeEach
    void levelMode() {
        toggleBefore = EnchantifyClient.CONFIG.toggle_max_level;
        EnchantifyClient.CONFIG.toggle_max_level = false;
        menu = open(800, 400);
    }

    @AfterEach
    void restoreConfig() {
        EnchantifyClient.CONFIG.toggle_max_level = toggleBefore;
    }

    private static Menu open(int width, int height) {
        List<Enchantment> items = enchants.registry.stream().toList();
        Set<String> clashes = Set.of("da", "ab", "bc", "ce");
        java.util.function.BiPredicate<Enchantment, Enchantment> incompatible = (x, y) -> {
            String xy = enchants.registry.getKey(x).getPath() + enchants.registry.getKey(y).getPath();
            return clashes.contains(xy) || clashes.contains(new StringBuilder(xy).reverse().toString());
        };
        var groups = Afterfuse.plan(items, incompatible, java.util.Comparator.comparingInt(enchants.registry::getId));
        return new Menu(new EnchantmaxBuilder.AfterfusePlan(groups, incompatible), width, height);
    }

    private String split() {
        for (String name : List.of("a", "b", "c", "d", "e")) if (menu.buttons(name).size() > 1) return name;
        return fail("nothing was split");
    }

    private static ParentUIComponent levels(EnchantmentButton button) {
        return (ParentUIComponent) button.parent().children().get(1);
    }

    @Test
    void everyCopyShowsTheLevelSelector() {
        var copies = menu.buttons(split());
        copies.get(1).onPress();
        menu.relayout();
        for (var copy : copies) {
            assertEquals(0, copy.width());
            assertTrue(levels(copy).width() > 0);
            var cell = copy.parent().parent();
            assertTrue(levels(copy).width() <= cell.width(), "the level row must fit its cell");
        }
    }

    @Test
    void pickingOnAnyCopyPicksThemAllAndClosesTheSelectors() {
        String name = split();
        for (int from = 0; from < 2; from++) {
            var copies = menu.buttons(name);
            copies.get(from).onPress();
            ((ButtonComponent) levels(copies.get(from)).children().get(from + 2)).onPress();
            menu.relayout();
            for (var copy : copies) {
                assertTrue(copy.enchanted);
                assertEquals(from + 2, copy.level);
                assertTrue(copy.active());
                assertTrue(copy.width() > 0);
                assertEquals(0, levels(copy).width());
            }
        }
    }

    @Test
    void openingAnotherEnchantmentClosesEveryCopy() {
        String name = split();
        menu.buttons(name).get(0).onPress();
        for (String other : List.of("a", "b", "c", "d", "e")) {
            if (other.equals(name)) continue;
            menu.buttons(other).get(0).onPress();
            break;
        }
        menu.relayout();
        for (var copy : menu.buttons(name)) assertEquals(0, levels(copy).width());
    }

    @Test
    void maxOnClickTogglesEveryCopyAndSwapsConflictsOut() {
        EnchantifyClient.CONFIG.toggle_max_level = true;
        menu = open(800, 400);
        menu.buttons("a").get(0).onPress();
        assertTrue(menu.buttons("a").stream().allMatch(b -> b.enchanted && b.level == 3));
        var last = menu.buttons("b").get(menu.buttons("b").size() - 1);
        last.onPress();
        assertTrue(menu.buttons("a").stream().noneMatch(b -> b.enchanted));
        assertTrue(menu.buttons("b").stream().allMatch(b -> b.enchanted));
        last.onPress();
        assertTrue(menu.buttons("b").stream().noneMatch(b -> b.enchanted));
    }

    @Test
    void sidewaysSwipeMovesTheGroupWithoutShift() throws ReflectiveOperationException {
        menu = open(200, 400);
        var group = menu.all(BucketGroupScroller.class).get(0);
        assertTrue(group.canScroll());
        assertTrue(menu.mouseScrolled(group.x() + 5, group.y() + 5, -1, 0));
        var offset = ScrollContainer.class.getDeclaredField("scrollOffset");
        offset.setAccessible(true);
        assertTrue(offset.getDouble(group) > 0);
    }
}
