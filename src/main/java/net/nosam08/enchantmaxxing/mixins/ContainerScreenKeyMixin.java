package net.nosam08.enchantmaxxing.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.nosam08.enchantmaxxing.EnchantifyClient;

/**
 * The Enchantment Viewer key in inventories and chests. It fires only when the screen let the key
 * through: a focused search box (creative tab, recipe book, EMI, JEI, REI) or the anvil's name field
 * takes the key before this point, so typing an "i" there never opens the viewer.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenKeyMixin {

    @Inject(method = "keyPressed", at = @At("RETURN"))
    private void enchantify$viewerKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && EnchantifyClient.VIEWER.matches(event)) {
            EnchantifyClient.on_viewer_open(Minecraft.getInstance());
        }
    }
}
