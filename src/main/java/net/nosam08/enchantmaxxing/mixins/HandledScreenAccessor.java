package net.nosam08.enchantmaxxing.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Mixin(AbstractContainerScreen.class)
public interface HandledScreenAccessor {
    // 26.4: slots are drawn by SlotWidgets, and the old `hoveredSlot` field is gone. The screen
    // finds the hovered one with its protected getHoveredSlot(); null when the mouse is over none.
    @Invoker("getHoveredSlot")
    SlotWidget enchantify$getHoveredSlot();
}
