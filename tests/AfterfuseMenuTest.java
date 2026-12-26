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
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.CurseOrderOptions;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenuAfterfuse;
import net.nosam08.enchantmaxxing.emm.afterfuse.Afterfuse;
import net.nosam08.enchantmaxxing.emm.component_data.*;
import net.nosam08.enchantmaxxing.emm.ds.*;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.*;

/** The Afterfuse menu itself, built on the chain d-a-b-c-e, which no column order can draw without a split. */
class AfterfuseMenuTest {

    private static Object realMinecraft;
    private static Mc.Enchants enchants;

    private EnchantifyConfig configBefore;
    private boolean iconsBefore;
    private Menu menu;

    private static class Menu extends EnchantmaxMenuAfterfuse {
        Menu(ItemStack item, EnchantmaxBuilder.AfterfusePlan plan, int width, int height) {
            super(item, plan);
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
        var player = unsafe.allocateInstance(LocalPlayer.class);
        set(LocalPlayer.class, "connection", player, connection);
        var client = unsafe.allocateInstance(Minecraft.class);
        set(Minecraft.class, "font", client, font);
        set(Minecraft.class, "player", client, player);
        set(Minecraft.class, "resourceManager", client, new ReloadableResourceManager(PackType.CLIENT_RESOURCES));

        var instance = Minecraft.class.getDeclaredField("instance");
        instance.setAccessible(true);
        realMinecraft = instance.get(null);
        instance.set(null, client);
        useRegistry();
    }

    /** Has the client see {@link #enchants}. */
    private static void useRegistry() throws ReflectiveOperationException {
        set(ClientPacketListener.class, "registryAccess", Minecraft.getInstance().getConnection(),
            new RegistryAccess.ImmutableRegistryAccess(Map.of(Registries.ENCHANTMENT, enchants.registry)).freeze());
    }

    @AfterAll
    static void leaveWorld() throws ReflectiveOperationException {
        set(Minecraft.class, "instance", null, realMinecraft);
    }

    @BeforeEach
    void levelMode() {
        configBefore = EnchantifyClient.CONFIG;
        iconsBefore = LabsConfig.icon_buttons;
        EnchantifyClient.CONFIG = new EnchantifyConfig();
        EnchantifyClient.CONFIG.toggle_max_level = false;
        menu = open(800, 400);
    }

    @AfterEach
    void restoreConfig() {
        EnchantifyClient.CONFIG = configBefore;
        LabsConfig.icon_buttons = iconsBefore;
    }

    private static Menu open(int width, int height) {
        return open(new ItemStack(Items.DIAMOND_SWORD), width, height);
    }

    /** The menu for a sword that already has one enchantment. */
    private static Menu open(String name, int level) {
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchants.ref(name), level);
        return open(sword, 800, 400);
    }

    private static Menu open(ItemStack item, int width, int height) {
        Set<String> clashes = Set.of("da", "ab", "bc", "ce");
        java.util.function.BiPredicate<Enchantment, Enchantment> incompatible = (x, y) -> {
            String xy = enchants.registry.getKey(x).getPath() + enchants.registry.getKey(y).getPath();
            return clashes.contains(xy) || clashes.contains(new StringBuilder(xy).reverse().toString());
        };
        return open(item, incompatible, width, height);
    }

