package net.nosam08.enchantmaxxing.info.viewers;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI hands its runtime only to plugins, so {@link JeiViewerPlugin} (JEI's {@code jei_mod_plugin}
 * entrypoint) passes it here. JEI only loads that plugin when it is installed, so without JEI the
 * runtime stays null and nothing is asked.
 *
 * <p>With the runtime, the hovered stack comes from the ingredient list, the bookmarks and the recipe
 * screen, each through {@code getIngredientUnderMouse(VanillaTypes.ITEM_STACK)}.
 */
public final class JeiBridge implements RecipeViewerBridge {

    public static final String MOD_ID = "jei";
    static final String ITEM_TYPES = "mezz.jei.api.constants.VanillaTypes";

    /** JEI's runtime while a world is loaded; null before JEI is ready and after it unloads. */
    private static volatile Object runtime;

    private final String itemTypes;

    public JeiBridge() {
        this(ITEM_TYPES);
    }

    /** For tests: reads {@code ITEM_STACK} from another class with the same shape. */
    public JeiBridge(String itemTypesClass) {
        this.itemTypes = itemTypesClass;
    }

    /** Called by {@link JeiViewerPlugin} when JEI's runtime arrives (a world loads) and with null when it leaves. */
    public static void setRuntime(Object value) {
        runtime = value;
    }

    @Override
    public String name() {
        return "JEI";
    }

    @Override
    public List<Object> hoveredStacks(Object screen) {
        List<Object> out = new ArrayList<>();
        Object jei = runtime;
        if (jei == null) {
            return out;
        }
        Object itemType = Reflect.staticField(this.itemTypes, "ITEM_STACK");
        // Each place is asked on its own, so one renamed getter doesn't hide the others.
        RuntimeException first = null;
        for (String getter : new String[] {"getIngredientListOverlay", "getBookmarkOverlay", "getRecipesGui"}) {
            try {
                Object place = Reflect.call(jei, getter);
                Object stack = Reflect.unwrap(Reflect.call(place, "getIngredientUnderMouse", itemType));
                if (stack != null) {
                    out.add(stack);
                    return out;
                }
            } catch (RuntimeException e) {
                if (first == null) {
                    first = e;
                }
            }
        }
        if (first != null) {
            throw first;
        }
        return out;
    }
}
