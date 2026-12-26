package net.nosam08.enchantmaxxing.notes.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.notes.ItemNotes;

/**
 * Moves an item's note along with the item when the ground-down result is taken from the
 * grindstone. {@code GrindstoneMenu$4} is the output slot; its inputs are still present at HEAD.
 */
@Mixin(targets = "net.minecraft.world.inventory.GrindstoneMenu$4")
public class NotesGrindstoneMixin {

    @Inject(method = "onTake", at = @At("HEAD"))
    private void itemnotes$onGrindOutputTaken(Player player, ItemStack stack, CallbackInfo ci) {
        if (!player.level().isClientSide()) return;

        AbstractContainerMenu handler = player.containerMenu;
        if (!(handler instanceof GrindstoneMenu grindstone)) return;

        ItemStack noted = grindstone.getSlot(GrindstoneMenu.INPUT_SLOT).getItem();
        if (noted.isEmpty()) noted = grindstone.getSlot(GrindstoneMenu.ADDITIONAL_SLOT).getItem();

        ItemNotes.move(noted.copy(), stack.copy());
    }
}
