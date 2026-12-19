import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.info.ViewerTarget;
import net.nosam08.enchantmaxxing.info.viewers.EmiBridge;
import net.nosam08.enchantmaxxing.info.viewers.JeiBridge;
import net.nosam08.enchantmaxxing.info.viewers.Reflect;
import net.nosam08.enchantmaxxing.info.viewers.ReiBridge;

/**
 * The recipe viewer hooks talk to EMI, JEI and REI only through reflection, so these tests stand in
 * for each viewer with small classes of the same shape (same method names, a hidden implementation
 * class behind a public interface where the real API has one). Strings stand in for item stacks.
 */
class RecipeViewerBridgeTest {

    // ---------- EMI ----------

    public static final class FakeEmiStack {
        private final Object item;
        public FakeEmiStack(Object item) { this.item = item; }
        public Object getItemStack() { return this.item; }
    }

    public interface FakeEmiIngredient {
        List<FakeEmiStack> getEmiStacks();
    }

    /** Package-private, like an implementation class: calls must go through the public interface. */
    static final class HiddenIngredient implements FakeEmiIngredient {
        private final List<FakeEmiStack> stacks;
        HiddenIngredient(List<FakeEmiStack> stacks) { this.stacks = stacks; }
        @Override public List<FakeEmiStack> getEmiStacks() { return this.stacks; }
    }

    public static final class FakeEmiInteraction {
        private final FakeEmiIngredient stack;
        public FakeEmiInteraction(FakeEmiIngredient stack) { this.stack = stack; }
        public FakeEmiIngredient getStack() { return this.stack; }
        public boolean isEmpty() { return this.stack == null || this.stack.getEmiStacks().isEmpty(); }
    }

    public static final class FakeEmiApi {
        static FakeEmiInteraction hovered;
        static Boolean lastIncludeStandard;
        public static FakeEmiInteraction getHoveredStack(boolean includeStandard) {
            lastIncludeStandard = includeStandard;
            return hovered;
        }
    }

    @Test
    void emiReadsEveryStackOfTheHoveredIngredient() {
        FakeEmiApi.hovered = new FakeEmiInteraction(new HiddenIngredient(List.of(
            new FakeEmiStack("book:sharpness_5"), new FakeEmiStack("book:smite_5"))));
        var emi = new EmiBridge(FakeEmiApi.class.getName());
        assertEquals(List.of("book:sharpness_5", "book:smite_5"), emi.hoveredStacks(null));
        assertEquals(Boolean.FALSE, FakeEmiApi.lastIncludeStandard, "vanilla slots are FTT's own job");
    }

    @Test
    void emiWithNothingHoveredGivesNothing() {
        var emi = new EmiBridge(FakeEmiApi.class.getName());
        FakeEmiApi.hovered = null;
        assertTrue(emi.hoveredStacks(null).isEmpty());
        FakeEmiApi.hovered = new FakeEmiInteraction(new HiddenIngredient(List.of()));
        assertTrue(emi.hoveredStacks(null).isEmpty());
    }

    @Test
    void emiMissingIsAClearError() {
        var emi = new EmiBridge("dev.emi.emi.api.NotThere");
        assertThrows(Reflect.BridgeException.class, () -> emi.hoveredStacks(null));
    }

    // ---------- REI ----------

    public static final class FakePoint {
        public final int x, y;
        public FakePoint(int x, int y) { this.x = x; this.y = y; }
    }

    public static final class FakePointHelper {
        public static FakePoint ofMouse() { return new FakePoint(40, 70); }
    }

    public static final class FakeEntryStack {
        private final Object value;
        public FakeEntryStack(Object value) { this.value = value; }
        public Object getValue() { return this.value; }
    }

    public interface FakeScreenRegistry {
        FakeEntryStack getFocusedStack(Object screen, FakePoint mouse);

        static FakeScreenRegistry getInstance() { return ReiImpl.INSTANCE; }
    }

    static final class ReiImpl implements FakeScreenRegistry {
        static final ReiImpl INSTANCE = new ReiImpl();
        Object lastScreen;
        FakePoint lastMouse;
        Object focused;
        @Override public FakeEntryStack getFocusedStack(Object screen, FakePoint mouse) {
            this.lastScreen = screen;
            this.lastMouse = mouse;
            return this.focused == null ? null : new FakeEntryStack(this.focused);
        }
    }

