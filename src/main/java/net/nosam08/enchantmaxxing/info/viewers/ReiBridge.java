package net.nosam08.enchantmaxxing.info.viewers;

import java.util.ArrayList;
import java.util.List;

/**
 * REI: {@code ScreenRegistry.getInstance().getFocusedStack(screen, PointHelper.ofMouse())} reports the
 * entry under the mouse on any screen REI draws on, its own recipe screens included. The entry's
 * {@code getValue()} is the {@code ItemStack} for item entries. No plugin is needed.
 */
public final class ReiBridge implements RecipeViewerBridge {

    public static final String MOD_ID = "roughlyenoughitems";
    static final String REGISTRY = "me.shedaniel.rei.api.client.registry.screen.ScreenRegistry";
    static final String POINTS = "me.shedaniel.math.impl.PointHelper";

    private final String registry;
    private final String points;

    public ReiBridge() {
        this(REGISTRY, POINTS);
    }

    /** For tests: reads the API from other classes with the same shape. */
    public ReiBridge(String registryClass, String pointHelperClass) {
        this.registry = registryClass;
        this.points = pointHelperClass;
    }

    @Override
    public String name() {
        return "REI";
    }

    @Override
    public List<Object> hoveredStacks(Object screen) {
        List<Object> out = new ArrayList<>();
        if (screen == null) {
            return out;
        }
        Object registry = Reflect.callStatic(this.registry, "getInstance");
        Object mouse = Reflect.callStatic(this.points, "ofMouse");
        Object entry = Reflect.call(registry, "getFocusedStack", screen, mouse);
        Object value = Reflect.call(entry, "getValue");
        if (value != null) {
            out.add(value);
        }
        return out;
    }
}
