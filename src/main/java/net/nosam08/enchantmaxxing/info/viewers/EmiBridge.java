package net.nosam08.enchantmaxxing.info.viewers;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI: {@code EmiApi.getHoveredStack(false)} reports the stack under the mouse in EMI's panels and
 * recipe screens ({@code false} leaves out vanilla slots, which FTT reads itself). The result is an
 * ingredient that may hold several stacks (a tag, say), so each one's {@code getItemStack()} is offered.
 * No plugin is needed: EMI's API is static.
 */
public final class EmiBridge implements RecipeViewerBridge {

    public static final String MOD_ID = "emi";
    static final String API = "dev.emi.emi.api.EmiApi";

    private final String api;

    public EmiBridge() {
        this(API);
    }

    /** For tests: reads the API from another class with the same shape. */
    public EmiBridge(String apiClass) {
        this.api = apiClass;
    }

    @Override
    public String name() {
        return "EMI";
    }

    @Override
    public List<Object> hoveredStacks(Object screen) {
        List<Object> out = new ArrayList<>();
        Object interaction = Reflect.callStatic(this.api, "getHoveredStack", false);
        if (interaction == null) {
            return out;
        }
        if (Reflect.has(interaction, "isEmpty") && Boolean.TRUE.equals(Reflect.call(interaction, "isEmpty"))) {
            return out;
        }
        Object ingredient = Reflect.call(interaction, "getStack");
        Object stacks = Reflect.call(ingredient, "getEmiStacks");
        if (stacks instanceof Iterable<?> list) {
            for (Object stack : list) {
                Object item = Reflect.call(stack, "getItemStack");
                if (item != null) {
                    out.add(item);
                }
            }
        }
        return out;
    }
}
