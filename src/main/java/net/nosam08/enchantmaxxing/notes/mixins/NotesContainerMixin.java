package net.nosam08.enchantmaxxing.notes.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.notes.ItemNotes;

/**
 * Moves an item's note along with the item when it is shift-clicked out of the anvil result slot,
 * or taken out of the enchanting table after being enchanted.
 */
@Mixin(AbstractContainerMenu.class)
public class NotesContainerMixin {

    @Inject(method = "clicked", at = @At("HEAD"))
    private void itemnotes$onClicked(int slotIndex, int button, ContainerInput actionType, Player player, CallbackInfo ci) {
        if (!player.level().isClientSide()) return;

        AbstractContainerMenu handler = (AbstractContainerMenu)(Object)this;
        if (handler instanceof AnvilMenu anvil) {
            itemnotes$anvilQuickMove(anvil, slotIndex, actionType, player);
        } else if (handler instanceof EnchantmentMenu enchanting) {
            itemnotes$enchantingTake(enchanting, slotIndex);
        }
    }

    /** Vanilla empties the anvil output before onTake on the quick-move path, so move the note here. */
    private static void itemnotes$anvilQuickMove(AnvilMenu anvil, int slotIndex, ContainerInput actionType, Player player) {
        if (actionType != ContainerInput.QUICK_MOVE) return;
        if (slotIndex != 2) return; // output slot

        Slot output = anvil.slots.get(2);
        if (!output.hasItem() || !output.mayPickup(player)) return;

        ItemStack input = anvil.slots.get(AnvilMenu.INPUT_SLOT).getItem();
        if (input.isEmpty()) return;

        ItemNotes.move(input.copy(), output.getItem().copy());
    }

    /** The enchanted item is leaving the enchanting table's item slot. */
    private static void itemnotes$enchantingTake(EnchantmentMenu enchanting, int slotIndex) {
        if (slotIndex != 0) return; // item slot

        Slot slot = enchanting.slots.get(0);
        if (!slot.hasItem()) return;

        ItemStack current = slot.getItem();
        ItemEnchantments stored = current.get(DataComponents.STORED_ENCHANTMENTS);
        boolean enchanted = current.isEnchanted() || (stored != null && !stored.isEmpty());
        if (!enchanted) return;

        ItemNotes.move(ItemNotes.before_enchanting(current), current.copy());
    }
}
