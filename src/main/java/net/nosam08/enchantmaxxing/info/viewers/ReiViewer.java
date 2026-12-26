package net.nosam08.enchantmaxxing.info.viewers;

import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

final class ReiViewer implements RecipeViewer {

    @Override
    public boolean typing() {
        var search = REIRuntime.getInstance().getSearchTextField();
        return search != null && search.isFocused();
    }

    @Override
    public ItemStack hovered(Screen screen) {
        var client = Minecraft.getInstance();
        var mouse = new Point(client.mouseHandler.getScaledXPos(client.getWindow()), client.mouseHandler.getScaledYPos(client.getWindow()));
        var entry = ScreenRegistry.getInstance().getFocusedStack(screen, mouse);
        return entry != null && entry.getValue() instanceof ItemStack stack ? stack : ItemStack.EMPTY;
    }
}
