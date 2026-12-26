package net.nosam08.enchantmaxxing.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.nosam08.enchantmaxxing.labs.MenuStyle;

/** The config screen turns enum names into words, which makes "Drg" of {@link MenuStyle#DRG}. */
@Pseudo
@Mixin(targets = "main.walksy.lib.core.utils.EnumNames", remap = false)
public class EnumNamesMixin {
    @Inject(method = "pretty", at = @At("HEAD"), cancellable = true, require = 0)
    private static void enchantify$initials(Enum<?> value, CallbackInfoReturnable<String> name) {
        if (value == MenuStyle.DRG) name.setReturnValue("DRG");
    }
}