    @Test
    void reiAsksForTheFocusedEntryAtTheMouse() {
        ReiImpl.INSTANCE.focused = "book:mending";
        var rei = new ReiBridge(FakeScreenRegistry.class.getName(), FakePointHelper.class.getName());
        Object screen = new Object();
        assertEquals(List.of("book:mending"), rei.hoveredStacks(screen));
        assertSame(screen, ReiImpl.INSTANCE.lastScreen);
        assertEquals(40, ReiImpl.INSTANCE.lastMouse.x);
        assertEquals(70, ReiImpl.INSTANCE.lastMouse.y);
    }

    @Test
    void reiWithNothingFocusedGivesNothing() {
        ReiImpl.INSTANCE.focused = null;
        var rei = new ReiBridge(FakeScreenRegistry.class.getName(), FakePointHelper.class.getName());
        assertTrue(rei.hoveredStacks(new Object()).isEmpty());
        assertTrue(rei.hoveredStacks(null).isEmpty(), "no screen, nothing to ask");
    }

    // ---------- JEI ----------

    /** Stands in for Minecraft's Identifier: JEI's getPluginUid() returns one. */
    public static final class FakeId {
        public final String namespace, path;
        private FakeId(String namespace, String path) { this.namespace = namespace; this.path = path; }
        public static FakeId fromNamespaceAndPath(String namespace, String path) { return new FakeId(namespace, path); }
    }

    public interface FakeRuntime {}

    /** Same shape as JEI's IModPlugin: one abstract method, the rest default no-ops. */
    public interface FakeModPlugin {
        FakeId getPluginUid();
        default void registerItemSubtypes(Object registration) {}
        default void onRuntimeAvailable(FakeRuntime runtime) {}
        default void onRuntimeUnavailable() {}
        default String describe() { return "default ran"; }
    }

    public static final class FakeItemTypes {
        public static final Object ITEM_STACK = "item_stack_type";
    }

    public static final class FakeOverlay {
        Object hovered;
        Object askedType;
        public Object getIngredientUnderMouse(Object type) {
            this.askedType = type;
            return this.hovered;
        }
    }

    public static final class FakeRecipesGui {
        Object hovered;
        public Optional<Object> getIngredientUnderMouse(Object type) { return Optional.ofNullable(this.hovered); }
    }

    public static final class FakeJeiRuntime implements FakeRuntime {
        final FakeOverlay list = new FakeOverlay();
        final FakeOverlay bookmarks = new FakeOverlay();
        final FakeRecipesGui recipes = new FakeRecipesGui();
        public FakeOverlay getIngredientListOverlay() { return this.list; }
        public FakeOverlay getBookmarkOverlay() { return this.bookmarks; }
        public FakeRecipesGui getRecipesGui() { return this.recipes; }
    }

    private FakeModPlugin plugin;

    @AfterEach
    void unloadJei() {
        if (this.plugin != null) {
            this.plugin.onRuntimeUnavailable();
        }
    }

    @Test
    void jeiPluginNamesItselfWithJeisOwnIdType() {
        this.plugin = JeiBridge.createPlugin(FakeModPlugin.class);
        FakeId id = this.plugin.getPluginUid();
        assertEquals("enchantify", id.namespace);
        assertEquals("viewer_hotkey", id.path);
        assertSame(id, this.plugin.getPluginUid(), "the same id every time");
    }

    @Test
    void jeiPluginLetsOtherMethodsRunTheirDefaults() {
        this.plugin = JeiBridge.createPlugin(FakeModPlugin.class);
        assertDoesNotThrow(() -> this.plugin.registerItemSubtypes(new Object()));
        assertEquals("default ran", this.plugin.describe());
        assertNotNull(this.plugin.toString());
        assertEquals(this.plugin, this.plugin);
    }