    private static Menu open(ItemStack item, java.util.function.BiPredicate<Enchantment, Enchantment> incompatible, int width, int height) {
        List<Enchantment> items = enchants.registry.stream().toList();
        var groups = Afterfuse.plan(items, incompatible, java.util.Comparator.comparingInt(enchants.registry::getId));
        return new Menu(item, new EnchantmaxBuilder.AfterfusePlan(groups, incompatible), width, height);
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

    /** A group too big to list (81 combinations): alternatives sit side by side on one row, never stacked. */
    @Test
    void hugeGroupsPutAlternativesSideBySide() {
        EnchantifyClient.CONFIG.toggle_max_level = true;
        var many = new Mc.Enchants();
        for (int i = 0; i < 9; i++) many.add("a" + i, 1, 1);
        for (int i = 0; i < 9; i++) many.add("b" + i, 1, 1);
        many.add("x", 1, 1);
        many.withEmptyTags();
        java.util.function.BiPredicate<Enchantment, Enchantment> clash = (p, q) -> {
            String a = many.registry.getKey(p).getPath(), b = many.registry.getKey(q).getPath();
            return !a.equals(b) && (a.charAt(0) == b.charAt(0) || a.equals("x") || b.equals("x"));
        };
        var before = enchants;
        try {
            enchants = many;
            useRegistry();
            menu = open(new ItemStack(Items.DIAMOND_SWORD), clash, 400, 400);
            for (String kind : List.of("a", "b")) {
                var row = new ArrayList<AfterfuseButton>();
                for (int i = 0; i < 9; i++) {
                    assertEquals(1, menu.buttons(kind + i).size());
                    row.add(menu.buttons(kind + i).get(0));
                }
                for (int i = 1; i < 9; i++) {
                    assertEquals(row.get(0).y(), row.get(i).y());
                    assertTrue(row.get(i - 1).x() + row.get(i - 1).width() <= row.get(i).x());
                }
            }
            menu.buttons("a3").get(0).onPress();
            menu.buttons("b5").get(0).onPress();
            menu.buttons("a7").get(0).onPress();
            assertEquals(List.of("minecraft:a7", "minecraft:b5"), menu.all(AfterfuseButton.class).stream()
                .filter(b -> b.enchanted).map(b -> b.enchantment.getRegisteredName()).sorted().toList());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            enchants = before;
            assertDoesNotThrow(AfterfuseMenuTest::useRegistry);
        }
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

    @Test
    void maxOnClickGoesBackToTheLevelTheItemHas() {
        EnchantifyClient.CONFIG.toggle_max_level = true;
        String name = split();
        menu = open(name, 2);
        var copies = menu.buttons(name);
        copies.get(1).onPress();
        for (var copy : copies) assertTrue(copy.enchanted && copy.level == 3);
        copies.get(0).onPress();
        for (var copy : copies) assertTrue(!copy.enchanted && copy.level == 2);
    }

    @Test
    void anEnchantmentAboveItsMaxFitsAndIgnoresClicks() {
        for (boolean icons : new boolean[] { true, false }) {
            LabsConfig.icon_buttons = icons;
            for (boolean toggle : new boolean[] { true, false }) {
                EnchantifyClient.CONFIG.toggle_max_level = toggle;
                menu = open("a", 10);
                for (var button : menu.buttons("a")) button.onPress();
                menu.relayout();
                for (var button : menu.buttons("a")) {
                    assertTrue(button.width() + 6 >= EnchantmentButton.widthFor(button.enchantment, 10));
                    assertEquals(20, button.height(), "the name must stay on one line");
                    assertFalse(button.enchanted);
                }
            }
        }
    }

    @Test
    void theTooltipNamesWhatAPickReplaces() {
        LabsConfig.icon_buttons = false;
        EnchantifyClient.CONFIG.tooltip_description = false;
        EnchantifyClient.CONFIG.toggle_max_level = true;
        menu = open(800, 400);
        var b = menu.buttons("b").get(0);
        assertNull(b.tooltip());
        menu.buttons("a").get(0).onPress();
        assertEquals(1, b.tooltip().size());
        EnchantifyClient.CONFIG.enchant_tooltips = false;
        assertNull(b.tooltip());
    }

    @Test
    void curseOrderMovesCursesInsideAGroup() throws ReflectiveOperationException {
        var bindTags = Holder.Reference.class.getDeclaredMethod("bindTags", java.util.Collection.class);
        bindTags.setAccessible(true);
        for (String curse : List.of("a", "b", "c", "d", "e")) {
            var holder = enchants.ref(curse);
            bindTags.invoke(holder, List.of(EnchantmentTags.CURSE));
            try {
                EnchantifyClient.CONFIG.curse_order = CurseOrderOptions.TOP;
                menu = open(800, 400);
                int top = menu.all(AfterfuseButton.class).stream().mapToInt(UIComponent::y).min().orElseThrow();
                assertTrue(menu.buttons(curse).stream().anyMatch(b -> b.y() == top), curse);
                EnchantifyClient.CONFIG.curse_order = CurseOrderOptions.BOTTOM;
                menu = open(800, 400);
                int bottom = menu.all(AfterfuseButton.class).stream().mapToInt(UIComponent::y).max().orElseThrow();
                assertTrue(menu.buttons(curse).stream().anyMatch(b -> b.y() == bottom), curse);
            } finally {
                bindTags.invoke(holder, List.of());
            }
        }
    }

    /** The normal menu: leaving a bucket with two picks used to throw ConcurrentModificationException. */
    @Test
    void normalMenuDropsEveryPickOfTheOldBucket() {
        EnchantifyClient.CONFIG.toggle_max_level = true;
        var group = new BucketGroup();
        group.inner.add(new Bucket(new ArrayList<>(List.of(enchants.ref("a").value(), enchants.ref("c").value()))));
        group.inner.add(new Bucket(new ArrayList<>(List.of(enchants.ref("b").value()))));
        var normal = new EnchantmaxMenu(new ItemStack(Items.DIAMOND_SWORD), new ArrayList<>(List.of(group))) {
            @Override
            public void animate_button(EnchantmentButton button) {
                button.select();
            }
        };
        List<EnchantmentButton> buttons = new ArrayList<>();
        for (var row : normal.buttons()) Menu.collect(row, EnchantmentButton.class, buttons);
        for (var button : buttons) button.onPress();
        assertEquals(List.of(false, false, true), buttons.stream().map(b -> b.enchanted).toList());
    }
}
