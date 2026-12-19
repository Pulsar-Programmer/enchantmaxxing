package net.nosam08.enchantmaxxing.info.viewers;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/**
 * JEI hands its runtime only to plugins, so FTT registers one under JEI's {@code jei_mod_plugin}
 * entrypoint. To avoid building against JEI, that plugin is a {@link Proxy} of whatever
 * {@code IModPlugin} interface JEI asks for, made by {@link ViewerPluginAdapter}. JEI only asks when it
 * is installed, so without JEI none of this ever runs.
 *
 * <p>With the runtime, the hovered stack comes from the ingredient list, the bookmarks and the recipe
 * screen, each through {@code getIngredientUnderMouse(VanillaTypes.ITEM_STACK)}.
 */
public final class JeiBridge implements RecipeViewerBridge {

    public static final String MOD_ID = "jei";
    static final String ITEM_TYPES = "mezz.jei.api.constants.VanillaTypes";
    /** The plugin id JEI shows for FTT. */
    static final String PLUGIN_NAMESPACE = "enchantify";
    static final String PLUGIN_PATH = "viewer_hotkey";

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

    static Object runtime() {
        return runtime;
    }

    static void setRuntime(Object value) {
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

    /**
     * Makes FTT's JEI plugin: an instance of JEI's own {@code IModPlugin} type. It answers
     * {@code getPluginUid()} with FTT's id (built with the return type's {@code fromNamespaceAndPath}),
     * keeps the runtime from {@code onRuntimeAvailable}, drops it in {@code onRuntimeUnavailable}, and
     * lets every other method run JEI's own default, which does nothing.
     */
    public static <T> T createPlugin(Class<T> pluginType) {
        if (!pluginType.isInterface()) {
            throw new IllegalArgumentException(pluginType.getName() + " is not an interface");
        }
        InvocationHandler handler = new PluginHandler();
        return pluginType.cast(Proxy.newProxyInstance(pluginType.getClassLoader(), new Class<?>[] {pluginType}, handler));
    }

    private static final class PluginHandler implements InvocationHandler {
        private Object uid;

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            int argc = args == null ? 0 : args.length;
            if (method.getDeclaringClass() == Object.class) {
                return switch (name) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "FTT viewer hotkey JEI plugin";
                };
            }
            if (name.equals("getPluginUid") && argc == 0) {
                if (this.uid == null) {
                    this.uid = makeId(method.getReturnType());
                }
                return this.uid;
            }
            if (name.equals("onRuntimeAvailable") && argc == 1) {
                runtime = args[0];
                return null;
            }
            if (name.equals("onRuntimeUnavailable") && argc == 0) {
                runtime = null;
                return null;
            }
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            return defaultValue(method.getReturnType());
        }

        private static Object makeId(Class<?> idType) throws ReflectiveOperationException {
            return idType.getMethod("fromNamespaceAndPath", String.class, String.class)
                .invoke(null, PLUGIN_NAMESPACE, PLUGIN_PATH);
        }

        private static Object defaultValue(Class<?> type) {
            if (!type.isPrimitive() || type == void.class) return null;
            if (type == boolean.class) return false;
            if (type == char.class) return '\0';
            if (type == long.class) return 0L;
            if (type == float.class) return 0f;
            if (type == double.class) return 0d;
            if (type == int.class) return 0;
            if (type == short.class) return (short) 0;
            return (byte) 0;
        }
    }
}