    @Test
    void jeiKnowsNothingUntilTheRuntimeArrives() {
        this.plugin = JeiBridge.createPlugin(FakeModPlugin.class);
        var jei = new JeiBridge(FakeItemTypes.class.getName());
        assertTrue(jei.hoveredStacks(null).isEmpty());

        var runtime = new FakeJeiRuntime();
        runtime.list.hovered = "book:unbreaking_3";
        this.plugin.onRuntimeAvailable(runtime);
        assertEquals(List.of("book:unbreaking_3"), jei.hoveredStacks(null));
        assertEquals("item_stack_type", runtime.list.askedType, "asks for item stacks");

        this.plugin.onRuntimeUnavailable();
        assertTrue(jei.hoveredStacks(null).isEmpty(), "forgets the runtime when JEI unloads");
    }

    @Test
    void jeiChecksBookmarksAndRecipePagesToo() {
        this.plugin = JeiBridge.createPlugin(FakeModPlugin.class);
        var jei = new JeiBridge(FakeItemTypes.class.getName());
        var runtime = new FakeJeiRuntime();
        this.plugin.onRuntimeAvailable(runtime);

        runtime.bookmarks.hovered = "book:fortune_3";
        assertEquals(List.of("book:fortune_3"), jei.hoveredStacks(null));

        runtime.bookmarks.hovered = null;
        runtime.recipes.hovered = "book:looting_3";
        assertEquals(List.of("book:looting_3"), jei.hoveredStacks(null), "Optional results are unwrapped");

        runtime.recipes.hovered = null;
        assertTrue(jei.hoveredStacks(null).isEmpty());
    }

    public static final class HalfJeiRuntime implements FakeRuntime {
        final FakeOverlay bookmarks = new FakeOverlay();
        // No getIngredientListOverlay or getRecipesGui: as if JEI renamed them.
        public FakeOverlay getBookmarkOverlay() { return this.bookmarks; }
    }

    @Test
    void jeiOneMissingGetterDoesNotHideTheOthers() {
        this.plugin = JeiBridge.createPlugin(FakeModPlugin.class);
        var jei = new JeiBridge(FakeItemTypes.class.getName());
        var runtime = new HalfJeiRuntime();
        this.plugin.onRuntimeAvailable(runtime);

        runtime.bookmarks.hovered = "book:power_5";
        assertEquals(List.of("book:power_5"), jei.hoveredStacks(null));

        runtime.bookmarks.hovered = null;
        assertThrows(Reflect.BridgeException.class, () -> jei.hoveredStacks(null),
            "with nothing found, the API change is reported so it can be logged");
    }

    @Test
    void jeiPluginNeedsAnInterface() {
        assertThrows(IllegalArgumentException.class, () -> JeiBridge.createPlugin(ArrayList.class));
    }

    // ---------- Reflect ----------

    public static class Base {
        public String hello(String name) { return "hi " + name; }
        public int twice(int n) { return 2 * n; }
    }

    @Test
    void reflectMatchesByArgumentsAndBoxesPrimitives() {
        assertEquals("hi Divine", Reflect.call(new Base(), "hello", "Divine"));
        assertEquals(8, Reflect.call(new Base(), "twice", 4));
        assertThrows(Reflect.BridgeException.class, () -> Reflect.call(new Base(), "twice", "four"));
        assertThrows(Reflect.BridgeException.class, () -> Reflect.call(new Base(), "hello"));
        assertTrue(Reflect.has(new Base(), "hello", "x"));
        assertFalse(Reflect.has(new Base(), "nope"));
        assertNull(Reflect.call(null, "hello", "x"), "a null target gives null, not an error");
    }

    @Test
    void reflectUnwrapsOptionals() {
        assertEquals("x", Reflect.unwrap(Optional.of("x")));
        assertNull(Reflect.unwrap(Optional.empty()));
        assertEquals("y", Reflect.unwrap("y"));
    }

    // ---------- What the key opens ----------

    @Test
    void keyOpensGridPageOrPickList() {
        assertEquals(ViewerTarget.CATALOG, ViewerTarget.forCount(0));
        assertEquals(ViewerTarget.PAGE, ViewerTarget.forCount(1));
        assertEquals(ViewerTarget.PICKER, ViewerTarget.forCount(2));
        assertEquals(ViewerTarget.PICKER, ViewerTarget.forCount(7));
    }
}
