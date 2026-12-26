package net.nosam08.enchantmaxxing.info.viewers;

import java.util.List;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/** EMI, by reflection: it has no build for this Minecraft version yet that FTT could compile against. */
final class EmiViewer implements RecipeViewer {

    private static final String API = "dev.emi.emi.api.";

    @Override
    public boolean typing() throws ReflectiveOperationException {
        return (boolean) Class.forName(API + "EmiApi").getMethod("isSearchFocused").invoke(null);
    }

    @Override
    public ItemStack hovered(Screen screen) throws ReflectiveOperationException {
        // false leaves out inventory slots, which FTT reads itself.
        var hovered = Class.forName(API + "EmiApi").getMethod("getHoveredStack", boolean.class).invoke(null, false);
        var ingredient = get("EmiStackInteraction", "getStack", hovered);
        for (var stack : (List<?>) get("EmiIngredient", "getEmiStacks", ingredient)) {
            if (get("EmiStack", "getItemStack", stack) instanceof ItemStack item && !item.isEmpty()) return item;
        }
        return ItemStack.EMPTY;
    }

    private static Object get(String type, String getter, Object from) throws ReflectiveOperationException {
        return Class.forName(API + "stack." + type).getMethod(getter).invoke(from);
    }
}
