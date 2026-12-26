package net.nosam08.enchantmaxxing.notes.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.notes.ItemNotes;

/**
 * Moves an item's note along with the item when the anvil result is taken. The quick-move path
 * empties the result before {@code onTake} runs, so it is handled in {@link NotesContainerMixin}.
 */
@Mixin(AnvilMenu.class)
public class NotesAnvilMixin {

    @Unique
    private ItemStack itemnotes$before = null;

    @Inject(method = "onTake", at = @At("HEAD"))
    private void itemnotes$captureInput(Player player, ItemStack stack, CallbackInfo ci) {
        if (!player.level().isClientSide()) return;
        AnvilMenu self = (AnvilMenu)(Object)this;
        itemnotes$before = self.slots.get(AnvilMenu.INPUT_SLOT).getItem().copy();
    }

    @Inject(method = "onTake", at = @At("RETURN"))
    private void itemnotes$moveNote(Player player, ItemStack stack, CallbackInfo ci) {
        if (!player.level().isClientSide()) return;
        ItemStack before = itemnotes$before;
        itemnotes$before = null;
        if (before == null || before.isEmpty() || stack.isEmpty()) return;
        ItemNotes.move(before, stack);
    }
}
