package net.nosam08.enchantmaxxing.info.viewers;

import java.util.Optional;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiGuiRuntime;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;

/** JEI, which only hands its runtime to plugins: it creates one of these itself, from fabric.mod.json. */
public class JeiViewer implements IModPlugin, RecipeViewer {

    /** Null until JEI has started in a world. */
    @Nullable private static IJeiGuiRuntime gui;

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(EnchantifyClient.MOD_ID, "viewer");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime available) {
        gui = available.getGuiRuntime();
    }

    @Override
    public void onRuntimeUnavailable() {
        gui = null;
    }

    @Override
    public boolean typing() {
        return gui != null && gui.getIngredientListOverlay().hasKeyboardFocus();
    }

    @Override
    public ItemStack hovered(Screen screen) {
        if (gui == null) return ItemStack.EMPTY;
        return Stream.of(
                Optional.ofNullable(gui.getIngredientListOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK)),
                Optional.ofNullable(gui.getBookmarkOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK)),
                gui.getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK))
            .flatMap(Optional::stream).findFirst().orElse(ItemStack.EMPTY);
    }
}
